# Tinkerwisp relay

The small HTTP service between the mod and the model. It proves the account, keeps the limits and the dollar budget,
and turns a message into calls from the closed catalogue. The contract is [../docs/protocol.md](../docs/protocol.md).
Node 22, `node:http`, one runtime dependency (`@google-cloud/firestore`). GPL-3.0-or-later.

## Commands

```bash
npm ci
npm run typecheck
npm test                 # offline
npm run sync-catalogue   # after shared/catalogue.json changes
npm run measure          # real model, stops at $0.05, writes ../docs/costs-measured.json
npm run build
```

Run it on this computer (memory store, no Mojang check). Without `HF_TOKEN` it uses the token that `hf auth login` saved.

```bash
npm run build
RELAY_DEV_ACCOUNTS=1 PORT=8787 npm start
```

```powershell
npm run build
$env:RELAY_DEV_ACCOUNTS = '1'; $env:PORT = '8787'; npm start
```

Deploy, from the repo's root. The two secrets and the token come from Secret Manager (the secret names are examples; create them first).

```bash
gcloud run deploy tinkerwisp-relay --source relay --project PROJECT --region us-central1 \
  --allow-unauthenticated --max-instances 1 \
  --set-env-vars STORE=firestore,FIRESTORE_DATABASE=DATABASE \
  --set-secrets HF_TOKEN=tinkerwisp-hf-token:latest,RELAY_SIGNING_KEY=tinkerwisp-signing-key:latest,RELAY_HASH_KEY=tinkerwisp-hash-key:latest
```

The service account needs `roles/datastore.user` and access to those secrets. `FIRESTORE_DATABASE` can be left out for the default database.

`catalogue.json` is a checked-in copy of `../shared/catalogue.json`, so that `relay/` alone is the whole build context.
A test fails when the two differ.

## Environment

| Name | Default | |
|---|---|---|
| `PORT` | 8080 | Listens on 0.0.0.0 |
| `HF_TOKEN` | saved login, never in production | Without one, turns answer `unavailable` |
| `RELAY_SIGNING_KEY` | random outside production | Signs passes. 32 characters or more. Needed in production |
| `RELAY_HASH_KEY` | random outside production | Hashes account ids. 32 or more. Changing it resets everyone's counts |
| `RELAY_DEV_ACCOUNTS` | off | `1` accepts any valid name. Refused when `NODE_ENV=production` |
| `STORE` | `memory` | `firestore` in production |
| `FIRESTORE_DATABASE` | the default database | |
| `LLM_MODEL` | `deepseek-ai/DeepSeek-V4.1-Flash-1214:fireworks-ai` | |
| `LLM_PRICE_INPUT`, `LLM_PRICE_OUTPUT` | 0.075, 0.3 | Dollars per million tokens, when the provider doesn't say what a request cost |
| `FREE_ACTIONS` | 20 | Per account, for life |
| `TURNS_PER_ACCOUNT_PER_DAY` | 60 | |
| `TURNS_PER_ADDRESS_PER_10_MIN` | 30 | |
| `SESSIONS_PER_ADDRESS_PER_HOUR` | 10 | |
| `CHALLENGES_PER_ADDRESS_PER_HOUR` | 20 | |
| `NEW_ACCOUNTS_PER_ADDRESS_PER_DAY` | 5 | |
| `USD_PER_DAY` | 0.50 | |
| `USD_TOTAL` | 10 | |

The Docker image sets `NODE_ENV=production`.

## Stored and logged

- **Stored:** for a keyed hash of the account id, the free actions used and today's turns; dollars spent by day and in total.
- **In memory only:** nonces, turns waiting for a result (10 minutes), and limits by a salted hash of the address. A restart forgets them.
- **Logged:** one JSON line per request with path, status, error code, time, and for turns the kind, calls, requests, tokens and cost. Never the text, reply, name, nonce, pass or address.

## Choices worth knowing

- The model only chooses from the catalogue (`vendor/effects`, see its NOTICE). Replies are templates.
- A message can take up to 5 model requests (the safety check, then up to two parts with two questions each) and returns at most 2 calls.
- Nothing is remembered between messages, so "make it bigger" doesn't work yet.
- A failed or timed-out request keeps its estimated cost in the budget if it may still be charged.
- Unknown paths answer 404 and wrong methods 405, both with `bad_request`.
