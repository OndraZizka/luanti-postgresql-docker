# ADR 0001: Build a native protocol client

- Status: accepted
- Date: 2026-12-30

## Context

The goal is an avatar that behaves like a player: it walks, digs, places, crafts, fights and talks, and answers to an
LLM through MCP. There are five ways to get there, and the Python `luantibot` already took one of them.

Facts that decide it (from the Luanti 5.18.1 source and the Python project's own investigation):

- A **client-side mod** cannot act. `LocalPlayer` exposes only getters; `dig_node`, `place_node` and `punch_node` exist
  only in the server environment; the CSM API is perception plus chat.
- A **server-side mod** can act, but it must be installed on every server, runs with the server's authority rather
  than a player's limits, and an entity it controls is not a connected player (no privileges, no chat identity, no
  reach checks, no anti-cheat). It would test nothing about how a player experiences the game.
- The wire protocol is documented by its implementation, and *movement is client-authoritative*: the server only
  checks the distance between reported positions. A program that speaks the protocol and streams `PLAYERPOS` is a
  real player in every sense the server can observe.

## Decision

Implement a **native protocol client in Kotlin** (MTP transport, handshake and SRP, definitions, map, entities,
inventory, interaction), driven by the avatar logic of the other modules and exposed through MCP and a stream.

## Consequences

- Nothing is installed on the server, any server of the pinned version works, and the server's own rules (reach,
  dig timing, privileges, anti-cheat) stay in force. Behaviour is realistic by construction.
- We own a protocol implementation, which is real work and a source of bugs the Python errata list shows
  ([02 §10](../02-protocol.md#10-corrections-to-the-python-client)). The mitigation is the testing strategy of
  [07](../07-testing.md): bytes pinned to the engine's source and to real captures.
- The avatar must simulate its own physics ([03](../03-world-model.md#physics)), which a mod-based design would
  not need.
- Version coupling: a new Luanti protocol means work ([ADR 0003](0003-pin-luanti-5-18-1.md)).

## Alternatives considered

| Option | Why not |
|--------|---------|
| Client-side mod | Cannot act (verified above) |
| Server-side mod controlling a fake player | Not a player; needs installation; does not exercise the real rules |
| Wrap `dragonfireclient` or another Go or C++ client as a subprocess | Heavy, GPL, a second runtime and an RPC layer on top, still needs the control logic written |
| Use `luanti-rs` | MIT and well structured, but it targets protocol 47 only and is pre-1.0; used as a *cross-check* reference ([ADR 0002](0002-clean-room-protocol-implementation.md)) |
| Embed a modified Luanti client with scripting (as `fm_client_mcp.cpp` does in Freeminer) | C++ build and fork maintenance; rendering stack in the way; JVM integration awkward |
| Keep the Python client | Single-threaded and blocking, no reconnect, no held keys, several protocol errors, no way to react quickly; its good ideas (A*, timed digging, recipe book) are kept as *behavioural* reference |
