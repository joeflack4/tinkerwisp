/** What is kept: counts for each account key, and dollars spent. Nothing else. */
export interface Account {
  /** Free actions taken, for life. */
  used: number;
  /** The day of `turns`, as YYYY-MM-DD (UTC). */
  day: string;
  turns: number;
  /** Free actions given back, for life. Capped, because the mod is what says a call failed. */
  refunded: number;
}

export interface Spend {
  day: number;
  total: number;
}

/** Every method is atomic. */
export interface Store {
  get(account: string): Promise<Account | null>;
  create(account: string): Promise<void>;
  /** Counts a chat turn. False: the day's cap is reached. */
  takeTurn(account: string, day: string, max: number): Promise<boolean>;
  /** Takes up to `count` free actions, never past `limit`. */
  charge(account: string, count: number, limit: number): Promise<{ granted: number; used: number }>;
  refund(account: string, count: number): Promise<{ used: number }>;
  /** `usd` can be negative, to correct an estimate. */
  addSpend(day: string, usd: number): Promise<Spend>;
  spend(day: string): Promise<Spend>;
}

/** The most free actions one account can ever get back. */
export const MAX_REFUNDS = 10;

export const fresh = (): Account => ({ used: 0, day: '', turns: 0, refunded: 0 });

/** The rules, shared by both stores. Each changes the account it is given. */
export function turnOn(a: Account, day: string, max: number): boolean {
  if (a.day !== day) [a.day, a.turns] = [day, 0];
  if (a.turns >= max) return false;
  a.turns++;
  return true;
}
export function chargeOn(a: Account, count: number, limit: number): { granted: number; used: number } {
  const granted = Math.max(0, Math.min(count, limit - a.used));
  a.used += granted;
  return { granted, used: a.used };
}
export function refundOn(a: Account, count: number): { used: number } {
  const back = Math.max(0, Math.min(count, a.used, MAX_REFUNDS - a.refunded));
  a.used -= back;
  a.refunded += back;
  return { used: a.used };
}

export class MemoryStore implements Store {
  private readonly accounts = new Map<string, Account>();
  private readonly days = new Map<string, number>();
  private total = 0;

  private account(key: string): Account {
    let a = this.accounts.get(key);
    if (!a) this.accounts.set(key, (a = fresh()));
    return a;
  }
  async get(key: string) {
    const a = this.accounts.get(key);
    return a ? { ...a } : null;
  }
  async create(key: string) {
    this.account(key);
  }
  async takeTurn(key: string, day: string, max: number) {
    return turnOn(this.account(key), day, max);
  }
  async charge(key: string, count: number, limit: number) {
    return chargeOn(this.account(key), count, limit);
  }
  async refund(key: string, count: number) {
    return refundOn(this.account(key), count);
  }
  async addSpend(day: string, usd: number) {
    this.days.set(day, (this.days.get(day) ?? 0) + usd);
    this.total += usd;
    return this.spend(day);
  }
  async spend(day: string) {
    return { day: this.days.get(day) ?? 0, total: this.total };
  }
}
