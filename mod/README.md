# Tinkerwisp mod

Fabric mod for Minecraft Java 1.21.1 (Java 21, official Mojang mappings). It goes on the server and
on each player's game (in singleplayer that is one install).

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

## Build and test (Windows, PowerShell)

You need a Java 21 JDK. In this checkout it is kept in `..\.tools\` (ignored by git). Run from `mod\`:

```powershell
$env:JAVA_HOME = "D:\_Storage\projects\tinkerwisp\.tools\jdk21\jdk-21.0.13.1+2"
# Optional: keep Gradle's downloads on this drive instead of your user folder.
$env:GRADLE_USER_HOME = "D:\_Storage\projects\tinkerwisp\.tools\gradle-home"

.\gradlew.bat build        # compile, unit tests, build\libs\tinkerwisp-0.1.0.jar
.\gradlew.bat test         # unit tests only
.\gradlew.bat runGametest  # game tests on a headless test server: no window, no sound
.\gradlew.bat relayIntegrationTest  # needs the local relay below; uses the real model (under a cent)
.\gradlew.bat runE2e       # the whole slice, headless, against the local relay below (under a cent)
python tools\make_wisp_texture.py   # redraws Wisp's texture
```

For `relayIntegrationTest` and `runE2e`, start the relay first (see `..\relay\README.md`): in `..\relay`, run
`npm run build`, then `npm start` with `RELAY_DEV_ACCOUNTS=1` and `PORT=8787`. Another
address for `runE2e`: add `"-Dtinkerwisp.e2eRelay=http://127.0.0.1:PORT"`.

The game test report is `build\gametest-report.xml`. The game tests need no EULA agreement: the test
server writes `eula=false` into `build\gametest\` and runs anyway. Do not use `runClient` on a machine
that is in use. `runServer` would need the EULA accepted.

## Layout

| Path | What |
|---|---|
| `src/main/java/dev/tinkerwisp/common/catalogue` | `Catalogue` (from `../shared/catalogue.json`), `Call`, `CallValidator` |
| `.../common/builder` | The builders. Plain Java, no Minecraft classes: they draw a `BuildPlan` |
| `.../common/net` | Packets `tinkerwisp:act`, `tinkerwisp:result` and `tinkerwisp:hello` |
| `.../common/rules`, `.../common/privacy` | Requests understood without a network; the stop for private details |
| `.../common/entity` | The `tinkerwisp:wisp` entity |
| `.../server` | `ActionExecutor`, `SafetyCheck`, `BlockRules`, `Placement`, `Restore`, `UndoData`, permissions, `WispKeeper`, `/wispdo` |
| `.../client` | Chat and `/wisp`, the real join, the link to the game |
| `.../client/chat` | `Conversation`: consent, privacy, relay or rules, results. No Minecraft classes |
| `.../client/relay` | `RelayClient` and settings. No Minecraft classes |
| `.../client/render` | Wisp's model and renderer |
| `src/test` | JUnit |
| `src/gametest` | Fabric game tests (their own small mod, not in the jar) |
| `src/e2e` | One game test through a real relay, run only by `runE2e` |

The builders package is `builder`, not `build`, because the repository ignores folders named `build`.

## For players

Start a chat message with `wisp` (or `hey wisp`): `wisp, build a small house here`. The message is kept
by the mod and not shown to other players. `/wisp <anything>` does the same.

| Command | |
|---|---|
| `/wisp help` | What to say |
| `/wisp online`, `/wisp online yes`, `/wisp online no` | See or change the answer about the online helper |
| `/wisp left` | Free online turns left, as of the last answer |
| `/wisp come`, `/wisp dismiss` | Call Wisp over, or send it away |

The first time, Wisp asks before anything is sent. Until the answer is yes, only the built-in rules are
used. Settings are in `config/tinkerwisp-client.json` (`online`, and optionally `relayUrl`; the system
property `-Dtinkerwisp.relayUrl=...` wins). Only https addresses work, or http to `localhost`.

With the online helper on, the relay gets the player's game name, what was said to Wisp, and a line of
fixed words (day or night, weather, the last build). Mojang gets the usual "join" call with the access
token. Text that looks private (email, phone, address, name, school, password, age) is stopped in the
game first. This catches common forms only.

## Check by hand in the game

Nothing here has been seen in a running game client. Please check:

- [ ] Wisp's look: body, face, wings, glow, bob, the name tag, and that it faces you and moves smoothly.
- [ ] The question: the lines read well, and both buttons work when clicked.
- [ ] Chat: a `wisp, ...` message does not reach other players; other messages do.
- [ ] `/wisp` and its commands, including suggestions.
- [ ] The online helper with a real account (this is the only test of the Mojang join).
- [ ] Offline or unverified account: one message, then simple requests still work.
- [ ] Joining a server without the mod: one kind message.
- [ ] The "Wisp is thinking..." hint above the hotbar.

## Rules the server applies

- **Replaceable:** air; short and tall grass, ferns, dead bushes, dandelions, poppies, loose snow;
  dirt, grass block, coarse dirt, podzol, rooted dirt, mycelium, mud, stone, granite, diorite,
  andesite, deepslate, tuff, sand, red sand, gravel, clay. Water only under a bridge. Nothing else:
  no logs, leaves, crafted blocks or anything with an inventory.
- **Also refused:** natural blocks above the floor with air under them (a dirt roof), changing a block
  next to a torch, sign, rail, crop or other small thing, lava nearby, clearing next to water, and
  burying or knocking off players, pets, armour stands or paintings.
- **Flatten** skips (does not refuse) any column holding something else.
- **Undo** restores a spot only if the same kind of block is still there, keeps blocks that hold
  something of yours, and remembers the last 10 changes per player, saved with the world.
- **Who:** the host, operators (level 2), or everyone with `allowEveryone`. In survival and adventure,
  `give_block`, `set_time` and `set_weather` also need level 2 or cheats on. Adventure players without
  level 2 cannot build, flatten or light up.
- **Pace:** at most 2 calls a request, then 2 seconds of waiting for each. `undo` never waits.

Settings are in `config/tinkerwisp-server.json`, written on first start: `allowEveryone` (false),
`maxBlocks` (6000, the most), `enableTimeWeather` (true), `enableGive` (true).

## Trying it by command

As an operator in game: `/wispdo build structure=house size=small material=stone`, `/wispdo undo`.
The command goes through the same checks as the packet. It needs a player, not the server console.
(`/wisp` is the player's own command.)

## Adding a builder

1. Add the structure id to `build.params.structure.options` in `../shared/catalogue.json`.
2. In `common/builder/Structures.java`, write a method taking a `Canvas` and register it in the static
   block under the same id.
3. Draw in local coordinates: `u` right, `v` up (0 is the floor), `w` away from the player. Start with
   `prepare(...)`; pick sizes with `c.pick(tiny, small, medium, large, huge)`.
4. A new kind of block goes in `PlanBlock` (mark it `attached()` if it needs support) and in
   `server/BlockStates.java`.
5. Run `build` and `runGametest`: the tests go through every structure in the catalogue.
