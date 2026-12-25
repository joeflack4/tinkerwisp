/** The same rules as MemoryStore, in Firestore transactions. Collections `accounts` and `spend`. */
import { Firestore, type DocumentData, type Transaction } from '@google-cloud/firestore';
import { chargeOn, fresh, refundOn, turnOn, type Account, type Spend, type Store } from './store.js';

const account = (data: DocumentData | undefined): Account => ({ ...fresh(), ...(data as Partial<Account> | undefined) });
const usd = (data: DocumentData | undefined): number => (typeof data?.usd === 'number' ? data.usd : 0);

export class FirestoreStore implements Store {
  private readonly db: Firestore;
  constructor(databaseId?: string) {
    this.db = new Firestore(databaseId ? { databaseId } : {});
  }

  private change<T>(key: string, apply: (a: Account) => T): Promise<T> {
    const ref = this.db.collection('accounts').doc(key);
    return this.db.runTransaction(async (t: Transaction) => {
      const a = account((await t.get(ref)).data());
      const result = apply(a);
      t.set(ref, a);
      return result;
    });
  }

  async get(key: string) {
    const snapshot = await this.db.collection('accounts').doc(key).get();
    return snapshot.exists ? account(snapshot.data()) : null;
  }
  async create(key: string) {
    await this.change(key, () => undefined);
  }
  takeTurn(key: string, day: string, max: number) {
    return this.change(key, (a) => turnOn(a, day, max));
  }
  charge(key: string, count: number, limit: number) {
    return this.change(key, (a) => chargeOn(a, count, limit));
  }
  refund(key: string, count: number) {
    return this.change(key, (a) => refundOn(a, count));
  }

  private spendRefs(day: string) {
    const spend = this.db.collection('spend');
    return [spend.doc(day), spend.doc('total')] as const;
  }
  addSpend(day: string, amount: number): Promise<Spend> {
    const [today, all] = this.spendRefs(day);
    return this.db.runTransaction(async (t: Transaction) => {
      const [a, b] = await t.getAll(today, all);
      const next = { day: usd(a?.data()) + amount, total: usd(b?.data()) + amount };
      t.set(today, { usd: next.day });
      t.set(all, { usd: next.total });
      return next;
    });
  }
  async spend(day: string): Promise<Spend> {
    const [a, b] = await this.db.getAll(...this.spendRefs(day));
    return { day: usd(a?.data()), total: usd(b?.data()) };
  }
}
