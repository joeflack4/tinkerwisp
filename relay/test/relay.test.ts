import { afterEach, describe, expect, it } from 'vitest';
import { accountKey } from '../src/auth.js';
import { sha1, start, ID } from './helpers.js';

const running: { stop: () => void }[] = [];
const relay = async (env = {}) => {
  const r = await start(env);
  running.push(r);
  return r;
};
afterEach(() => running.splice(0).forEach((r) => r.stop()));

describe('plain routes', () => {
  it('health, robots and headers', async () => {
    const r = await relay();
    const health = await r.call('/api/health');
    expect(health.body).toEqual({ ok: true, protocol: 1 });
    expect(health.headers.get('x-content-type-options')).toBe('nosniff');
    expect(health.headers.get('cache-control')).toBe('no-store');
    expect(health.headers.get('content-security-policy')).toContain("default-src 'none'");
    expect(health.headers.get('x-powered-by')).toBeNull();
    expect((await r.call('/robots.txt')).text).toBe('User-agent: *\nDisallow: /\n');
  });

  it('unknown paths, wrong methods and bad bodies', async () => {
    const r = await relay();
    expect((await r.call('/nope')).status).toBe(404);
    expect((await r.call('/v1/turn')).status).toBe(405);
    for (const body of ['{', '[]', '"x"', 'null']) expect((await r.call('/v1/challenge', body)).body).toEqual({ error: 'bad_request' });
    expect((await r.call('/v1/challenge', { name: 'Steve' }, { headers: { 'content-type': 'text/plain' } })).status).toBe(400);
    const big = await r.call('/v1/challenge', { name: 'Steve', more: 'x'.repeat(5000) });
    expect(big.status).toBe(400);
    expect(big.body).toEqual({ error: 'bad_request' });
    for (const name of ['', 'a'.repeat(17), 'bad name', 'a&b=c', 5]) expect((await r.call('/v1/challenge', { name })).status).toBe(400);
  });
});

describe('proving an account', () => {
  it('asks Mojang with the server id from the nonce, and gives a pass', async () => {
    const r = await relay();
    const { body } = await r.call('/v1/challenge', { name: 'Steve' });
    expect(body.nonce).toMatch(/^[0-9a-f]{32}$/);
    const session = await r.call('/v1/session', { name: 'Steve', nonce: body.nonce });
    expect(session.body).toMatchObject({ expiresIn: 3600, remaining: 20 });
    const url = r.mojang[0]!;
    expect(url.pathname).toBe('/session/minecraft/hasJoined');
    expect(url.searchParams.get('serverId')).toBe(sha1(`tinkerwisp:${body.nonce}`));
    expect(url.searchParams.get('username')).toBe('Steve');
    expect(await r.store.get(accountKey(r.config.hashKey, ID))).not.toBeNull();
  });

  it('refuses a wrong, reused, expired or borrowed nonce', async () => {
    const r = await relay();
    const nonce = async () => (await r.call('/v1/challenge', { name: 'Steve' })).body.nonce as string;
    const session = (n: string, name = 'Steve') => r.call('/v1/session', { name, nonce: n });
    expect((await session('0'.repeat(32))).body).toEqual({ error: 'not_verified' });
    const once = await nonce();
    expect((await session(once)).status).toBe(200);
    expect((await session(once)).status).toBe(401);
    const old = await nonce();
    r.clock.now += 61_000;
    expect((await session(old)).status).toBe(401);
    expect((await session(await nonce(), 'Alex')).status).toBe(401);
    expect((await session('xyz')).status).toBe(400);
  });

  it('refuses when Mojang says no, and is unavailable when Mojang is', async () => {
    const r = await relay();
    r.world.joined = () => new Response(null, { status: 204 });
    await expect(r.pass()).rejects.toThrow('401');
    r.world.joined = () => new Response(null, { status: 500 });
    await expect(r.pass()).rejects.toThrow('503');
    r.world.joined = () => 'fail';
    await expect(r.pass()).rejects.toThrow('unavailable');
  });

  it('refuses forged and expired passes', async () => {
    const r = await relay();
    const token = await r.pass();
    const [payload, mac] = token.split('.') as [string, string];
    const other = Buffer.from(JSON.stringify({ a: 'someone', e: 9e12 })).toString('base64url');
    for (const bad of ['', 'x', `${other}.${mac}`, `${payload}.${mac.slice(0, -2)}AA`, `${token}.x`]) {
      expect((await r.turn(bad)).body).toEqual({ error: 'not_verified' });
    }
    expect((await r.call('/v1/result', { turnId: 'x', done: 0, failed: 0 })).status).toBe(401);
    r.clock.now += 3_601_000;
    expect((await r.turn(token)).status).toBe(401);
    expect(r.modelCalls).toHaveLength(0);
  });

  it('dev accounts skip Mojang and are refused in production', async () => {
    const r = await relay({ RELAY_DEV_ACCOUNTS: '1' });
    await r.pass('AnyOne');
    expect(r.mojang).toHaveLength(0);
    await expect(relay({ RELAY_DEV_ACCOUNTS: '1', NODE_ENV: 'production' })).rejects.toThrow('not allowed in production');
    await expect(relay({ NODE_ENV: 'production', RELAY_SIGNING_KEY: '' })).rejects.toThrow('RELAY_SIGNING_KEY is needed');
  });
});

