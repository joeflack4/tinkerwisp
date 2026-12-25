/** The HTTP side of docs/protocol.md. */
import { randomUUID } from 'node:crypto';
import { createServer, type IncomingMessage, type Server, type ServerResponse } from 'node:http';
import { accountKey, hasJoined, NAME, NONCE, Nonces, PASS_SECONDS, readPass, serverIdOf, signPass } from './auth.js';
import { Budget, dayOf } from './budget.js';
import { loadCatalogue, type Action } from './catalogue.js';
import type { Config } from './config.js';
import { allowed } from './fetch.js';
import { addressOf, hashAddress, Window } from './limits.js';
import type { Store } from './store.js';
import { makeTurns } from './turn.js';

const BODY_MAX = 4096;
const TURN_MS = 10 * 60_000;
const MAX_TURNS_KEPT = 10_000;

export type ErrorCode = 'bad_request' | 'not_verified' | 'free_used_up' | 'slow_down' | 'budget_spent' | 'unavailable';
const STATUS: Record<ErrorCode, number> = { bad_request: 400, not_verified: 401, free_used_up: 402, slow_down: 429, budget_spent: 503, unavailable: 503 };

class Refused extends Error {
  constructor(readonly code: ErrorCode, readonly retryAfter?: number, readonly status = STATUS[code]) {
    super(code);
  }
}

export interface Deps {
  config: Config;
  store: Store;
  fetch?: typeof fetch;
  now?: () => number;
  log?: (line: string) => void;
  actions?: Action[];
}

/** What goes in the log line besides path, status and time. Numbers and fixed words only. */
type Note = { kind?: string; calls?: number; requests?: number; inputTokens?: number; outputTokens?: number; costUsd?: number; cause?: string };

const HEADERS = {
  'Content-Type': 'application/json; charset=utf-8',
  'Cache-Control': 'no-store',
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
  'Content-Security-Policy': "default-src 'none'; frame-ancestors 'none'",
  'Strict-Transport-Security': 'max-age=31536000; includeSubDomains',
};

function send(response: ServerResponse, status: number, body: unknown, more: Record<string, string> = {}): void {
  const text = typeof body === 'string' ? body : JSON.stringify(body);
  response.writeHead(status, { ...HEADERS, 'Content-Length': Buffer.byteLength(text), ...more });
  response.end(text);
}

