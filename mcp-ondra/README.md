# mcp-ondra

A headless **Luanti client in Kotlin** that logs in as one player (the *avatar*), keeps a model of what that
player can see, and lets an LLM or any program drive it: walk, dig, press buttons, open doors, craft, equip armor,
fight, shoot, hand items to other players. It speaks the Luanti UDP protocol directly, like Mineflayer does for
Minecraft, because a client-side mod can read the world but can never act in it.

It is the successor to the Python `luantibot` in `../luanti-autoplayer/mcp-server/`, designed from the
Luanti 5.18.1 source rather than from observed traffic.

**Status: design plus a compiling skeleton (milestone M0).** The protocol primitives, MTP framing, handshake
commands, compression, key bits, map indexing and an MCP stdio server with two tools exist and are tested. There is
no network session yet; the server answers every action with `NOT_CONNECTED`. Next step: [M1 in the roadmap](docs/08-roadmap.md).

## Read in this order

| Doc | What it settles |
|-----|-----------------|
| [00 Overview](docs/00-overview.md) | Why, goals and non-goals, the constraints that shape everything, acceptance scenarios |
| [01 Architecture](docs/01-architecture.md) | Layers and modules, concurrency model, tick loop, failure handling |
| [02 Protocol](docs/02-protocol.md) | The wire cheat sheet for Luanti 5.18.1 (protocol 54), with source references and corrections to the Python client |
| [03 World model](docs/03-world-model.md) | What the avatar knows and how: map blocks, entities, inventories, definitions |
| [04 Actions](docs/04-actions.md) | Packet choreography and verification for every capability |
| [05 MCP surface](docs/05-mcp-surface.md) | Tool catalogue, long-running jobs, migration from the Python tool names |
| [06 Real-time channel](docs/06-realtime-channel.md) | Reflexes and the fast stream for fights |
| [07 Testing](docs/07-testing.md) | Golden captures, fake server, integration against the docker server |
| [08 Roadmap](docs/08-roadmap.md) | Milestones with exit criteria, risks and the backlog |
| [09 Game knowledge](docs/09-game-knowledge.md) | Recipes and mob data the protocol never sends, and how packs are generated |
| [adr/](docs/adr/) | One short record per architectural decision: [0001 native client](docs/adr/0001-native-protocol-client.md), [0002 clean-room](docs/adr/0002-clean-room-protocol-implementation.md), [0003 pin Luanti 5.18.1](docs/adr/0003-pin-luanti-5-18-1.md), [0004 modules](docs/adr/0004-module-layering.md), [0005 concurrency](docs/adr/0005-concurrency-model.md), [0006 MCP SDK](docs/adr/0006-mcp-sdk-behind-a-port.md), [0007 real-time channel](docs/adr/0007-realtime-channel.md), [0008 zstd-jni](docs/adr/0008-zstd-jni.md), [0009 knowledge packs](docs/adr/0009-game-knowledge-packs.md) |

## Build and run

```bash
mvn -B -ntp verify                                  # all modules, 40+ unit tests, no server needed
mvn -q -pl ondra-app -am package -DskipTests        # also copies runtime jars to ondra-app/target/lib
bin/ondra-mcp                                       # MCP over stdio
```

Configuration is read from the same variables as the Python server, so `luanti-autoplayer/opencode.json` can
point at `bin/ondra-mcp` without other changes:

| Variable | Default |
|----------|---------|
| `LUANTI_HOST` | `localhost` |
| `LUANTI_PORT` | `30000` |
| `LUANTI_USER` | `OndraBot` (1-20 characters of `A-Za-z0-9_-`) |
| `LUANTI_PASSWORD` | empty |

stdout carries only JSON-RPC; all logging goes to stderr (`ondra-app/src/main/resources/logback.xml`).

## Modules

Dependencies point downwards only; see [01 Architecture](docs/01-architecture.md).

| Module | Responsibility | Depends on |
|--------|----------------|------------|
| `ondra-protocol` | Wire primitives, MTP framing, command layouts, zlib and zstd. Pure, no I/O. | zstd-jni |
| `ondra-transport` | MTP over UDP: reliability, ACKs, split reassembly, keep-alive. Behind the `Transport` interface. | protocol |
| `ondra-world` | What the avatar knows: positions, map blocks, state snapshot, event feed. Pure state. | protocol |
| `ondra-session` | Connection lifecycle: handshake, SRP, definition loading, packet dispatch into the world. | protocol, transport, world |
| `ondra-control` | Fixed-rate tick loop, kinematic physics, key-press stream, reflexes. | world, session |
| `ondra-skills` | Pathfinding and task-level behaviours behind the `AvatarApi` port. | control, world |
| `ondra-mcp` | MCP front-end (stdio now, Streamable HTTP later) over `AvatarApi`. | skills, MCP Kotlin SDK |
| `ondra-app` | Entry point, configuration, wiring. | mcp, session |

Packages are `ch.zizka.luanti.avatar.<layer>`. Kotlin 2.4, JVM target 21, JUnit 6 with `kotlin-test`.

## Conventions

- Protocol facts live in [02 Protocol](docs/02-protocol.md) with the Luanti source file they came from, and in code
  they are named after the engine (`KeyBits`, `ToServer.PLAYERPOS`) so a grep in `reference-codebases/luanti/` finds
  the other side.
- Unknown or ignored server commands are `ToClientCommand.Unhandled`, never an error. Malformed ones raise
  `WireException`, which the session logs and survives.
- No code is taken from the Python client or any unlicensed source ([ADR 0002](docs/adr/0002-clean-room-protocol-implementation.md)).
- The repository rules in `../AGENTS.md` apply: shorter `if` branch first, early returns, and absolute literal
  paths for any deletion.

Reference sources (Luanti 5.18.1, luanti-rs) are fetched into `../reference-codebases/` by `fetch.sh`; they are
gitignored and read-only.