describe('turns', () => {
  it('returns a checked call and a templated reply, and takes one action', async () => {
    const r = await relay();
    const answer = await r.turn(await r.pass());
    expect(answer.status).toBe(200);
    expect(answer.body).toEqual({
      turnId: expect.any(String), kind: 'act', reply: 'I built a small house!', remaining: 19,
      calls: [{ action: 'build', params: { structure: 'house', size: 'small', material: 'auto' } }],
    });
    expect(new Set(r.hosts)).toEqual(new Set(['sessionserver.mojang.com', 'router.huggingface.co']));
  });

  it('checks the request', async () => {
    const r = await relay();
    const token = await r.pass();
    const context = { summary: '', canUndo: false };
    for (const body of [{ context }, { text: '', context }, { text: 'x'.repeat(301), context }, { text: 'hi' }, { text: 'hi', context: { summary: 'x'.repeat(201), canUndo: false } }, { text: 'hi', context: { summary: '' } }]) {
      expect((await r.call('/v1/turn', body, { token })).body).toEqual({ error: 'bad_request' });
    }
    expect(r.modelCalls).toHaveLength(0);
  });

  it('never returns a value outside the catalogue, and at most 2 calls', async () => {
    const r = await relay();
    const token = await r.pass();
    r.world.answers = () => ({ intent: 'set_time', time: '/op me' });
    const odd = await r.turn(token, 'set the time');
    expect(odd.body.kind).toBe('clarify');
    expect(odd.body.calls).toEqual([]);
    r.world.answers = (message) => ({ intent: 'build', structure: message.includes('tower') ? 'tower' : 'house', size: 'small' });
    const many = await r.turn(token, 'build a house. build a tower. build a house. build a tower.');
    expect(many.body.calls).toHaveLength(2);
    expect(many.body.remaining).toBe(18);
    expect(many.body.reply).toContain('I built a small house and I built a small tower!');
  });

  it('chat, clarify, blocked and undo take nothing', async () => {
    const r = await relay();
    const token = await r.pass();
    r.world.answers = () => ({ intent: 'chat' });
    const chat = await r.turn(token, 'hello wisp');
    expect(chat.body).toMatchObject({ kind: 'chat', calls: [], remaining: 20 });
    expect(chat.body.reply).toContain("I'm Wisp");
    r.world.answers = () => ({ intent: 'build', structure: null });
    const unclear = await r.turn(token, 'build something');
    expect(unclear.body).toMatchObject({ kind: 'clarify', calls: [], remaining: 20 });
    expect(unclear.body.reply).toContain('house, cabin');
    r.world.answers = () => ({ unsafe: true, intent: 'build' });
    const rude = await r.turn(token, 'build a nasty thing');
    expect(rude.body).toMatchObject({ kind: 'blocked', calls: [], remaining: 20 });
    const before = r.modelCalls.length;
    const private_ = await r.turn(token, 'my phone number is 5551234567');
    expect(private_.body.kind).toBe('blocked');
    expect(r.modelCalls.length).toBe(before);
    r.world.answers = () => ({ intent: 'undo' });
    expect((await r.turn(token, 'undo')).body).toMatchObject({ kind: 'act', calls: [{ action: 'undo', params: {} }], remaining: 20 });
    for (const answer of [chat, unclear, rude, private_]) expect(answer.body.reply.length).toBeLessThanOrEqual(200);
  });
});

