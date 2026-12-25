# Minecraft Java "talk to an AI and it acts" competitors

Read on 2026-12-24 (web only, nothing installed, no logins, no jars downloaded).

**The idea tested:** Modrinth mod, works right after install, no API key or setup (author's relay pays, about 20 free actions per player account), visible companion, whole builds from curated generators picked through closed choices (no model-written commands, code or block lists), undo, never harms player builds, previews, singleplayer first.

**Short answer:** the parts exist, the whole combination was not found. No live mod found that gives keyless, hosted, whole-building generation with preview and undo. "Free AI companion" alone is not a gap.

**How to read the facts**
- "MR" = Modrinth downloads from its API on 2026-12-24. "CF" = CurseForge downloads via api.cfwidget.com (a third-party mirror), same day.
- "Not stated" means the pages I read did not mention it. It does not prove the feature is absent. I did not test any mod.

## 1. Closest projects

| Project | Entity | Acts / builds | Model paid by / setup | Undo | Downloads |
|---|---|---|---|---|---|
| Player2 AI NPC | yes | acts; no complex building | Player2 free tier; desktop app | not stated | MR 111,429; CF 267,372 |
| Open Companions (ex-VoxelMind) | yes + builder fairy | builds, fills | built-in free daily AI, one sign-in | yes (builder edits) | CF 18,018; discontinued |
| Voxelwright (ex-CRAFT AI) | not stated | builds well | your Claude Pro/Max + Claude Code | yes, journal + zones | not found |
| CraftyAI | no (chat) | commands, tasks | hosted free, auto-minted key | not stated | MR 4,156 |
| Core Companion | yes | acts, builds bases | your Ollama / OpenAI-compatible | not stated | MR 12,481 |
| Steve AI (fork) | yes | builds 7-ish types | your Groq/OpenAI/Gemini key | not stated | MR 6,713 |
| AI Pal | yes | builds | optional LLM; rules otherwise | not stated | MR 1,179 |
| Smart NPC | yes | builds houses on its own | local model bundled via llama.cpp | not stated | MR 6,524 |
| MC Build Studio | no | builds, part by part | your Claude/ChatGPT plan; $9/month after 5 free builds; Windows app | yes, per part | not found |
| Higgsfield AI | no (wand) | prompt structures | OpenRouter key | not stated | MR 450 |
| BuildAI (HancoRabie) | no | blueprint builds | OpenAI key or ChatGPT routing | yes + ghost preview | GitHub, 0 stars |
| AI Builder Mod (AI-GEN-MC) | no | builds, runs commands | key or a keyless default provider (unverified) | yes, undo/redo | GitHub, 5 stars |
| AI-Buddies | yes | companions, chat commands | no key, no cloud (rules) | not stated | CF 2,252 |
| AI Player | yes | acts | own key / local | not stated | MR 176,675 |
| CreatureChat | existing mobs | chat + follow/attack | own key, local, or paid token shop | not applicable | MR 200,321; CF 212,927 |

### 1.1 Player2 AI NPC + PlayerEngine
- https://modrinth.com/mod/player2npc and https://modrinth.com/mod/playerengine
- Embodied companions with characters and voice. Natural-language gathering, fighting, mining, placing blocks. The PlayerEngine page says complex building is **not yet supported**.
- Cost: https://player2.game/faq says players pay nothing, get a free daily recharge for premium models and a free gpt-oss-120b model. Requires the Player2 desktop app kept open. A competitor's page (neocortex.link) says each call draws from the signed-in player's balance (unverified).
- Fabric, NeoForge, Forge; 1.20.1 to 1.21.1 only (no 26.x listed). MIT. Updated 2026-07-19. CF file dates to 2026-07-17.

### 1.2 Open Companions (formerly VoxelMind)
- https://www.curseforge.com/minecraft/mc-mods/voxelmind-ai-companions
- The nearest thing to the idea that has existed: companion with a real player body (walks, mines, builds, eats, sleeps), a **Builder fairy that fills, builds and undoes edits**, and a "God" that runs commands. New installs start on a "free daily AI power with one sign-in" service built into the mod; alternatives are own key or local model. The page does not name the free service (search snippets point to Player2, unverified).
- **No longer developed**; 0.6.0 is final. Its author's prepaid AI service ("VoxelMind Sparks") has ended. The same name now sells a separate Windows game: EUR 19.99 with 50 villager-hours of thinking time (https://voxel-mind.com/pricing/).
- Fabric, 1.21 to 26.2. CF 18,018. Last file 2026-10-31. License: not read.
- Not stated: preview, protection of player builds, curated generators.

### 1.3 Voxelwright (formerly CRAFT AI)
- https://www.voxelwright.online/ (would not resolve from this machine; facts from search summaries and the third-party guide https://thegrowthengine.net/build-in-minecraft-with-ai, so **secondhand**)
- Press K, describe it; your own Claude Code plans and places blocks through game commands (20 in-game tools).
- **Undo restores exactly what was there**, chest contents included (journal up to 400,000 blocks per dimension). **Zones**: the game refuses changes outside them. Up to 100,000 blocks per build. Preview not mentioned.
- Mod free, no account or key for the mod, but needs Claude Pro ($20/month) or higher.
- Fabric, Forge, NeoForge; 26.3 only; Java 25. Version 0.14.1 (renamed 2026-10-16). Downloads and license not found.

### 1.4 CraftyAI
- https://modrinth.com/mod/craftyai , https://github.com/DemonZ-Development/craftyai-client
- **This is the "no key, author's relay pays" model, already live.** "Auto-Mint Key" button on clients, automatic on servers. Free: 500,000 tokens and 100 requests a day; higher tiers exist (prices not listed). Own key optional.
- Chat, surroundings analysis, scheduled tasks, time/weather/heal/items, /locate, approved commands with confirmations. No body, no building generators, no undo stated.
- Bukkit/Paper/Fabric/Forge/NeoForge; 1.8.9 to 26.4. Apache-2.0. Updated 2026-12-17. MR 4,156.

### 1.5 Core Companion - AI Player
- https://modrinth.com/mod/core-companion
- Polished persistent companion with diary, memory, job board, teachable routines, farm plots, base work. Player controls whether it may break or place blocks or use chests.
- You bring the model: local Ollama or an OpenAI-compatible endpoint.
- Fabric (1.20.1 to 26.4 beta), NeoForge and Forge on some versions. All Rights Reserved after 2.7.0. Updated 2026-12-21. MR 12,481. No curated whole builds, preview or undo stated.

### 1.6 Steve AI (maintained fork)
- https://modrinth.com/mod/steve-ai , https://github.com/gnustella-lab/Steve-AI (original: https://github.com/YuvDwi/Steve, 1,382 stars, last push 2026-07-28)
- Visible agents build houses, castles, towers, barns, walls, platforms block by block from inventory, with teams splitting a build. That is already "curated builds by a companion".
- Simple orders (including "build a tower") work **with no key**; open-ended ones need Groq/OpenAI/Gemini. Config file edit, commands need operator or cheats.
- Forge and NeoForge; 1.20 to 1.20.6 and 26.3 listed. MIT. Updated 2026-12-24. MR 6,713. Undo/preview not stated.

### 1.7 AI Pal
- https://modrinth.com/mod/ai-pal
- Synthetic players with survival inventory; gather, explore, build, farm, fight. Designed as about 95% deterministic engine, 5% LLM, which is close to the idea's safety philosophy. LLM optional.
- Fabric, 1.21 to 26.3. All Rights Reserved. Updated 2026-11-07. MR 1,179.

### 1.8 Smart NPC
- https://modrinth.com/mod/smart-npc
- Player-like NPCs that gather, mine, fish, farm, build houses, fight. Chat uses a bundled llama.cpp and custom model (Windows path shown), so no key. They live their own lives; not a build-on-request assistant.
- Fabric, Forge, NeoForge; 1.20.1 to 26.3. GPL-3.0. Updated 2026-12-21. MR 6,524.

### 1.9 MC Build Studio
- https://mcbuildstudio.com/minecraft-ai-build-generator/
- Windows app plus mod. AI builds shell, roof, rooms as separate undo steps; 3D walk-through preview with cutaway; export and paste. 5 free builds (50x50x50), then $9/month, plus your own Claude Pro or ChatGPT plan. In-game mod is 1.21.1 NeoForge only. Protection not described.

### 1.10 Text-to-structure mods with keys (no companion)
- **BuildGPT** https://modrinth.com/mod/buildgpt : ChatGPT block output; OpenAI key with credits; bounding box; **no undo** (stated). Fabric/Quilt 1.21.2 to 26.2. CC0. MR 15,705. Updated 2026-04-12.
- **falcraft** https://modrinth.com/mod/falcraft : by the fal.ai team; image to 3D to voxels; **ghost preview**; own fal.ai key, about $0.03 a build. Fabric 1.21.1. CC0. MR 2,743. Updated 2025-12-11.
- **Higgsfield AI** https://modrinth.com/mod/higgsfield-ai : Architect's Wand; Higgsfield sign-in for media, OpenRouter key for structures. NeoForge 1.21.1. ARR. MR 450. https://higgsfield.ai/plugins/minecraft describes in-game authorization and credits, which conflicts with the Modrinth page (unverified).
- **BuildAI (mod)** https://github.com/HancoRabie/BuildAI : blueprint, ghost preview, confirm, safe undo, survival with cheats off. Developer prototype, OpenAI key. Fabric 1.21.1. GPL-3.0.
- **AI Builder Mod** https://github.com/preert/AI-GEN-MC : multi-provider, `/ai undo` and `/ai redo`. Fabric 1.21.1. Apache-2.0.
- **Minedit** https://www.curseforge.com/minecraft/mc-mods/minedit : model writes builder code inside a selected box; undo via `/reset build`; OpenRouter/Codex/Cursor. NeoForge 26.1.2. CF 345.
- **Sightbuild**: client Fabric 26.3; scans terrain, AI blueprint hologram; auto-builds in Creative only; own Anthropic or Gemini key (news reports only, unverified; no listing found). https://www.feed-the-mods.com/new-minecraft-mod-uses-google-s-gemini-ai/

## 2. The rest, one line each

- [MCPFabric](https://modrinth.com/mod/mcpfabric): 114 MCP tools for Claude etc. to play and build; `.schem`; bring your own client. MR 9,496.
- [SecondBrain](https://modrinth.com/mod/secondbrain): LLM player NPCs; Ollama, Player2 or OpenAI. MR 31,159.
- [Mindcraft](https://github.com/mindcraft-bots/mindcraft): LLM bots that write and run code; own keys; 6,147 stars; MIT; not a mod.
- [Nova](https://modrinth.com/mod/nova-2.0): companion that builds from blueprints; 6-hour trial then license key. MR 2,426.
- [Frens](https://modrinth.com/mod/mcfrens): companions, basic building; optional Ollama. MR 2,553.
- [Asistant](https://modrinth.com/mod/asistant): voice companion with full command access; own key. MR 579.
- [Nexa AI](https://modrinth.com/mod/nexa-ai): **removed its free built-in AI because the author's bill grew too big**; now own key. MR 3,891.
- [AI Chat](https://modrinth.com/mod/chatai): embedded Groq key, chat only. MR 7,156.
- [Nekostul AI Companion](https://modrinth.com/mod/nekostulaicompanion): offline structured house building, no key. MR 2,553.
- [AI Companion (CF)](https://www.curseforge.com/minecraft/mc-mods/ai-companion-fabric): own llama.cpp/Ollama/API; builds. CF 6,091.
- [Yudiiee AI Companion](https://github.com/Yudiiee/Ai-Companion-Bot): 26.3 bots that build a house; works without an LLM.
- [Gemini AI Companion Bots](https://www.curseforge.com/minecraft/mc-mods/gemini-ai-companion-bots): NeoForge 26.3; builder role. CF 830.
- [AI Builder Assistant](https://modrinth.com/mod/ai-builder-minecraft-ai-assistant): 1.20.4, own key, says AI operations are irreversible. MR 1,365.
- [AIBuilder](https://modrinth.com/plugin/ai-builder): DeepSeek JSON plans, Spigot. MR 1,203.
- [BuildAI plugin](https://modrinth.com/plugin/buildai): LLM structures; own provider. MR 1,716.
- [Builder - Ai](https://modrinth.com/plugin/builder-ai): Gemini/Claude key, Paper. MR 424.
- [MC-AI-Build-Assistant](https://modrinth.com/mod/mc-ai-build-assistant): approve then place; Ollama/OpenAI. MR 765.
- [vibeconstruct](https://modrinth.com/mod/vibeconstruct): Gemini key. MR 631.
- [just let me do it](https://modrinth.com/mod/just-let-me-do-it): Copper Golem builder; OpenRouter key. MR 235.
- [Craftpilot](https://modrinth.com/mod/craftpilot): local ML block suggestions as ghost overlay; needs companion program and GPU. MR 2,851.
- [OCK Blueprint Builder](https://modrinth.com/mod/ock-blueprint-builder): paste AI JSON, hologram, build by hand. MR 323.
- [MineAgent](https://modrinth.com/mod/mineagent): assistant with approval steps; own LLM. MR 501.
- [Comparator](https://modrinth.com/plugin/comparator): Paper chat agent. MR 316.
- [AI Friend by Kurzer](https://modrinth.com/mod/ai-friend-by-kurzer): OpenRouter key. MR 2,348.
- [Talos](https://modrinth.com/mod/metropolize-companions): bot that explores and crafts. MR 18,756.
- [AI Companion Mod](https://modrinth.com/mod/ai-companion-mod): reactive chat companion; own key. MR 8,951.
- [Smart Maid](https://modrinth.com/mod/smartmaid): rule-driven maid; optional desktop chat app. MR 152.
- Web generators (Block Dreamer, Photo2Skin, Spaleforce, genMC): subscriptions or agent setup, export files, not an in-game companion. Seen in search summaries only.

## 3. Versions, loaders, Java

- **Latest release:** 26.4.1 (2026-12-17); 26.4 was 2026-12-08, 26.3 2026-09-15, 26.2 2026-06-16, 26.1 2026-03-24. Source: https://piston-meta.mojang.com/mc/game/version_manifest_v2.json
- **Year-based numbers:** year.drop.hotfix since 26.1 (https://www.windowscentral.com/gaming/minecraft/minecraft-changing-update-version-numbers-december-2025).
- **Java:** 26.1 and 26.4.1 need **Java 25**; 1.21.11 needs Java 21 (from the version JSONs).
- **Obfuscation has ended** from 26.1: the 26.x version JSONs ship no mappings files; Fabric and NeoForge confirm (https://fabricmc.net/2026/03/14/261.html, https://neoforged.net/news/26.1release/).
- **Fabric** supports 26.4.1 (loader 0.20.1, stable). **NeoForge** has 26.4.1 builds, **beta only** so far (26.4.1.5-beta).

### Modrinth mods listing each version (total_hits, mods only)

| Version | Fabric | NeoForge | Forge | Quilt |
|---|---|---|---|---|
| 1.20.1 | 18,687 | 5,468 | 26,506 | 5,206 |
| 1.21.1 | 21,319 | 23,803 | 5,995 | 5,166 |
| 1.21.11 | 19,357 | 9,211 | 5,020 | 4,823 |
| 26.1.2 | 15,119 | 9,850 | 3,998 | 3,928 |
| 26.2 | 15,499 | 8,233 | 4,045 | 3,967 |
| 26.3 | 12,632 | 7,403 | 3,590 | 3,505 |
| 26.4 | 6,456 | 3,884 | 2,109 | 2,110 |
| 26.4.1 | 4,586 | 2,868 | 1,536 | 1,618 |

**200 mods created in 2026, ranked by follows:** 1.21.1: 174; 26.1.2: 118; 26.2: 113; 1.20.1: 115; 1.21.11: 108; 26.3: 108; 26.4: 55. Loaders: NeoForge 164, Fabric 151, Forge 107, Quilt 17.

**200 most-downloaded mods:** 1.20.1 and 1.21.1: 198 each; 26.1.2: 176; 26.3: 154; 26.4: 134. Fabric 189, NeoForge 170, Forge 160.

**Cumulative file downloads by game version (old versions have had longer):** Fabric API: 1.21.11 49.7M, 1.21.1 45.5M, 1.20.1 45.2M, 26.2 26.4M, 26.1.2 18.8M, 26.3 17.2M. Sodium: 1.21.1 61.0M, 1.21.11 45.7M, 1.20.1 36.1M, 26.2 21.0M.

**Suggested target:** Fabric first on the current 26.x line (26.3 and 26.4.x, Java 25, no obfuscation, simple to keep current), with 1.21.1 (NeoForge and Fabric) as the second target because it is still where the large modded audience is. This is a judgement, not a measured fact.

## 4. Case that there is no gap

1. Keyless free already exists: CraftyAI auto-mints a hosted key; Player2 is free with a daily recharge; AI Chat ships a key.
2. A free-AI companion with a builder fairy and undo already existed (Open Companions) and still works.
3. Companions that build are common: Steve AI, Core Companion, AI Pal, Smart NPC, Frens, and Steve AI even does simple builds with no key.
4. Safety features exist: Voxelwright has exact undo and protected zones; BuildAI and falcraft have previews.
5. The category is crowded and fast-moving: dozens of projects, many new in 2026, so a new listing is easy to miss. Leaders have 100k to 270k downloads; most newcomers stay under a few thousand.
6. The model is replaceable: any leader could add curated generators in an update.
7. Economics have pushed others out: Nexa dropped its free AI over cost, and VoxelMind ended its prepaid service.

## 5. Case that there is a gap

1. No mod found combines: install-only hosted AI, visible companion, reliable whole builds, preview, undo, protection of player blocks.
2. Zero setup is rare in practice. Player2 needs a desktop app and account; Voxelwright needs a paid Claude plan and Claude Code; most others need a key or a local model.
3. The keyless ones do not build (CraftyAI, AI Chat); Player2 NPC states complex building is unsupported.
4. Builders mostly let the model emit blocks, commands or code, so results vary; the BuildAI plugin's own page says models are generally not good enough to build anything good. Curated generators with closed choices are a real difference for reliability and cost (a tiny classification call per action).
5. Preview + undo + never overwriting player blocks in one survival-friendly product was not found. Several state no undo at all.
6. Version coverage is patchy: Player2 NPC stops at 1.21.1; Voxelwright is 26.3 only.
7. Nexa's and VoxelMind's trouble was open-ended chat cost. A hard cap of 20 small calls bounds that.

## 6. Conclusion

**There is a narrow gap, in execution and packaging, not in the concept.** "AI companion for Minecraft" and "text to build" are both crowded. "Install it, say what you want, see a ghost, get a good building, undo if you like, nothing of yours is touched" was not found in any live project.

Risks to weigh:
- The gap is narrow and could be closed by one update from an existing project.
- 20 free actions is a demo, not a product. Decide what happens at action 21 (pay, own key, or stop) before building. CreatureChat's token shop and VoxelMind show paid paths exist; I found no revenue data.
- Accounts can be multiplied to farm free actions; the relay needs rate limits and a spend cap.
- Curated generators trade variety for reliability. If users type things outside the catalogue, the mod must say so well.
- Not checked: whether Mojang's usage guidelines and Modrinth's content rules allow the paid tier you might want. Check before adding payments.

### The two closest competitors
1. **Player2 AI NPC** (closest on "free, keyless, visible companion that acts", and by far the biggest audience). Does: embodied companions, natural language, gathering, fighting, free daily AI, voice. Does not: work without its desktop app, do complex building, list any version past 1.21.1, or state undo, preview or build protection.
2. **Voxelwright** (closest on "describe it and it gets built safely"). Does: exact undo, protected zones, large builds. Does not: work without a paid Claude plan and Claude Code, state a preview or a companion entity, or support versions before 26.3.

Worth studying: **Open Companions** (nearest overall feature mix, but discontinued) and **CraftyAI** (the keyless relay model, without a body or builds).

## 7. Limits of this research
- CurseForge's search pages are poorly readable; CurseForge coverage is weaker than Modrinth coverage.
- Voxelwright's own site did not load; no download count for it.
- Modrinth search was about 45 queries across mods, plugins and datapacks; no AI datapack that acts on natural language was found (datapacks cannot call a model on their own).
- Reddit, Discord and YouTube were not searched directly.
