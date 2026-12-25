# What it costs

Measured on 2026-12-24 with the relay's own pipeline, 31 phrases, model DeepSeek V4.1 Flash through the Hugging Face router (Fireworks). Raw numbers: [costs-measured.json](costs-measured.json). The phrases are our own, so the 31 of 31 right is optimistic.

## One turn

| | Median |
|---|---|
| Requests to the model | 3 (a safety check, the action, its values) |
| Tokens in / out | 2,278 / 120 |
| Cost | **$0.000112** (mean $0.000120) |
| Time | 1.1 s |

Replies are templates and cost nothing. DeepInfra also works: $0.000082 and 1.2 s on 5 phrases.

## The free 20 actions

Assumption: 1.5 turns for each action, since some turns are small talk, questions back or refusals. So 30 turns, **about $0.0036 for a player who uses all 20**. Most will use fewer.

| Players who use all 20 | Model cost |
|---|---|
| 100 | $0.36 |
| 1,000 | $3.60 |
| 10,000 | $36 |

## Hosting

- Cloud Run, at most 1 instance, none when idle: inside the free allowance at these numbers. $0.
- Firestore: about 8 writes a turn. 20,000 writes a day are free, so about 2,500 turns a day cost nothing. After that about $0.0000072 a turn.

## The limits in the relay

- $0.50 a day and $10 in total, changed only by a new deploy. $0.50 is about 4,400 turns a day. $10 is the whole free allowance of about 2,700 players.
- When a limit is reached, or the Hugging Face credit is used up, the relay calls no model and the mod goes on with its own rules.
- Still open: small talk takes no free action, so an account can cost up to 60 turns a day ($0.007) for as long as it likes. The daily limit bounds it. A lifetime cap on turns is issue 26.

## A subscription, if it were allowed

Mojang's rules don't allow one (see [design.md](design.md)), so this is only to show the size of it.

Assumptions: a heavy paying player does 50 actions a day, so 2,250 turns a month, **$0.27 a month** in model cost. Card fees 2.9% + $0.30.

| Price a month | Left after fees and the player's own use | Share of players who must pay to cover the free ones |
|---|---|---|
| $1 | $0.40 | 0.9% |
| $2 | $1.37 | 0.3% |
| $3 | $2.34 | 0.2% |

Each free player costs $0.0036 once, so the fees matter far more than the model. At $2 a month, one paying player covers about 380 free ones.
