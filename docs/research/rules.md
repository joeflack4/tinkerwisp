# Rules research: Minecraft mod with a hosted AI helper

Checked 2026-12-24 from public pages. No logins, no terms accepted. **Not legal advice.** "DECIDE" marks a call a person has to make. Pages were mostly read through a fetch tool that summarises; re-read any clause you will rely on. Quotes are short; everything else is paraphrase.

## Bottom line
- **Paid subscription or paid "more actions": not allowed** on a plain reading of Mojang's terms. Do not build it without written permission from Mojang/Microsoft.
- **The free quota itself is a grey area** (see 1).
- **Modrinth will not publicly list a project that is primarily AI-written** (see 3). Check this against how the mod will be built.
- **Children plus free text** is the largest legal exposure (see 5).

## 1. Mojang: money and gating

Sources: [EULA](https://www.minecraft.net/en-us/eula), [Usage Guidelines](https://www.minecraft.net/en-us/usage-guidelines) (both read directly; the Guidelines page shows no revision date). I found no newer separate "commercial guidelines" page; the Guidelines' "Commercial use" section is the current one. The Microsoft Services Agreement, which also applies, was **not read**.

Key clauses
- EULA, "Using mods": you may do what you like with your mods "as long as you don't sell them for money / try to make money from them".
- Guidelines, "Extended functionality and modifications": a mod may not verify access to "out-of-game content, products, or services that affect in-game features and functions". The stated aim is to stop in-game scarcity based on out-of-game conditions.
- Guidelines, "In summary": if something isn't covered or otherwise permitted, "please don't do it without getting written permission".
- Guidelines, "Commercial use": it includes sharing that is free. So naming and disclaimer rules apply to a free mod too.
- Guidelines, "All uses": permissions are revocable at Mojang's discretion; they will not pre-clear a project.

| Item | Verdict | Why |
|---|---|---|
| Charge for the mod | Not allowed | EULA "Using mods" |
| Paid features inside the mod | Not allowed | Both clauses above |
| Subscription for the outside AI service the free mod calls | Not allowed (strong reading) | The mod would check a paid service that changes in-game features; also "try to make money from them" |
| Selling "more actions" | Not allowed | Same; creates exactly the scarcity described |
| Free 20-action quota, no payment | **Unclear. DECIDE** | The clause's wording covers access to any out-of-game "service", paid or not. A cost cap applied equally to all is defensible; no text says so |
| Donations | **Unclear. DECIDE** | Allowed expressly only for servers. For mods, a voluntary tip with no reward is the lowest-risk form, but the EULA's "try to make money" is broad |
| Ads | Unclear, assume no | Ad permission is in the server and video sections only |
| Player brings their own API key or own relay | **Unclear** | No money to you, but the mod still depends on an out-of-game service. Lower risk than your subscription |

**Do the server monetisation rules apply?** No, not to a mod or your relay. They define a server as "a single connecting address or IP number" for Minecraft play. They would bind a server owner who runs the mod: access may not be controlled by "out-of-game content, products, or services", entitlements must not give competitive advantage, and donors get nothing exclusive. So they do not open a route to the subscription.

## 2. Naming and branding (Usage Guidelines)
- "Essential guidelines": show prominently, on the product, listing, description, web pages and related material, a disclaimer "similar to": **NOT AN OFFICIAL MINECRAFT [PRODUCT/SERVICE]. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT**. Note the second sentence; the first alone is not the suggested text.
- Same section: say you are responsible, who the publisher is, and give a contact method that is not chat or a forum link.
- "Naming guidelines": your own distinctive name comes first. "Minecraft" may appear only in a secondary name or description, never as the dominant part. No Mojang logo, fonts, textures or other assets as branding.
- Nothing may suggest the mod is official or endorsed. Content must be fit for all ages for monetised servers, and nothing may harm the brand (an AI builder therefore needs output filtering).
- Code: a mod must contain no substantial Mojang code or assets and may not be shipped as a modded game.

## 3. Modrinth
Sources: [Content Rules](https://modrinth.com/legal/rules) and [Terms](https://modrinth.com/legal/terms) (both modified 2026-08-13), [AI article](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai), [Content Disclosures](https://support.modrinth.com/en/articles/16567675-content-disclosures), [Review times](https://support.modrinth.com/en/articles/8793355-project-review-times), [API](https://docs.modrinth.com/api/).

- **Paid features:** allowed with the "Contains Paid Features" disclosure; projects "locked entirely behind a paywall are not permitted". This does **not** override Mojang (Rules 1: content must obey law and others' rights). Terms also say the Service is for "personal, non-commercial use only"; how that fits monetised projects is ambiguous.
- **Outside servers (Rules 1.11):** no upload to a server the user doesn't choose in-game "without clear disclosure". The rule asks for disclosure, not opt-in. Put the data flow in the description and make the first use opt-in anyway.
- **Telemetry disclosure:** needed if usage data is collected or sent to third parties; state who sees it, anonymity, and Opt-in / Opt-out / Always. Transfers the function obviously needs don't need it. A player-ID quota log may count: disclose it.
- **Needing an outside service:** no ban found. Explain it in the description (Rules 2.1: critical information before download).
- **AI in the mod:** "AI functionality" disclosure applies to chatbots. No other rule specific to in-mod AI found.
- **AI-generated code (Rules 6; AI article):** disclose substantial use. Projects "entirely or primarily" AI output, with little human input beyond prompting and testing, can't be public (usually unlisted only). **DECIDE** whether an agent-written mod crosses this.
- **AI art and text:** no generative-AI icon, banner, gallery or page images; the Rules also bar AI-made or AI-derived descriptions as page material. Write the description by hand and use real screenshots.
- **Page:** honest description, plain-text readable, English, title is the name only, correct licence, environment, tags, dependencies, disclosures (Rules 2 and 5; section 5 is loosely enforced).
- **Licence:** you need rights to all you upload (Rules 4). The create-project API page lists `license_id` without marking it required. Pick an SPDX licence regardless; whether the web form forces one was not verified.
- **Review:** manual; aim is two days, but can take "upwards of four weeks, sometimes over two months".
- **Minimum age:** 13 (Terms, eligibility).
- **Environment:** v2 `client_side`/`server_side` are deprecated in favour of `environment`. Values in [source](https://github.com/modrinth/code/blob/main/apps/labrinth/src/models/exp/minecraft.rs) include client_and_server, client_only, client_only_server_optional, singleplayer_only, server_only, server_only_client_optional, dedicated_server_only, client_or_server, client_or_server_prefers_both. A mod adding an entity is probably client_and_server (my judgement).
- **Automated publishing:** personal access token in the `Authorization` header, scoped (PROJECT_CREATE to create; a version-create scope for releases, not confirmed on the page read). Send a unique User-Agent; 300 requests/min ([create project](https://docs.modrinth.com/api/operations/createproject/)).

### CurseForge, briefly
Sources: [Moderation policies](https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies), [Mod Author Terms](https://legal.overwolf.com/docs/curseforge/mod-authors-terms), [Upload API](https://support.curseforge.com/en/support/solutions/articles/9000197321-curseforge-upload-api).
- Authors must be the **age of majority** (Terms 4.1(i)), stricter than Modrinth.
- Paid "Premium Mods" exist for selected authors only (6.4). This does not change Mojang's rules.
- Donation and personal links go below the description. External file downloads are not allowed.
- AI: found only a disclaimer requirement for AI-altered showcase images that could mislead. No code rule found (absence not proof).
- No data-collection or telemetry rule found on those pages.
- Upload: token from the author settings, sent as `X-Api-Token`. Review is automated plus manual.

## 4. Hugging Face

### Terms and ages
- [HF Terms](https://huggingface.co/terms-of-service) "Your Account" (effective 2022-09-15): account holder must be "at least age 13" or a registered legal entity.
- I found **no clause** on end users, their ages, or serving an app's users through your token. "Supplemental Terms" for Inference Providers are referred to but I found none. Silence is not permission: **DECIDE / ask HF**. You are responsible for all use of your account and must obey all laws.
- [HF Privacy](https://huggingface.co/privacy): services are not directed to children under 13; US-based.

### Important: the route has three hops
[Routing docs](https://huggingface.co/docs/inference-providers/en/routing) and [Providers](https://huggingface.co/docs/inference-providers/en/providers): language-model requests go HF router -> **OpenRouter** -> provider.
- [OpenRouter Terms](https://openrouter.ai/terms) section 2 and [Privacy](https://openrouter.ai/privacy): 18+. Section 7 bars reselling API access to models. Whether these bind you as an HF customer is **unclear**.

### Retention and logging
- [HF Security](https://huggingface.co/docs/inference-providers/security): no request or response body stored when routing; debug logs up to 30 days without user data or tokens. This page does not mention OpenRouter.
- OpenRouter [ZDR](https://openrouter.ai/docs/guides/features/zdr): ZDR endpoints don't routinely store prompts; exception for content flagged as possible CSAM. HF's docs do not say a per-request `zdr` flag is passed through: **test or ask**. In HF provider settings you can turn providers off, including "Other OpenRouter providers".
- A pinned suffix such as `:deepinfra` is never replaced by failover. Without it, default routing may pick any enabled provider.

### Who serves DeepSeek today
From `router.huggingface.co/v1/models`, 2026-12-24 (changes often):
- `DeepSeek-V4-Flash`: Azure, Cohere, DeepInfra, Parasail.
- `DeepSeek-V4-Flash-0731`: includes Baseten, Cohere, CoreWeave, DeepInfra, Parasail, and others.
- `DeepSeek-V4.1-Flash`: includes DeepInfra, Together, Fireworks, Baseten, Cohere, Parasail, and others.
- DeepSeek's own API is not in these lists.

### Provider rules on children and data
| Provider | Retention (own direct service) | Minors |
|---|---|---|
| DeepInfra | Zero retention in contract, [Terms 7(b)](https://deepinfra.com/terms); memory only, no content logs, [docs](https://docs.deepinfra.com/account/data-privacy); no training | [Privacy](https://deepinfra.com/privacy): services not for under 18; US processing named. No end-user child clause found in Terms |
| Fireworks | ZDR default for open models ([docs](https://docs.fireworks.ai/guides/security_compliance/data_handling)) | [Terms](https://fireworks.ai/terms-of-service) 1.1: minors only with parent supervision; **Input may not include personal info of under-13s** |
| Parasail | Serverless input not stored per third-party search of its docs (not read directly) | [Terms](https://parasail.io/legal/terms) 2.4(f): **no personal info of children under 13** in input; 2.2(d) no third-party access to the platform |
| Together | ZDR "where enabled" ([Terms 3.2](https://www.together.ai/terms-of-service)) | 13+ and digital-consent age (2.1) |
| Cohere | 30 days; ZDR for enterprise only ([commitments](https://cohere.com/enterprise-data-commitments)) | [Usage policy](https://docs.cohere.com/docs/usage-policy): apps with minors need age checks and moderation; must disclose AI |
| Novita | Not readable | Terms page not readable. HQ listed as China by OpenRouter |

Which contract governs a request that arrives through HF and OpenRouter is **unclear**.

### Recommendation
Pin **DeepInfra** (`deepseek-ai/DeepSeek-V4-Flash:deepinfra` or the V4.1 equivalent): contractual zero retention, US company, no under-13 input ban found, and on OpenRouter's [ZDR list](https://openrouter.ai/api/v1/endpoints/zdr). Turn off all other providers. Caveats: no EU-only option confirmed; a direct DeepInfra account would remove two intermediaries and give you the DPA and ZDR contract yourself. Fireworks is the other strong ZDR choice but its under-13 input ban is a problem, and it does not serve V4-Flash.

### Billing
- [Pricing](https://huggingface.co/docs/inference-providers/pricing), [Hub billing](https://huggingface.co/docs/hub/billing): pay-as-you-go with bought credits (PRO includes $2/month). At $0, Inference Providers "stop until credits are added". Credits expire.
- Error code: HF docs don't state it. [OpenRouter](https://openrouter.ai/docs/api-reference/errors) and HF forum posts give **402**. Handle 402; verify by test.
- Setting is called **automatic recharge**, in the billing settings (https://huggingface.co/settings/billing). Exact screen not seen (login needed). Leave it off to cap loss at the balance.
- Spending limits: documented only for Team/Enterprise organisations. None found for personal accounts.

### Token and licence
- [Docs](https://huggingface.co/docs/inference-providers/index): fine-grained token with only "Make calls to Inference Providers". Keep it on the server; one token per app ([tokens](https://huggingface.co/docs/hub/security-tokens)).
- DeepSeek V4-Flash: [MIT](https://huggingface.co/deepseek-ai/DeepSeek-V4-Flash/raw/main/LICENSE) (commercial use fine; keep notice if you redistribute weights). V4.1-Flash is tagged MIT too.

## 5. COPPA / GDPR basics

Sources: [FTC COPPA FAQ](https://www.ftc.gov/business-guidance/resources/complying-coppa-frequently-asked-questions) (predates the 2025 amendments, says so), [2025 final rule](https://www.govinfo.gov/content/pkg/FR-2025-04-22/html/2025-05904.htm), [16 CFR 312.2](https://www.law.cornell.edu/cfr/text/16/312.2), [GDPR art. 8](https://gdpr-info.eu/art-8-gdpr/). eCFR itself was blocked.

- **Directed to children:** FAQ D.1 and H.5 weigh all factors, including child-oriented activities and animated characters. A Minecraft building companion will likely be seen as at least **mixed audience**. **DECIDE**, ideally with a lawyer.
- **General audience** (H.1, H.6): no duty to investigate ages, but duties start once you actually know a user is under 13. Chat text can give that knowledge.
- **Mixed audience** (D.4, D.6; rule 312.2): collect age neutrally before collecting personal info; no default age (D.7). Don't block children altogether; offer a different experience.
- **Persistent identifiers** are personal information (312.2). A Mojang UUID, even hashed, and an IP address count if they can recognise a user over time.
- **Internal operations** (312.5(c)(7), FAQ J.5): no parental consent needed where a persistent identifier **and no other personal information** is collected and used only for running the service (rate limiting fits). Notice duty under 312.4(d)(3). **Free text that carries personal info takes you outside this exception.**
- **Transient, unstored text:** I found nothing that exempts it. It is still collected and passed to third parties. The FAQ's short-retention leniency (F.6) is for voice recordings only.
- **2025 amendments:** effective 2025-06-23, compliance date 2026-04-22 (now passed). Includes separate parental consent for non-integral third-party disclosure (312.5(a)(2)), a written security program (312.8), a written retention policy and no indefinite retention (312.10), and a defined "mixed audience".
- **Commercial scope:** COPPA's "operator" is tied to commercial purposes. A wholly free hobby service may fall outside. **Do not rely on this without advice.**
- **GDPR art. 8:** where consent is the basis, under-16s need parental consent (states may lower to 13). A hashed UUID is pseudonymous, still personal data. Other bases, transfers to the US, and the UK Children's Code need their own check (not researched).
- **EU AI Act [art. 50(1)](https://artificialintelligenceact.eu/article/50/):** tell people they are talking to an AI, from 2026-08-02. Secondary sources say the digital omnibus did not delay 50(1).

Design choices that lower risk (my suggestions)
1. Under-13 or unknown age: preset build menu, no free text sent anywhere. This removes most of the problem.
2. Neutral age question (birth month and year) before any network call; remember the answer; no "I am over 13" box.
3. Off until the player opts in, with a short plain notice: what is sent, to whom (relay, HF, OpenRouter, provider), and that it is AI.
4. Store only HMAC(server secret, UUID), a count and a reset date; delete on a schedule. No prompt or reply logs, including in the web server, error tracker and host logs. Don't keep IPs.
5. Never send username or UUID to HF. Filter obvious personal info before sending (helps, does not cure).
6. Moderate input and output; publish a privacy policy, retention policy and contact.
7. A server-owner switch to disable AI chat.
8. If you want under-13 free text, you need verifiable parental consent. **DECIDE** whether that is worth it.

## 6. Mojang session check

Sources: [Protocol encryption](https://minecraft.wiki/w/Java_Edition_protocol/Encryption), [Mojang API](https://minecraft.wiki/w/Mojang_API) (community wiki, not official).

- **Practice:** used by mods for their own backends, e.g. [Coral PR 25](https://github.com/UrchinGG/coral/pull/25), [Better Together issue 18](https://github.com/TeunSchuurmans/better-together/issues/18), [SkyCapital PR 3](https://github.com/sceviourc/skycapital.app-mod/pull/3). These are small projects, seen through search summaries. I did not verify large mods' code.
- **Official rules:** none found either way for third-party use of join/hasJoined. The Usage Guidelines are silent, and they say silence probably means no. **DECIDE**.
- **Limits:** join about 6 per 30 s per account; many API endpoints about 200 per 2 minutes per IP. No specific hasJoined figure. All your users' checks come from the relay's one IP.

Gotchas (design advice, my analysis unless cited)
- The access token goes only to Mojang. Never send it to the relay (some "session" mods do; don't copy them).
- The relay issues a random, single-use, short-lived nonce. The **client** computes serverId itself, e.g. SHA-1("your-mod-auth-v1" + server nonce + client nonce), then sends its client nonce to the relay, which recomputes the same value for hasJoined. Never join a serverId string handed over ready-made: a hostile or hacked relay could pass a real game server's hash and log in as the player.
- Bind the nonce to the connection that asked for it, so someone else cannot redeem it. Take UUID and name from the hasJoined reply, never from the client.
- Only the last join counts (wiki): don't run it while the game is connecting to a server, and serialise attempts.
- Don't rely on the `ip` parameter.
- After success issue your own short-lived session token; don't repeat the check per action.
- join returns 403 for accounts with multiplayer disabled (common for child accounts) or banned; offline accounts fail. Give a clear message.

## Not read or unresolved
- Microsoft Services Agreement; any Mojang permission for this use.
- HF supplemental terms (none found); Novita terms; Parasail retention page.
- Whether OpenRouter's terms and ZDR settings reach HF customers.
- HF 402 wording and the billing screen (login).
- CurseForge AI and data rules beyond the pages above.