async function readJson(request: IncomingMessage): Promise<Record<string, unknown>> {
  if (!/^application\/json\s*(;|$)/i.test(request.headers['content-type'] ?? '')) throw new Refused('bad_request');
  if (Number(request.headers['content-length']) > BODY_MAX) throw new Refused('bad_request');
  const chunks: Buffer[] = [];
  let size = 0;
  for await (const chunk of request as AsyncIterable<Buffer>) {
    size += chunk.length;
    // Read to the end and throw it away, so that the answer still arrives.
    if (size <= BODY_MAX) chunks.push(chunk);
    else if (size > BODY_MAX * 16) break;
  }
  if (size > BODY_MAX) throw new Refused('bad_request');
  let parsed: unknown;
  try {
    parsed = JSON.parse(Buffer.concat(chunks).toString('utf8'));
  } catch {
    throw new Refused('bad_request');
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Refused('bad_request');
  return parsed as Record<string, unknown>;
}

const count = (value: unknown): number => {
  if (!Number.isInteger(value) || (value as number) < 0 || (value as number) > 1000) throw new Refused('bad_request');
  return value as number;
};

export function createRelay(deps: Deps): Server {
  const { config, store } = deps;
  const now = deps.now ?? Date.now;
  const log = deps.log ?? ((line: string) => console.log(line));
  const fetcher = allowed(deps.fetch ?? fetch);
  const actions = deps.actions ?? loadCatalogue();
  const budget = new Budget(store, config, now);
  const turns = makeTurns({ actions, budget, fetch: fetcher, hfToken: config.hfToken, model: config.model });
  const nonces = new Nonces(now);
  const limit = {
    turns: new Window(config.turnsPerAddress, 10 * 60_000, now),
    sessions: new Window(config.sessionsPerAddress, 3_600_000, now),
    challenges: new Window(config.challengesPerAddress, 3_600_000, now),
    accounts: new Window(config.newAccountsPerAddress, 24 * 3_600_000, now),
  };
  /** Turns that can still report a result. */
  const open = new Map<string, { account: string; taken: number; until: number }>();

  const slow = (window: Window, request: IncomingMessage) => {
    const wait = window.take(hashAddress(addressOf(request)));
    if (wait) throw new Refused('slow_down', wait);
  };
  const remaining = (used: number) => Math.max(0, config.freeActions - used);
  const passOf = (request: IncomingMessage): string => {
    const token = /^Bearer (\S{1,512})$/.exec(request.headers.authorization ?? '')?.[1];
    const account = token ? readPass(config.signingKey, token, now()) : null;
    if (!account) throw new Refused('not_verified');
    return account;
  };
  const nameOf = (body: Record<string, unknown>): string => {
    if (typeof body.name !== 'string' || !NAME.test(body.name)) throw new Refused('bad_request');
    return body.name;
  };

  async function challenge(request: IncomingMessage) {
    slow(limit.challenges, request);
    return { nonce: nonces.make(nameOf(await readJson(request))) };
  }

  async function session(request: IncomingMessage) {
    slow(limit.sessions, request);
    const body = await readJson(request);
    const name = nameOf(body);
    if (typeof body.nonce !== 'string' || !NONCE.test(body.nonce)) throw new Refused('bad_request');
    if (!nonces.take(body.nonce, name)) throw new Refused('not_verified');
    const id = config.devAccounts ? `dev:${name.toLowerCase()}` : await hasJoined(fetcher, name, serverIdOf(body.nonce));
    if (!id) throw new Refused('not_verified');
    const account = accountKey(config.hashKey, id);
    let kept = await store.get(account);
    if (!kept) {
      slow(limit.accounts, request);
      await store.create(account);
      kept = await store.get(account);
    }
    return { token: signPass(config.signingKey, account, now()), expiresIn: PASS_SECONDS, remaining: remaining(kept?.used ?? 0) };
  }

  async function turn(request: IncomingMessage, note: Note) {
    slow(limit.turns, request);
    const account = passOf(request);
    const body = await readJson(request);
    const { text, context } = body as { text?: unknown; context?: { summary?: unknown; canUndo?: unknown } };
    if (typeof text !== 'string' || !text.trim() || text.length > 300) throw new Refused('bad_request');
    if (!context || typeof context !== 'object' || typeof context.summary !== 'string' || context.summary.length > 200 || typeof context.canUndo !== 'boolean') throw new Refused('bad_request');

    // Before any model call.
    if (remaining((await store.get(account))?.used ?? 0) === 0) throw new Refused('free_used_up');
    if (await budget.spent()) throw new Refused('budget_spent');
    const today = dayOf(now());
    if (!(await store.takeTurn(account, today, config.turnsPerAccountPerDay))) {
      throw new Refused('slow_down', Math.ceil((Date.parse(`${today}T00:00:00Z`) + 86_400_000 - now()) / 1000));
    }

    const outcome = await turns.run(text, context.summary);
    Object.assign(note, { ...outcome.usage, costUsd: Number(outcome.usage.costUsd.toFixed(8)) });
    if (!outcome.ok) throw new Refused(outcome.error);
    const { said } = outcome;

    const counts = (action: string) => actions.find((a) => a.id === action)?.counts === true;
    const wanted = said.calls.filter((c) => counts(c.action)).length;
    const { granted, used } = await store.charge(account, wanted, config.freeActions);
    // Another turn may have taken the last ones meanwhile.
    let left = granted;
    const calls = said.calls.filter((c) => !counts(c.action) || left-- > 0);
    if (said.calls.length && !calls.length) throw new Refused('free_used_up');

    const turnId = randomUUID();
    for (const [id, kept] of open) {
      if (kept.until > now() && open.size < MAX_TURNS_KEPT) break;
      open.delete(id);
    }
    open.set(turnId, { account, taken: granted, until: now() + TURN_MS });
    note.kind = said.kind;
    note.calls = calls.length;
    return { turnId, kind: said.kind, calls, reply: said.reply, remaining: remaining(used) };
  }

  async function result(request: IncomingMessage) {
    const account = passOf(request);
    const body = await readJson(request);
    count(body.done);
    const failed = count(body.failed);
    const kept = typeof body.turnId === 'string' ? open.get(body.turnId) : undefined;
    if (!kept || kept.account !== account || kept.until <= now()) throw new Refused('bad_request');
    open.delete(body.turnId as string);
    const { used } = await store.refund(account, Math.min(failed, kept.taken));
    return { remaining: remaining(used) };
  }

  const routes: Record<string, { method: 'GET' | 'POST'; run: (request: IncomingMessage, note: Note) => Promise<unknown> }> = {
    '/api/health': { method: 'GET', run: async () => ({ ok: true, protocol: 1 }) },
    '/v1/challenge': { method: 'POST', run: challenge },
    '/v1/session': { method: 'POST', run: session },
    '/v1/turn': { method: 'POST', run: turn },
    '/v1/result': { method: 'POST', run: result },
  };

  const server = createServer(async (request, response) => {
    const start = performance.now();
    const url = (request.url ?? '').split('?')[0]!;
    // Anything else could hold anything, so it is logged as "other".
    const path = Object.hasOwn(routes, url) || url === '/robots.txt' ? url : 'other';
    const note: Note = {};
    let error: ErrorCode | undefined;
    try {
      if (path === '/robots.txt' && request.method === 'GET') {
        send(response, 200, 'User-agent: *\nDisallow: /\n', { 'Content-Type': 'text/plain; charset=utf-8' });
      } else {
        const route = path === 'other' ? undefined : routes[path];
        if (!route) throw new Refused('bad_request', undefined, 404);
        if (request.method !== route.method) throw new Refused('bad_request', undefined, 405);
        send(response, 200, await route.run(request, note));
      }
    } catch (thrown) {
      const refused = thrown instanceof Refused ? thrown : new Refused('unavailable');
      // The kind of error only. Its message could hold anything.
      if (!(thrown instanceof Refused)) note.cause = thrown instanceof Error ? thrown.name : 'error';
      error = refused.code;
      if (!response.headersSent) {
        const wait = refused.retryAfter;
        send(response, refused.status, { error, ...(wait ? { retryAfter: wait } : {}) }, wait ? { 'Retry-After': String(wait) } : {});
      }
    } finally {
      request.resume();
      log(JSON.stringify({ path, status: response.statusCode, ...(error ? { error } : {}), ms: Math.round(performance.now() - start), ...note }));
    }
  });
  server.headersTimeout = 10_000;
  server.requestTimeout = 30_000;
  server.on('clientError', (_error, socket) => {
    if (socket.writable) socket.end('HTTP/1.1 400 Bad Request\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: 23\r\n\r\n{"error":"bad_request"}');
  });
  return server;
}
