# Tinkerwisp mod

Fabric mod for Minecraft Java 1.21.1 (Java 21, official Mojang mappings). This is the server side;
the chat, relay client and the helper's look come next.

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
```

The game test report is `build\gametest-report.xml`. The game tests need no EULA agreement: the test
server writes `eula=false` into `build\gametest\` and runs anyway. Do not use `runClient` on a machine
that is in use. `runServer` would need the EULA accepted.

## Layout

| Path | What |
|---|---|
| `src/main/java/dev/tinkerwisp/common/catalogue` | `Catalogue` (from `../shared/catalogue.json`), `Call`, `CallValidator` |
| `.../common/builder` | The builders. Plain Java, no Minecraft classes: they draw a `BuildPlan` |
| `.../common/net` | Packets `tinkerwisp:act` and `tinkerwisp:result` |
| `.../server` | `ActionExecutor`, `SafetyCheck`, `BlockRules`, `Placement`, `Restore`, `UndoData`, permissions, `/wisp` |
| `.../client` | Empty initializer for now |
| `src/test` | JUnit |
| `src/gametest` | Fabric game tests (their own small mod, not in the jar) |

The builders package is `builder`, not `build`, because the repository ignores folders named `build`.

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

As an operator in game: `/wisp do build structure=house size=small material=stone`, `/wisp do undo`.
The command goes through the same checks as the packet. It needs a player, not the server console.

## Adding a builder

1. Add the structure id to `build.params.structure.options` in `../shared/catalogue.json`.
2. In `common/builder/Structures.java`, write a method taking a `Canvas` and register it in the static
   block under the same id.
3. Draw in local coordinates: `u` right, `v` up (0 is the floor), `w` away from the player. Start with
   `prepare(...)`; pick sizes with `c.pick(tiny, small, medium, large, huge)`.
4. A new kind of block goes in `PlanBlock` (mark it `attached()` if it needs support) and in
   `server/BlockStates.java`.
5. Run `build` and `runGametest`: the tests go through every structure in the catalogue.