describe('counting', () => {
  it('gives failed actions back once, never more than the turn took', async () => {
    const r = await relay();
    const token = await r.pass();
    const { body } = await r.turn(token);
    const result = (turnId: string, failed: number, t = token) => r.call('/v1/result', { turnId, done: 0, failed }, { token: t });
    r.world.joined = () => Response.json({ id: 'f'.repeat(32) });
    expect((await result(body.turnId, 1, await r.pass('Other'))).status).toBe(400);
    expect((await result(body.turnId, -1)).status).toBe(400);
    expect((await result(body.turnId, 50)).body).toEqual({ remaining: 20 });
    expect((await result(body.turnId, 1)).status).toBe(400);
    const late = (await r.turn(token)).body;
    r.clock.now += 10 * 60_000 + 1;
    expect((await result(late.turnId, 1)).status).toBe(400);
  });

  it('answers free_used_up before any model call', async () => {
    const r = await relay({ FREE_ACTIONS: '1' });
    const token = await r.pass();
    expect((await r.turn(token)).body.remaining).toBe(0);
    const before = r.modelCalls.length;
    const answer = await r.turn(token);
    expect([answer.status, answer.body]).toEqual([402, { error: 'free_used_up' }]);
    expect(r.modelCalls.length).toBe(before);
  });

  it('cuts the calls to what is left', async () => {
    const r = await relay({ FREE_ACTIONS: '1' });
    r.world.answers = (message) => ({ intent: 'build', structure: message.includes('tower') ? 'tower' : 'house', size: 'small' });
    const answer = await r.turn(await r.pass(), 'build a house. build a tower.');
    expect(answer.body.calls).toHaveLength(1);
    expect(answer.body.remaining).toBe(0);
  });
});

describe('rate limits', () => {
  const slow = (answer: { status: number; body: Record<string, any>; headers: Headers }) => {
    expect(answer.status).toBe(429);
    expect(answer.body).toEqual({ error: 'slow_down', retryAfter: expect.any(Number) });
    expect(Number(answer.headers.get('retry-after'))).toBeGreaterThan(0);
  };

  it('turns per account per day', async () => {
    const r = await relay({ TURNS_PER_ACCOUNT_PER_DAY: '1' });
    let token = await r.pass();
    await r.turn(token);
    slow(await r.turn(token));
    r.clock.now += 86_400_000;
    token = await r.pass();
    expect((await r.turn(token)).status).toBe(200);
  });

  it('turns per address, by the last forwarded entry', async () => {
    const r = await relay({ TURNS_PER_ADDRESS_PER_10_MIN: '1' });
    const token = await r.pass();
    const from = (value: string) => r.turn(token, 'build a house', { 'x-forwarded-for': value });
    expect((await from('1.1.1.1, 9.9.9.9')).status).toBe(200);
    slow(await from('2.2.2.2, 9.9.9.9'));
    expect((await from('9.9.9.9, 8.8.8.8')).status).toBe(200);
  });

  it('sessions per hour and new accounts per day', async () => {
    const r = await relay({ SESSIONS_PER_ADDRESS_PER_HOUR: '2' });
    await r.pass();
    await r.pass();
    await expect(r.pass()).rejects.toThrow('429');
    const s = await relay({ RELAY_DEV_ACCOUNTS: '1', NEW_ACCOUNTS_PER_ADDRESS_PER_DAY: '1' });
    await s.pass('First');
    await s.pass('First');
    await expect(s.pass('Second')).rejects.toThrow('429');
  });
});

