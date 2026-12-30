# 01 Architecture

## Layers

```
                    ┌──────────────────────────────────────────────┐
  front-ends        │ ondra-mcp (stdio, HTTP)   fast stream (WS)   │   LLM / external programs
                    └───────────────┬──────────────────────────────┘
                                    │  AvatarApi (commands)  +  Flow<AvatarEvent> + AvatarState snapshot
                    ┌───────────────▼──────────────────────────────┐
  ondra-skills      │ pathfinding, goto, mine, craft, fight, give  │   long-running, cancellable
                    └───────────────┬──────────────────────────────┘
                    ┌───────────────▼──────────────────────────────┐
  ondra-control     │ tick loop · kinematic physics · input stream │   owns keys, yaw, pitch, PLAYERPOS
                    │ reflex rules · control lease                 │
                    └───────────────┬──────────────────────────────┘
                    ┌───────────────▼──────────────────────────────┐
  ondra-session     │ handshake · SRP · defs · packet reducers     │   the only writer of the world
                    └───┬───────────────────────────────┬──────────┘
        ┌───────────────▼─────────────┐   ┌─────────────▼──────────┐
        │ ondra-transport (MTP/UDP)   │   │ ondra-world (state)    │
        └───────────────┬─────────────┘   └─────────────┬──────────┘
                    ┌───▼───────────────────────────────▼──────────┐
  ondra-protocol    │ wire primitives · MTP frames · commands · zlib/zstd │   pure functions
                    └──────────────────────────────────────────────┘
```

**Dependency rule:** a module may use only modules below it. `ondra-protocol` and `ondra-world` perform no I/O;
`ondra-transport` is the only code that touches a socket; `ondra-mcp` is the only code that touches the MCP SDK.
Maven enforces the rule because a forbidden import does not compile.

| Module | Holds | Key types (today / planned) |
|--------|-------|-----------------------------|
| `ondra-protocol` | Bytes in, data classes out, and back | `WireReader`, `WireWriter`, `MtpCodec`, `ToServer`, `ToClient`, `ClientInit`, `KeyBits`, `Zstd`; planned `NodeDefinitions`, `ItemDefinitions`, `BlockData`, `ObjectInitData`, `InventoryText`, `PlayerPos`, `Interact`, `InventoryAction` |
| `ondra-transport` | Reliability and ordering | `Transport`, `Inbound`, `SeqNum`, `SplitReassembler`; planned `UdpTransport` |
| `ondra-world` | The avatar's knowledge, as immutable snapshots plus one event feed | `NodePos`, `BlockPos`, `Vec3d`, `MapBlock`, `MapStore`, `AvatarState`, `AvatarEvent`; planned `Definitions`, `EntityTable`, `InventoryModel`, `WorldReducer` |
| `ondra-session` | One connection's lifecycle | `ConnectionConfig`; planned `AvatarSession`, `Srp`, `Handshake`, `PacketDispatcher` |
| `ondra-control` | Everything that must happen at a steady rate | `InputState`; planned `TickLoop`, `Physics`, `ControlLease`, `ReflexEngine` |
| `ondra-skills` | Behaviour in terms of goals | `AvatarApi`, `ActionResult`, `OfflineAvatar`; planned `Pathfinder`, `Digger`, `Crafter`, `Fighter`, `Archer`, `Giver` |
| `ondra-mcp` | Tool schema and SDK glue | `AvatarMcpServer`, `serveStdio` |
| `ondra-app` | Wiring | `main`, `connectionFromEnvironment` |

The `AvatarApi` interface in `ondra-skills` is the single port every front-end uses. A second front-end (the fast
stream, [06](06-realtime-channel.md)) is a sibling of `ondra-mcp`, not a layer above or below it.

## Data flow

Inbound (server to model):

```
UDP datagram
  → MtpCodec.decode            (transport: ACK, reorder, reassemble splits)
  → Inbound(channel, payload)  (u16 command id + body)
  → ToClientDecoder.decode     (protocol: zstd/zlib, field parsing; throws WireException on bad data)
  → reducer                    (session: mutates world, derives events)
  → MapStore / snapshots / Flow<AvatarEvent>
```

