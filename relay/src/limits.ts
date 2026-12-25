/** Limits per address, in memory only. Addresses are kept as salted hashes. */
import { createHash, randomBytes } from 'node:crypto';
import type { IncomingMessage } from 'node:http';

/** Cloud Run appends the real client last, so earlier entries can't be trusted. */
export function addressOf(request: IncomingMessage): string {
  const forwarded = request.headers['x-forwarded-for'];
  const last = (Array.isArray(forwarded) ? forwarded.join(',') : (forwarded ?? '')).split(',').at(-1)?.trim();
  return last || request.socket.remoteAddress || 'unknown';
}

const salt = randomBytes(16);
export const hashAddress = (address: string) => createHash('sha256').update(salt).update(address).digest('base64url');

export class Window {
  private readonly seen = new Map<string, number[]>();
  constructor(private readonly max: number, private readonly ms: number, private readonly now: () => number, private readonly keys = 20_000) {}

  /** 0 if it may go ahead (and is counted), otherwise the seconds to wait. */
  take(key: string): number {
    const now = this.now();
    const times = (this.seen.get(key) ?? []).filter((t) => t > now - this.ms);
    this.seen.delete(key);
    this.seen.set(key, times);
    while (this.seen.size > this.keys) this.seen.delete(this.seen.keys().next().value!);
    if (times.length >= this.max) return Math.max(1, Math.ceil(((times[0] ?? now) + this.ms - now) / 1000));
    times.push(now);
    return 0;
  }
}
