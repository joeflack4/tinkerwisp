import { existsSync, readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { Nonces } from '../src/auth.js';
import { loadCatalogue } from '../src/catalogue.js';
import { allowed } from '../src/fetch.js';
import { MemoryStore } from '../src/store.js';
import { short } from '../src/turn.js';

describe('catalogue', () => {
  it('is valid', () => {
    const actions = loadCatalogue();
    expect(actions.map((a) => a.id)).toEqual(['build', 'undo', 'set_time', 'set_weather', 'give_block', 'flatten', 'light_up']);
  });

  const shared = new URL('../../shared/catalogue.json', import.meta.url);
  it.skipIf(!existsSync(shared))('is the same as shared/catalogue.json (npm run sync-catalogue)', () => {
    const read = (url: URL) => JSON.parse(readFileSync(url, 'utf8')) as unknown;
    expect(read(new URL('../catalogue.json', import.meta.url))).toEqual(read(shared));
  });
});

it('store: turns, free actions and spending', async () => {
  const store = new MemoryStore();
  expect(await store.get('a')).toBeNull();
  expect([await store.takeTurn('a', 'd1', 1), await store.takeTurn('a', 'd1', 1), await store.takeTurn('a', 'd2', 1)]).toEqual([true, false, true]);
  const both = await Promise.all([store.charge('a', 2, 3), store.charge('a', 2, 3)]);
  expect(both.map((c) => c.granted)).toEqual([2, 1]);
  expect(await store.refund('a', 5)).toEqual({ used: 0 });
  await store.addSpend('d1', 0.3);
  expect(await store.addSpend('d2', 0.2)).toEqual({ day: 0.2, total: 0.5 });
  expect((await store.spend('d1')).day).toBe(0.3);
});

it('nonces are capped', () => {
  const nonces = new Nonces(() => 0, 3);
  const made = [1, 2, 3, 4].map(() => nonces.make('a'));
  expect(nonces.size).toBe(3);
  expect(nonces.take(made[0]!, 'a')).toBe(false);
  expect(nonces.take(made[3]!, 'a')).toBe(true);
});

it('only calls the two allowed hosts', async () => {
  const seen: string[] = [];
  const fetcher = allowed(async (url) => (seen.push(String(url)), new Response()));
  for (const bad of ['https://api.typesafe.ai/x', 'http://router.huggingface.co/v1', 'https://router.huggingface.co.evil.test/', 'https://a@sessionserver.mojang.com/']) {
    await expect(fetcher(bad)).rejects.toThrow('host not allowed');
  }
  await fetcher('https://router.huggingface.co/v1');
  expect(seen).toHaveLength(1);
});

it('keeps replies short', () => {
  expect(short('a. '.repeat(100)).length).toBeLessThanOrEqual(200);
  expect(short('word '.repeat(100)).length).toBeLessThanOrEqual(203);
});

describe('giving free actions back', () => {
  it('stops at the cap for life', async () => {
    const { MemoryStore, MAX_REFUNDS } = await import('../src/store.js');
    const store = new MemoryStore();
    await store.charge('a', 20, 20);
    for (let i = 0; i < MAX_REFUNDS + 5; i++) await store.refund('a', 1);
    expect((await store.get('a'))?.used).toBe(20 - MAX_REFUNDS);
  });
});
