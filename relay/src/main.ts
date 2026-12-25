import { loadConfig } from './config.js';
import { createRelay } from './server.js';
import { MemoryStore, type Store } from './store.js';

const config = loadConfig();
let store: Store;
if (config.store === 'firestore') {
  const { FirestoreStore } = await import('./firestore.js');
  store = new FirestoreStore(config.database);
} else store = new MemoryStore();

const server = createRelay({ config, store });
server.listen(config.port, '0.0.0.0', () => {
  console.log(JSON.stringify({ listening: config.port, store: config.store, devAccounts: config.devAccounts, model: config.model, hasToken: config.hfToken !== undefined }));
});
for (const signal of ['SIGTERM', 'SIGINT'] as const) process.on(signal, () => server.close(() => process.exit(0)));
