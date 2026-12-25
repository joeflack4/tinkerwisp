# Releasing

Nothing has been published. This is what is ready and what a person has to do.

## Ready

- `git tag v0.1.0 && git push --tags` builds, tests and makes a **draft** GitHub release with the jar (`.github/workflows/mod.yml`).
- Licence GPL-3.0-or-later, in `LICENSE` and `fabric.mod.json`.
- The disclaimer is in the README and in the mod's description.

## For a Modrinth page (the owner's to do)

Modrinth's rules (see [design.md](design.md)) decide several things:

- **Listing:** a project that is mainly AI output may not be public. This one is. Unlisted is usually allowed. Decide in issue 1.
- **Disclosures to tick:** "Contains AI-generated content" (the code), and AI functionality (Wisp asks a language model).
- **Description:** must be written by a person. Facts to cover: what Wisp does; that it needs Fabric API; that what you say to Wisp goes to our relay and a language model only after you say yes, and is not stored; 20 free online actions per account, after which simple requests still work; singleplayer, or operators on a server that also has the mod; the disclaimer line.
- **Icon and screenshots:** made by a person, no generative AI.
- **Fields:** Fabric, 1.21.1, client and server, GPL-3.0-or-later, source and issues links.
- **Disclaimer on the page:** NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.

An upload step for Modrinth is not in the workflow yet. It needs a token only the owner can make.
