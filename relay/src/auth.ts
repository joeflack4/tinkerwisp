/** Proving an account: a nonce, Mojang's hasJoined, and a signed pass. No name or account id is kept. */
import { createHash, createHmac, randomBytes, timingSafeEqual } from 'node:crypto';

export const NAME = /^[A-Za-z0-9_]{1,16}$/;
export const NONCE = /^[0-9a-f]{32}$/;
export const PASS_SECONDS = 3600;
const NONCE_MS = 60_000;

const hmac = (key: string, value: string) => createHmac('sha256', key).update(value);

export const serverIdOf = (nonce: string) => createHash('sha1').update(`tinkerwisp:${nonce}`).digest('hex');
export const accountKey = (hashKey: string, id: string) => hmac(hashKey, id).digest('hex');

export class Nonces {
  private readonly open = new Map<string, { name: string; until: number }>();
  constructor(private readonly now: () => number, private readonly max = 10_000) {}

  get size(): number {
    return this.open.size;
  }

  make(name: string): string {
    // All live equally long, so the oldest is first.
    for (const [nonce, entry] of this.open) {
      if (entry.until > this.now() && this.open.size < this.max) break;
      this.open.delete(nonce);
    }
    const nonce = randomBytes(16).toString('hex');
    this.open.set(nonce, { name, until: this.now() + NONCE_MS });
    return nonce;
  }

  /** Once: any try uses it up. */
  take(nonce: string, name: string): boolean {
    const entry = this.open.get(nonce);
    this.open.delete(nonce);
    return entry !== undefined && entry.until > this.now() && entry.name === name;
  }
}

/** Null: Mojang says this player didn't join. Throws if Mojang can't be asked. */
export async function hasJoined(fetcher: typeof fetch, name: string, serverId: string): Promise<string | null> {
  const query = new URLSearchParams({ username: name, serverId });
  const response = await fetcher(`https://sessionserver.mojang.com/session/minecraft/hasJoined?${query}`, { signal: AbortSignal.timeout(6000) });
  if (response.status !== 200) {
    await response.body?.cancel();
    if (response.status === 204 || response.status === 403) return null;
    throw new Error('Mojang unavailable');
  }
  const body = (await response.json()) as { id?: unknown };
  return typeof body.id === 'string' && /^[0-9a-f]{32}$/.test(body.id) ? body.id : null;
}

export function signPass(signingKey: string, account: string, nowMs: number): string {
  const payload = Buffer.from(JSON.stringify({ a: account, e: Math.floor(nowMs / 1000) + PASS_SECONDS })).toString('base64url');
  return `${payload}.${hmac(signingKey, payload).digest('base64url')}`;
}

/** The account key, or null if the pass is forged, broken or too old. */
export function readPass(signingKey: string, token: string, nowMs: number): string | null {
  const [payload, mac, more] = token.split('.');
  if (!payload || !mac || more !== undefined) return null;
  const want = Buffer.from(hmac(signingKey, payload).digest('base64url'));
  const got = Buffer.from(mac);
  if (got.length !== want.length || !timingSafeEqual(got, want)) return null;
  try {
    const { a, e } = JSON.parse(Buffer.from(payload, 'base64url').toString()) as { a?: unknown; e?: unknown };
    return typeof a === 'string' && typeof e === 'number' && e * 1000 > nowMs ? a : null;
  } catch {
    return null;
  }
}
