/** The dollar limits. Each model call sets its likely cost aside first, and corrects it with the real usage after. */
import type { Store } from './store.js';

export const dayOf = (nowMs: number) => new Date(nowMs).toISOString().slice(0, 10);
/** After "no credit" or "bad key", no calls for this long. */
const LATCH_MS = 10 * 60_000;

export interface Usage {
  requests: number;
  inputTokens: number;
  outputTokens: number;
  costUsd: number;
}

export class Budget {
  private latchedUntil = 0;
  constructor(
    private readonly store: Store,
    private readonly limits: { usdPerDay: number; usdTotal: number; price: { input: number; output: number } },
    private readonly now: () => number,
  ) {}

  /** True: no model is to be called now. */
  async spent(): Promise<boolean> {
    if (this.latchedUntil > this.now()) return true;
    const spend = await this.store.spend(dayOf(this.now()));
    return spend.day >= this.limits.usdPerDay || spend.total >= this.limits.usdTotal;
  }

  /** A fetch for one turn's model calls. `refused` is set when a call was not allowed or the provider had no credit. */
  meter(fetcher: typeof fetch) {
    const usage: Usage = { requests: 0, inputTokens: 0, outputTokens: 0, costUsd: 0 };
    const state = { usage, refused: false };
    const { price, usdPerDay, usdTotal } = this.limits;
    const cost = (input: number, output: number) => (input * price.input + output * price.output) / 1e6;
    const pending: Promise<unknown>[] = [];

    const call: typeof fetch = async (url, init) => {
      const refuse = () => {
        state.refused = true;
        return new Error('budget');
      };
      if (this.latchedUntil > this.now()) throw refuse();
      const body = typeof init?.body === 'string' ? init.body : '';
      const maxTokens = Number((JSON.parse(body || '{}') as { max_tokens?: unknown }).max_tokens) || 500;
      // Three characters a token, to be on the high side.
      const estimate = cost(Math.ceil(body.length / 3), maxTokens);
      const day = dayOf(this.now());
      const after = await this.store.addSpend(day, estimate);
      if (after.day > usdPerDay || after.total > usdTotal) {
        await this.store.addSpend(day, -estimate);
        throw refuse();
      }
      usage.requests++;
      // If this throws (a timeout), the estimate stays: the provider may still charge.
      usage.costUsd += estimate;
      const response = await fetcher(url, init);
      if (!response.ok) {
        usage.costUsd -= estimate;
        await this.store.addSpend(day, -estimate);
        if ([401, 402, 403].includes(response.status)) {
          this.latchedUntil = this.now() + LATCH_MS;
          state.refused = true;
        }
        return response;
      }
      try {
        const { usage: said } = (await response.clone().json()) as { usage?: { prompt_tokens?: number; completion_tokens?: number; cost?: number } };
        if (typeof said?.prompt_tokens === 'number' && typeof said.completion_tokens === 'number') {
          const real = typeof said.cost === 'number' && said.cost >= 0 ? said.cost : cost(said.prompt_tokens, said.completion_tokens);
          usage.inputTokens += said.prompt_tokens;
          usage.outputTokens += said.completion_tokens;
          usage.costUsd += real - estimate;
          await this.store.addSpend(day, real - estimate);
        }
      } catch {
        // No usage to read: the estimate stays.
      }
      return response;
    };
    return {
      state,
      fetch: ((url, init) => {
        const made = call(url, init);
        pending.push(made.catch(() => {}));
        return made;
      }) as typeof fetch,
      /** Calls run side by side, so wait for all of them before reading the usage. */
      settled: () => Promise.all(pending),
    };
  }
}
