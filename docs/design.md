# Tinkerwisp: design

A Fabric mod that adds Wisp, a small floating helper you talk to in chat. Wisp builds whole things (a house, a tower, a bridge) and does a few other jobs, and can take its last build back. It works right after install, with no key and no setup.

Status: first version in progress. See the [board](https://github.com/joeflack4/tinkerwisp/issues) for what is left.

## Why build it

Research on 2026-12-24 ([competitors](research/competitors.md)) found many AI companions and many text-to-build mods, and a narrow gap between them:

- Almost all need a key, a local model, a desktop app or a paid plan. The few that need none don't build.
- Most builders let the model write blocks, commands or code. Results vary and can wreck a base.
- No live mod was found with all of: no setup, a visible helper, dependable whole builds, undo, and never touching what the player built.

The closest are Player2 AI NPC (needs its desktop app, says complex building is unsupported) and Voxelwright (needs a paid Claude plan and Claude Code). The gap is in packaging and dependability, not in the idea. A leader could close it in one update.

## Rules that shape it

Checked at the source on 2026-12-24. Details and links: [research/rules.md](research/rules.md). Not legal advice.

| Rule | Source | What it means here |
|---|---|---|
| A mod may not check whether a player has access to out-of-game products or services that affect in-game features | [Minecraft Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines), "Extended functionality and modifications" | **No paid subscription and no selling of actions.** Not built. |
| Don't try to make money from mods | [Minecraft EULA](https://www.minecraft.net/en-us/eula) | Same. Donations are unclear, so none in the mod. |
| Own name first, not an official look, a disclaimer | Usage Guidelines, naming | The name is Tinkerwisp. Every page carries "NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT." |
| A project whose contents are mainly AI output may not be listed publicly; AI use must be disclosed; no AI-made page images | [Modrinth Content Rules](https://modrinth.com/legal/rules) section 6, [their explanation](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai) | **This mod is written by AI agents, so a public Modrinth listing is likely to be refused.** We disclose it, and release on GitHub first. Joe decides about Modrinth (unlisted, or after enough of his own work). The icon and screenshots must be made by a person. |
| Data sent to an outside server needs clear disclosure | Modrinth Content Rules 1 | The mod asks before the first message is sent and says what goes where. |
| Children's privacy (COPPA, GDPR) applies even when nothing is stored | [rules.md](research/rules.md) section 5 | Nothing is sent until the player says yes. Private details are stopped in the mod. No message text is stored or logged. An age question is an open decision for Joe. |
| Model provider terms on minors are unclear | rules.md section 4 | Open question for Joe before a public release. No Jev. |

The free allowance is a cost cap that is the same for everyone, not something bought. The guideline's wording could still be read against any limit tied to an outside service, so this stays an open risk.

## How it works

```
 player types "wisp, build me a small house here"
        |
   [mod, client side]  asks first time; stops private details; nothing goes to the game server's chat
        |  HTTPS, text + a one-line summary
   [relay, ours]       proves the account, checks limits and budget, asks the model closed questions
        |  { action: build, structure: house, size: small, material: auto }
   [mod, server side]  checks the call against the catalogue, the place and permissions, then builds
        |
   Wisp flies there, the house goes up, "undo" takes it back
```

- **The model only chooses.** Each question has a fixed list of answers. Nothing the model writes is run, placed or shown as a command. The calls that come back are checked again by the mod against `shared/catalogue.json`.
- **The game's server side decides.** It checks every value, the permission of the player, the size, and what is in the way.
- **Without the relay it still works.** Plain requests ("build a small stone house", "undo", "make it day") are understood by rules inside the mod, with no network. That is also what happens when the free actions are used up, the budget is spent, or the service is down. One clear message, no retries.

### Parts

| Part | Where | What |
|---|---|---|
| Mod | `mod/` | Fabric, Minecraft 1.21.1, Java 21. Wisp, the builders, undo, the rules, the relay client. |
| Relay | `relay/` | Node 22 on Cloud Run. Holds the model token. Limits, budget, the decision pipeline. |
| Catalogue | `shared/catalogue.json` | The actions and their closed choices. Read by both. |

### Loader and version

Fabric on **1.21.1** first: the version most mods support (about 21,000 Fabric projects on Modrinth against 4,600 for 26.4.1), Java 21, and well documented. A port to 26.x (Java 25, unobfuscated) and NeoForge are tickets.

### Actions in the first version

| Action | Closed choices |
|---|---|
| `build` | structure (house, cabin, tower, wall, bridge, fountain, well, pyramid, campfire, path, garden), size (tiny to huge), material (auto, wood, stone, brick, sandstone, glass, snow) |
| `undo` | the last build or flatten by this player |
| `set_time` | day, noon, sunset, night |
| `set_weather` | clear, rain, thunder |
| `give_block` | a short list of blocks; 1, 16 or 64 |
| `flatten` | small, medium, large |
| `light_up` | small, medium, large: torches on dark ground nearby |

Builders are our own, ported from Speech Craft's generators. They draw into a list of block changes first, so a build can be checked, counted and undone as a whole.

### Never harming what the player built

- A build goes ahead only if everything it would replace is air, plants or natural ground (a fixed list), and nothing there has an inventory. Otherwise Wisp says something is in the way.
- Undo puts back exactly what was there, and only where the block is still the one Wisp placed. What the player changed afterwards stays.
- At most 6,000 blocks a build, placed over several ticks.

### Who may use it

Singleplayer: the player. On a server: operators by default (a setting can open it up), and the mod must be on the server and the client.

## Money and abuse

- **The model token is only in the relay**, in Google Secret Manager. It is not in the mod, the repo or the logs.
- **Proving the account.** The relay gives a random number. The mod derives a server id from it and does the game's normal "join" with Mojang. The relay asks Mojang's `hasJoined`. The player's access token never leaves the game, and a relay cannot reuse the join anywhere else. The relay then gives a signed pass for one hour.
- **Limits**, all set in the relay: 20 free actions per account (only actions that were really done count; failed ones are given back), a cap on chat turns per account, limits per address, at most 1 instance.
- **Budget in the service itself**: a daily and a total limit in dollars, kept in a database. When one is reached the relay answers "budget spent" and calls no model. The limits are far below Joe's credit.
- **Stored**: a keyed hash of the account id with its counts, and the day's spending. No names, no message text, no addresses on disk.
- **Offline or unverified accounts** get the rules only.

### What a turn costs

Measured in Speech Craft on 120 phrases with DeepSeek V4.1 Flash: about $0.064 for 1,000 decisions and $0.046 for 1,000 safety checks. Replies here are templates. So a turn is about **$0.00011**. Our own measurements go in [costs.md](costs.md).

## Left out of the first version

Voice, previews, survival costs, building "there" or next to things, castles and other large plans, furnishing, several steps in one message, multiplayer for non-operators, languages other than English, NeoForge, 26.x.
