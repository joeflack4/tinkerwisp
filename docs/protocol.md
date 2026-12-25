# Relay protocol, version 1

JSON over HTTPS. The mod is the only client. All bodies are at most 4 KB. The relay logs no message text.

Every error is `{ "error": "<code>" }` with the status below. The mod has the words for each code; the relay sends none.

| Status | Code | The mod then |
|---|---|---|
| 400 | `bad_request` | uses its rules |
| 401 | `not_verified` | asks for a new pass once, then uses its rules |
| 402 | `free_used_up` | says so once, uses its rules |
| 429 | `slow_down` (with `retryAfter` seconds) | says so, uses its rules |
| 503 | `budget_spent` | says so once, uses its rules until the game restarts |
| 503 | `unavailable` | says so once, uses its rules for 5 minutes |

The mod never retries a turn by itself.

## GET /api/health

`{ "ok": true, "protocol": 1 }`

## POST /v1/challenge

Request `{ "name": "<player name>" }`. Answer `{ "nonce": "<32 hex>" }`. Valid for 60 seconds, once.

The mod computes `serverId = sha1hex("tinkerwisp:" + nonce)` (40 lower-case hex characters) and calls the game's own session service `joinServer(profile, accessToken, serverId)`. The access token goes to Mojang only.

## POST /v1/session

Request `{ "name": "<player name>", "nonce": "<32 hex>" }`.

The relay computes the same `serverId` and asks `https://sessionserver.mojang.com/session/minecraft/hasJoined?username=<name>&serverId=<serverId>`. On 200 it reads the account id.

Answer `{ "token": "<pass>", "expiresIn": 3600, "remaining": 20 }`. The pass is signed by the relay and holds a keyed hash of the account id and an expiry. Failure: 401 `not_verified`.

## POST /v1/turn

Header `Authorization: Bearer <pass>`.

Request:

```json
{ "text": "build me a small house here", "context": { "summary": "In a forest, daytime. Last build: none.", "canUndo": false } }
```

`text` is at most 300 characters. `summary` is at most 200, written by the mod from fixed words, never from other players' chat.

Answer:

```json
{
  "turnId": "<id>",
  "kind": "act",
  "calls": [ { "action": "build", "params": { "structure": "house", "size": "small", "material": "auto" } } ],
  "reply": "One small house coming up!",
  "remaining": 19
}
```

- `kind` is `act`, `chat`, `clarify` or `blocked`. Only `act` has calls, at most 2.
- Every `action` and value is from `shared/catalogue.json`. The mod checks again and drops what isn't.
- `reply` is at most 200 characters of plain text, from templates or checked by the relay.
- The relay takes one free action for each call when it answers. `remaining` is what is left after that.

## POST /v1/result

Header as above. Request `{ "turnId": "<id>", "done": 1, "failed": 0 }`. Once per turn, within 10 minutes.

The relay gives back one free action for each failed call, never more than the turn took. Answer `{ "remaining": 19 }`.
