import { createHash } from 'node:crypto';
import type { AddressInfo } from 'node:net';
import { loadConfig, type Env } from '../src/config.js';
import { createRelay } from '../src/server.js';
import { MemoryStore } from '../src/store.js';

export type Answers = Record<string, string | boolean | null>;

export interface World {
  /** What the fake model answers, by question id. Guard questions are "no" unless given. */
  answers: (message: string) => Answers;
  /** Set to make the fake provider fail. */
  modelStatus: number | 'timeout' | 'ok';
  joined: (url: URL) => Response | 'fail';
  usage: { prompt_tokens: number; completion_tokens: number; cost?: number };
}

export const ID = '0123456789abcdef0123456789abcdef';
const HOUSE: Answers = { intent: 'build', structure: 'house', size: 'small', material: null };

export async function start(env: Env = {}) {
  const world: World = {
    answers: () => HOUSE,
    modelStatus: 'ok',
    joined: () => Response.json({ id: ID, name: 'Steve' }),
    usage: { prompt_tokens: 500, completion_tokens: 60 },
  };
  const clock = { now: Date.parse('2026-12-24T12:00:00Z') };
  const logs: string[] = [];
  const hosts: string[] = [];
  const modelCalls: string[] = [];
  const mojang: URL[] = [];

  const fake: typeof fetch = async (input, init) => {
    const url = new URL(String(input));
    hosts.push(url.hostname);
    if (url.hostname === 'sessionserver.mojang.com') {
      mojang.push(url);
      const said = world.joined(url);
      if (said === 'fail') throw new TypeError('network');
      return said;
    }
    const user = (JSON.parse(String(init?.body)) as { messages: { content: string }[] }).messages[1]!.content;
    modelCalls.push(user);
    if (world.modelStatus === 'timeout') throw new DOMException('slow', 'TimeoutError');
    if (world.modelStatus !== 'ok') return new Response('provider says secret things', { status: world.modelStatus });
    const questions = JSON.parse(/<questions>\n(.*)\n<\/questions>/.exec(user)![1]!) as { id: string; kind: string }[];
    const answers = world.answers(/<message>\n([\s\S]*)\n<\/message>/.exec(user)![1]!);
    const content = Object.fromEntries(questions.map((q) => [q.id, { value: Object.hasOwn(answers, q.id) ? answers[q.id] : q.kind === 'yesno' ? false : null, p: 0.95 }]));
    return Response.json({ choices: [{ message: { content: JSON.stringify(content) } }], usage: world.usage });
  };

  const config = loadConfig({ RELAY_SIGNING_KEY: 's'.repeat(32), RELAY_HASH_KEY: 'h'.repeat(32), HF_TOKEN: 'test-token', ...env });
  const store = new MemoryStore();
  const server = createRelay({ config, store, fetch: fake, now: () => clock.now, log: (line) => logs.push(line) });
  await new Promise<void>((done) => server.listen(0, '127.0.0.1', done));
  const base = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;

  async function call(path: string, body?: unknown, { token, headers = {}, method }: { token?: string; headers?: Record<string, string>; method?: string } = {}) {
    const response = await fetch(base + path, {
      method: method ?? (body === undefined ? 'GET' : 'POST'),
      headers: { ...(body === undefined ? {} : { 'content-type': 'application/json' }), ...(token ? { authorization: `Bearer ${token}` } : {}), ...headers },
      ...(body === undefined ? {} : { body: typeof body === 'string' ? body : JSON.stringify(body) }),
    });
    const text = await response.text();
    return { status: response.status, headers: response.headers, text, body: (text.startsWith('{') ? JSON.parse(text) : {}) as Record<string, any> };
  }

  async function pass(name = 'Steve', headers: Record<string, string> = {}): Promise<string> {
    const { body } = await call('/v1/challenge', { name }, { headers });
    const session = await call('/v1/session', { name, nonce: body.nonce }, { headers });
    if (session.status !== 200) throw new Error(`session ${session.status} ${session.text}`);
    return session.body.token as string;
  }

  const turn = (token: string, text = 'build me a small house here', headers: Record<string, string> = {}) =>
    call('/v1/turn', { text, context: { summary: 'In a forest, daytime. Last build: none.', canUndo: false } }, { token, headers });

  return { world, clock, logs, hosts, modelCalls, mojang, store, config, call, pass, turn, stop: () => server.close() };
}

export const sha1 = (text: string) => createHash('sha1').update(text).digest('hex');
