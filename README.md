# Tinkerwisp

A Fabric mod with Wisp, a small helper you talk to in chat. Say "wisp, build me a small house here" and it is built. Say "wisp, undo" and it is gone again. No key and no setup.

**NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**

Status: in development. Not released yet.

- [Design](docs/design.md): what it does, how, and the rules that shape it
- [Relay protocol](docs/protocol.md)
- [Research](docs/research): other mods, and the rules of Mojang, Modrinth and the model provider

## How it was made

Most of this code was written by AI coding agents, directed and checked by the author. The builders and the word-to-action library come from the author's game [Speech Craft](https://github.com/joeflack4/speech-craft).

## What is sent, and to whom

Nothing leaves your computer until you say yes in the game. After that, what you say to Wisp goes to our relay, which asks a language model to choose from a fixed list of actions. The text is not stored or logged. Other chat is never sent. Without a yes, Wisp still understands plain requests by itself.

## Parts

- `mod/`: the Fabric mod (Minecraft 1.21.1, Java 21)
- `relay/`: the service that holds the model key and the limits
- `shared/catalogue.json`: the actions and their choices

## Licence

GPL-3.0-or-later. Contact: open an issue in this repository.

## Issues

[Issues](https://github.com/joeflack4/tinkerwisp/issues). For Joe: the [board](https://jf4.dev/tinkerwisp-board), and the [private board](https://jf4.dev/tinkerwisp-private-board) with its [private repo](https://github.com/joeflack4/tinkerwisp-private) for security, accounts and hosting.