Outbound (intent to server):

```
skill or reflex → InputState / one-shot command
  → control tick: physics step, key bits, PLAYERPOS (unreliable, ch 0)
  → one-shot commands: INTERACT, INVENTORY_ACTION, ... (reliable, ch 0)
  → Transport.send(channel, reliable, bytes) → MtpCodec.encode → UDP
```

Channel and reliability per command are fixed by the engine; the table is in [02](02-protocol.md#channels-and-reliability-per-command).
The session picks them from one table so skills never mention channels.

## Concurrency model

One avatar = one `AvatarRuntime` owning a `CoroutineScope(SupervisorJob())`. Three execution contexts:

1. **I/O** (`Dispatchers.IO`): the UDP receive loop and the send pump. Receive does no parsing beyond the 7-byte MTP
   header, ACKs and split reassembly, then pushes `Inbound` into a bounded `Channel` (suspend on overflow; UDP loss
   plus retransmit absorbs a stalled consumer, a dropped decoded packet would not).
2. **Decode** (`Dispatchers.Default`): zstd and zlib decompression and block parsing, which can take milliseconds
   for `BLOCKDATA` and tens of milliseconds for `NODEDEF`. Output is *immutable decoded values* (`MapBlock`,
   `Definitions`), so the session thread only swaps references.
3. **Session thread** (a single-threaded dispatcher, `limitedParallelism(1)`): **the only context that mutates the
   avatar's state.** Reducers, the tick loop, skill state machines and reflex evaluation all run here, so no state
   needs a lock and ordering is the order of arrival.

Reads from any other thread (MCP handlers, the stream) never take a lock either:

- `AvatarApi.state()` returns the latest `AvatarState`, an immutable value published through an `AtomicReference`.
- `MapStore` is a `ConcurrentHashMap` of immutable `MapBlock`s; a change replaces the block. A reader sees a
  consistent block, possibly one tick stale.
- Entities, inventories and chat are published as immutable snapshots the same way. At tens of entities,
  copy-on-write per packet is cheaper than any locking scheme and simpler to reason about.
- Events leave through a `SharedFlow(replay = 0, extraBufferCapacity = 256, onBufferOverflow = DROP_OLDEST)`; a slow
  collector loses the oldest events and is told so with a synthetic `EventsDropped(count)`.

**Actions are coroutines on the session scope.** An `AvatarApi.suspend fun` launches nothing hidden: it runs in the
caller's coroutine but hops to the session dispatcher for each state-touching step. Cancelling the caller cancels
the action, and every action releases the keys it holds in a `finally` block (`NonCancellable`), so a cancelled bow
draw cannot leave the `place` bit pressed.

**Control lease.** Input state (movement, look, held keys) has one owner at a time. A skill acquires the lease for
its duration; a new movement action cancels the previous owner (default) or fails with `BUSY` when the caller asks
for `exclusive`. Reflexes carry a priority and may preempt a skill; when the reflex ends the lease returns to the
skill if it is still alive. Actions that touch no input (chat, inventory moves, dropping) do not need the lease.

**Time** comes from an injected `TimeSource`, and waits use `delay`, so tests run under `runTest` virtual time with
no sleeping. Nothing calls `System.currentTimeMillis()` or `Thread.sleep`.

## Tick loop

A fixed 20 Hz loop (`TICK = 50 ms`, compensated against a monotonic clock, with `dt` clamped to 100 ms after a
stall). Per tick, in order:

1. Apply anything that arrived (the reducers already ran on this thread between ticks).
2. If the server relocated us (`MOVE_PLAYER`), drop the active path and let the skill replan.
3. Active skill's `step(dt)` decides the desired `InputState`, yaw and pitch (or the reflex that holds the lease).
4. Physics: integrate velocity, gravity and collisions with the server-provided constants ([03](03-world-model.md#physics)).
5. Send `PLAYERPOS` if at least `send_interval` (from `AUTH_ACCEPT`, normally 0.09 s) has passed since the last
   one, or the key bits or look direction changed and at least 20 ms have passed. When nothing has changed for five
   consecutive sends, pause until something does, like the real client.
6. Housekeeping: flush batched `GOTBLOCKS`, evict far blocks and tell the server with `DELETEDBLOCKS`, MTP keep-alive.

The loop runs at 20 Hz while the server steps at about 11 Hz: physics wants smaller steps than the network, and
reflex predicates should see every packet's effect within 50 ms.

## Session state machine

```
OFFLINE ─connect→ CONNECTING ─HELLO→ AUTHENTICATING ─AUTH_ACCEPT→ LOADING ─defs+CLIENT_READY→ IN_GAME
   ▲                                                                                        │   ▲
   │                                                      HP==0 / death formspec            ▼   │ respawn
   └──────────── backoff 1,2,4,…,30 s ◄──── transport lost / ACCESS_DENIED(reconnect) ──── DEAD ┘
```

- `LinkState` (`OFFLINE, CONNECTING, LOADING, IN_GAME, DEAD`) is what front-ends see; the handshake sub-states
  stay private to the session.
- A reconnect creates a fresh transport and a fresh world; **definitions are cached by hash** so a reconnect does
  not re-decode 2,600 node definitions when the server is unchanged.
- `ACCESS_DENIED` with `ALREADY_CONNECTED` after a crash means the server has not timed our ghost out yet; retry with
  backoff for up to about 30 s instead of failing. `WRONG_PASSWORD`, `WRONG_NAME`, `WRONG_CHARS_IN_NAME` and
  `EMPTY_PASSWORD` are permanent: surface them and stop.
- Actions issued while not `IN_GAME` fail immediately with `NOT_CONNECTED` (or `DEAD`), never hang.

## Error handling

| Failure | Response |
|---------|----------|
| Malformed command (`WireException`) | Log at WARN with command name and a hex prefix, drop that command, keep the session. Count per command; a burst of failures for one command raises a single ERROR. |
| Unknown command id | `ToClientCommand.Unhandled`, counted, debug-logged once per id. |
| Handshake violation (unexpected command, bad SRP proof) | Fail the connect attempt with a precise reason. |
| Server silent for 30 s (MTP timeout) | Treat as lost; reconnect with backoff. |
| Action precondition missing (no tool, out of reach, unknown target) | `ActionResult.Failed(reason, detail)`; the detail is written for an LLM to act on. |
| Server rejects silently (reach, dig timing, privilege) | Detected by *not observing* the expected effect within the action's timeout; reported as `SERVER_REJECTED` with what was expected. |
| Anti-cheat reset (`MOVE_PLAYER` right after our `PLAYERPOS`) | Event `Teleported`, back off speed by 20 % for 10 s, log a WARN with the offending speed. |

## Configuration and logging

- Environment variables (same names as the Python server): `LUANTI_HOST`, `LUANTI_PORT`, `LUANTI_USER`,
  `LUANTI_PASSWORD`. Further settings (`ONDRA_HTTP_PORT`, `ONDRA_STREAM_PORT`, `ONDRA_KNOWLEDGE_DIR`,
  `ONDRA_RECORD`) arrive with the features that use them and are documented where they are introduced.
- Logging is SLF4J with logback, to **stderr only**. `ONDRA_RECORD=<file>` records raw datagrams (see
  [07](07-testing.md)).
- Passwords are never logged, and packet dumps redact the SRP and chat-password fields.

## Extension points (by design, not yet built)

| Need | Where it plugs in |
|------|-------------------|
| Streamable HTTP MCP | `ondra-mcp` next to `serveStdio`, same `AvatarMcpServer` |
| Fast stream | New module `ondra-stream`, depends on `ondra-skills`, consumes `AvatarApi` |
| Several avatars | `AvatarRuntime` is already per-avatar; MCP tools gain an optional `avatar` argument |
| A different game | Swap the knowledge pack; engine mechanics are game-independent |
| Companion server mod (live recipes, mob data) | Mod-channel messages decoded in the session, merged into the knowledge store |
