# ADR 0007: Reactions run in-process; the fast channel is a local WebSocket stream

- Status: accepted
- Date: 2026-12-30

## Context

The brief: keep room for "a fast non-REST channel for reactions such as fights". The question is what "fast" has to
mean. The numbers ([06](../06-realtime-channel.md#where-the-time-goes)):

- The game steps at 0.09 s, so the world changes about 11 times a second and a reaction cannot be much faster than
  100 to 200 ms end to end, in-process.
- A local REST, WebSocket or gRPC hop costs about 1 ms of that; an LLM round trip costs 2 to 30 s.

The transport is therefore not the bottleneck; **who decides, and whether the decision waits for a model, is**.

## Decision

Three tiers, built in this order:

1. **Tier 0, reflexes** in `ondra-control`: declarative rules (a small, validated, bounded DSL) evaluated on the
   session thread when an event arrives, with priorities on the control lease. Armed through MCP or by preset.
   Built in M7 (a hard-coded safety behaviour exists from M6).
2. **Tier 1, a stream**: `ondra-stream`, a sibling of `ondra-mcp`, offering **WebSocket + JSON on loopback** with
   subscriptions (conflated state, lossless events), commands that mirror the MCP tools, and raw input under the
   lease. Built in M7.
3. **Tier 2, MCP** for deliberate use (goals and policies), plus resources with subscriptions for MCP clients that
   support them.

REST is not the fast channel because it is request/response; MCP over streamable HTTP (M8) is a different thing,
for remote MCP clients.

## Consequences

- A fight no longer depends on model latency: the LLM arms `defend` and `flee`, and the avatar does the rest.
- External programs in any language can run their own 10 to 20 Hz tactics with push events and no polling.
- JSON costs nothing measurable at these rates (about 150 bytes of state at 20 Hz), is debuggable with `websocat`,
  and needs no code generation.
- Two more things to secure and rate-limit: loopback by default, a token otherwise, and the same permission model as
  MCP (no slash commands, no raw packets).
- The `AvatarApi` port and the frame vocabulary are transport-neutral, so gRPC, SSE or a Unix-domain socket can
  be added later as another sibling module without touching the core.

## Alternatives considered

| Option | Why not (now) |
|--------|---------------|
| gRPC streaming | Strong typing and codegen, but a heavy dependency and toolchain for a gain of well under a millisecond |
| Raw UDP or shared memory between processes | Fast, but the bottleneck is not there, and both are hard to debug and to secure |
| Server-sent events plus HTTP POST | Firewall-friendly; one-way push is enough for state but not for raw input; can mirror the WebSocket vocabulary later |
| Only MCP with polling resources | Too slow and wasteful for fights |
| Only reflexes | Cannot express tactics that need real code (kiting, positioning); the stream covers those |
