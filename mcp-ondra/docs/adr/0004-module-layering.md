# ADR 0004: Eight modules with downward-only dependencies

- Status: accepted
- Date: 2026-12-30

## Context

The Python project is a library whose layers know about each other: the client holds the world, the bot holds the
client, the MCP server holds the bot. That works for one author and one front-end; it makes it impossible to test
the bytes without a bot, the bot without a socket, or to add a second front-end.

The new project has a protocol, a transport, a world model, a session, a control loop, skills and two kinds of
front-end. If their boundaries are only conventions, the first deadline erodes them.

## Decision

Eight Maven modules under the parent `mcp-ondra`, packages `ch.zizka.luanti.avatar.<layer>`:

```
ondra-protocol   pure bytes and data classes
ondra-transport  MTP reliability over a datagram abstraction
ondra-world      immutable world model, no I/O
ondra-session    handshake, reducers, one connection's lifecycle
ondra-control    tick loop, physics, control lease, reflexes
ondra-skills     behaviour in terms of goals; defines the AvatarApi port
ondra-mcp        MCP SDK glue (the only module that touches it)
ondra-app        wiring and main
```

Dependencies point **down only**; a module's `pom.xml` lists exactly the modules it may use, so a forbidden import
does not compile ([01](../01-architecture.md#layers)). `ondra-protocol` and `ondra-world` perform no I/O;
`ondra-transport` alone touches sockets. The `AvatarApi` interface lives in `ondra-skills` and is the single port
every front-end uses; a future `ondra-stream` ([06](../06-realtime-channel.md)) is a sibling of `ondra-mcp`.

## Consequences

- Each layer is testable in isolation, with fakes for the layer below (an in-memory `Transport`, a scripted server).
- Compile-time enforcement costs a pom per module and the occasional small type that must live one level lower than
  feels natural (`NodePos` is in `world`, not `protocol`).
- The build is slower than a single module (a few seconds), and the module list is a decision to revisit if two
  modules are never used apart. A reasonable merge candidate later: `ondra-transport` into `ondra-session`.
- IDE navigation crosses modules more often.

## Alternatives considered

- **One module with packages**: boundaries by convention; erodes.
- **One module plus ArchUnit tests**: enforceable, but the failure comes after the code is written, and the module
  graph does not document itself.
- **Java modules (JPMS)**: enforces at runtime and compile time but fights the Kotlin and test tooling; the Maven
  graph gives the same guarantee for a library of this size.