describe('budget and provider', () => {
  it('stops at the daily limit without calling, and records the real cost', async () => {
    const r = await relay({ USD_PER_DAY: '0.001' });
    r.world.usage = { prompt_tokens: 500, completion_tokens: 60, cost: 0.0004 };
    const token = await r.pass();
    let answer = await r.turn(token);
    expect(answer.status).toBe(200);
    expect((await r.store.spend('2026-12-24')).day).toBeCloseTo(0.0012, 9);
    const before = r.modelCalls.length;
    answer = await r.turn(token);
    expect([answer.status, answer.body]).toEqual([503, { error: 'budget_spent' }]);
    expect(r.modelCalls.length).toBe(before);
  });

  it('refuses a call that would pass the limit', async () => {
    const r = await relay({ USD_TOTAL: '0.00001' });
    const answer = await r.turn(await r.pass());
    expect(answer.body).toEqual({ error: 'budget_spent' });
    expect(r.modelCalls).toHaveLength(0);
    expect((await r.store.spend('2026-12-24')).total).toBeCloseTo(0, 12);
  });

  it.each([401, 402, 403])('latches for 10 minutes on HTTP %i', async (status) => {
    const r = await relay();
    const token = await r.pass();
    r.world.modelStatus = status;
    expect((await r.turn(token)).body).toEqual({ error: 'budget_spent' });
    const before = r.modelCalls.length;
    r.world.modelStatus = 'ok';
    r.clock.now += 9 * 60_000;
    expect((await r.turn(token)).body).toEqual({ error: 'budget_spent' });
    expect(r.modelCalls.length).toBe(before);
    r.clock.now += 61_000;
    expect((await r.turn(token)).status).toBe(200);
    expect((await r.store.spend('2026-12-24')).total).toBeGreaterThan(0);
  });

  it.each([500, 429, 'timeout'] as const)('is unavailable on %s, with no retry', async (status) => {
    const r = await relay();
    const token = await r.pass();
    r.world.modelStatus = status;
    const answer = await r.turn(token);
    expect([answer.status, answer.body]).toEqual([503, { error: 'unavailable' }]);
    // The check and the decision, once each, then the value questions at most.
    expect(r.modelCalls.length).toBeLessThanOrEqual(3);
    expect(new Set(r.modelCalls).size).toBe(r.modelCalls.length);
    expect((await r.store.get(accountKey(r.config.hashKey, ID)))!.used).toBe(0);
  });

  it('is unavailable without a token', async () => {
    const r = await relay({ HF_TOKEN: '', HF_TOKEN_PATH: '/nowhere' });
    expect((await r.turn(await r.pass())).body).toEqual({ error: 'unavailable' });
  });
});

describe('the log', () => {
  it('has numbers and fixed words only', async () => {
    const r = await relay();
    const challenge = await r.call('/v1/challenge', { name: 'Secretname' });
    const nonce = challenge.body.nonce as string;
    const token = (await r.call('/v1/session', { name: 'Secretname', nonce }, { headers: { 'x-forwarded-for': '203.0.113.7' } })).body.token as string;
    const turn = await r.turn(token, 'build a purplemarker house', { 'x-forwarded-for': '203.0.113.7' });
    await r.call('/v1/result', { turnId: turn.body.turnId, done: 1, failed: 0 }, { token });
    r.world.modelStatus = 500;
    await r.turn(token, 'another purplemarker house');
    await r.call('/pathmarker?q=querymarker');
    await r.call('/v1/turn', '{"text":"brokenmarker', { token });
    const log = r.logs.join('\n');
    for (const secret of ['Secretname', 'purplemarker', 'brokenmarker', 'pathmarker', 'querymarker', nonce, token, '203.0.113.7', 'I built', 'secret things', 'test-token', ID, accountKey(r.config.hashKey, ID)]) {
      expect(log).not.toContain(secret);
    }
    const line = r.logs.map((l) => JSON.parse(l)).find((l) => l.kind === 'act');
    expect(line).toMatchObject({ path: '/v1/turn', status: 200, kind: 'act', calls: 1, requests: 3, inputTokens: 1500, outputTokens: 180 });
    expect(line.costUsd).toBeCloseTo((1500 * 0.075 + 180 * 0.3) / 1e6, 8);
  });
});
