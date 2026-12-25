/** Everything comes from the environment. A mistake stops the start. */
import { randomBytes } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

export type Env = Record<string, string | undefined>;

export interface Config {
  port: number;
  production: boolean;
  devAccounts: boolean;
  signingKey: string;
  hashKey: string;
  /** Undefined: turns answer "unavailable". */
  hfToken: string | undefined;
  model: string;
  /** Dollars per million tokens, used when the provider doesn't say what a call cost. */
  price: { input: number; output: number };
  store: 'memory' | 'firestore';
  database: string | undefined;
  freeActions: number;
  turnsPerAccountPerDay: number;
  turnsPerAddress: number;
  sessionsPerAddress: number;
  challengesPerAddress: number;
  newAccountsPerAddress: number;
  usdPerDay: number;
  usdTotal: number;
}

export const DEFAULT_MODEL = 'deepseek-ai/DeepSeek-V4.1-Flash-1214:fireworks-ai';

/** The token that `hf auth login` saved. For this computer only, never in production. */
export function savedHfToken(env: Env): string | undefined {
  if (env.NODE_ENV === 'production') return undefined;
  try {
    return readFileSync(env.HF_TOKEN_PATH ?? join(env.HF_HOME ?? join(homedir(), '.cache', 'huggingface'), 'token'), 'utf8').trim() || undefined;
  } catch {
    return undefined;
  }
}

function number(env: Env, name: string, fallback: number): number {
  const value = env[name];
  if (value === undefined || value === '') return fallback;
  const n = Number(value);
  if (!Number.isFinite(n) || n < 0) throw new Error(`${name} must be a number, 0 or more`);
  return n;
}

function secret(env: Env, name: string, production: boolean): string {
  const value = env[name];
  if (value && value.length >= 32) return value;
  if (value) throw new Error(`${name} must be at least 32 characters`);
  if (production) throw new Error(`${name} is needed`);
  // Only for this run: passes and counts don't survive a restart.
  return randomBytes(32).toString('hex');
}

export function loadConfig(env: Env = process.env): Config {
  const production = env.NODE_ENV === 'production';
  const devAccounts = env.RELAY_DEV_ACCOUNTS === '1';
  if (devAccounts && production) throw new Error('RELAY_DEV_ACCOUNTS=1 is not allowed in production');
  const store = env.STORE || 'memory';
  if (store !== 'memory' && store !== 'firestore') throw new Error('STORE must be "memory" or "firestore"');
  return {
    port: number(env, 'PORT', 8080),
    production,
    devAccounts,
    signingKey: secret(env, 'RELAY_SIGNING_KEY', production),
    hashKey: secret(env, 'RELAY_HASH_KEY', production),
    hfToken: env.HF_TOKEN?.trim() || savedHfToken(env),
    model: env.LLM_MODEL || DEFAULT_MODEL,
    price: { input: number(env, 'LLM_PRICE_INPUT', 0.075), output: number(env, 'LLM_PRICE_OUTPUT', 0.3) },
    store,
    database: env.FIRESTORE_DATABASE || undefined,
    freeActions: number(env, 'FREE_ACTIONS', 20),
    turnsPerAccountPerDay: number(env, 'TURNS_PER_ACCOUNT_PER_DAY', 60),
    turnsPerAddress: number(env, 'TURNS_PER_ADDRESS_PER_10_MIN', 30),
    sessionsPerAddress: number(env, 'SESSIONS_PER_ADDRESS_PER_HOUR', 10),
    challengesPerAddress: number(env, 'CHALLENGES_PER_ADDRESS_PER_HOUR', 20),
    newAccountsPerAddress: number(env, 'NEW_ACCOUNTS_PER_ADDRESS_PER_DAY', 5),
    usdPerDay: number(env, 'USD_PER_DAY', 0.5),
    usdTotal: number(env, 'USD_TOTAL', 10),
  };
}
