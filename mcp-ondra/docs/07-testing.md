# 07 Testing

The Python client was verified by running it against a server and watching what happened; every protocol mistake in
its errata list ([02 §10](02-protocol.md#10-corrections-to-the-python-client)) survived because nothing checked
bytes against the engine. This project's rule: **no protocol code without a test that pins its bytes to the engine's
source or to a real capture**, and no behaviour code that needs a live server to be tested.

## The pyramid

| Layer | Proves | Speed | Runs in |
|-------|--------|-------|---------|
| 1. Unit and property tests (`protocol`, `transport`, `world`) | primitives, codecs, reliability, map math | milliseconds | `mvn verify` |
| 2. Golden bytes (`protocol`) | our decoder reads what the real server writes | milliseconds | `mvn verify` |
| 3. Simulation (`session`, `control`, `skills`) | behaviour against a scripted server and mob simulator, under virtual time | seconds | `mvn verify` |
| 4. Fuzz and robustness | no crash, no unbounded allocation on hostile input | seconds | `mvn verify` (fixed seeds) |
| 5. Integration (`@Tag("integration")`) | the whole stack against a real server | minutes | `mvn verify -Pintegration` |
| 6. Record and replay | any live problem becomes a deterministic test | seconds | on demand |

Layers 1 to 4 need no network, no Docker and no clock: the default build stays hermetic and fast. The skeleton
already runs about 200 tests in layers 1 to 3 (wire primitives and round trips, MTP encode/decode, handshake bytes,
zstd and zlib including unknown-size frames, split reassembly and sequence numbers, `MapStore` indexing, input
key bits, decompression-bomb ceilings, config, the offline avatar, the MCP result mapping, and the stdio server's
end-of-input handling, which is a real-time test on purpose because the bug it guards against is a hang).

## 1. Unit and property tests

- **Wire primitives**: every reader and writer pair is round-tripped over boundary values (0, max, negative,
  `NaN` for floats, empty and 65,535-byte strings) and over seeded random data; truncated input must throw
  `WireException`, never `IndexOutOfBounds`.
- **MTP**: encode then decode every packet type; sequence numbers wrap at 65,535; reliable windows, in-order
  delivery, duplicate ACK handling, resend timeouts and split reassembly are tested against an in-memory link
  that can drop, duplicate, reorder and delay datagrams with a seeded random generator.
- **World**: block indexing (negative coordinates, boundaries), `setNode` copy semantics, view-cone and eviction
  rules, A* on hand-drawn grids written as ASCII art in the test.
- **Physics**: constants from a `MOVEMENT` packet; a table of scenarios (walk 10 nodes, jump a step, fall 5 nodes,
  swim, climb a ladder) with expected positions and a tolerance, calibrated once against a recording of the real
  client ([03 Physics](03-world-model.md#physics)).

## 2. Golden bytes

Each decoder is tested against bytes **produced by something other than our encoder**:

1. **From the engine source.** Where the layout is small, a test builds the bytes by hand following the cited C++
   (`serialize` functions in `nodedef.cpp`, `itemdef.cpp`, `object_properties.cpp`), with the source file and line in
   a comment. A change in a later Luanti version then fails a named test.
2. **From a real capture.** `scripts/capture-golden.sh` (planned, M1) runs a stock Luanti client against the pinned
   docker server through the `luanti-shark` proxy of `reference-codebases/luanti-rs/` (or our own
   `ONDRA_RECORD`), then extracts one instance of each interesting packet: `HELLO`, `AUTH_ACCEPT`, a small
   `NODEDEF`, an `ITEMDEF`, `BLOCKDATA` of air and of a mixed block, `ACTIVE_OBJECT_REMOVE_ADD` with a mob, an
   `INVENTORY`, a `CHAT_MESSAGE`. The decoder must consume **exactly all bytes** (a trailing-bytes assertion is the
   cheapest way to find a field that was skipped wrongly).
3. **Roundtrip audit.** For every `ToClient` decoder, a test-only encoder (in `src/test`) mirrors the C++
   `serialize`, and a property test asserts `decode(encode(x)) == x`. These encoders double as the *scripted server*
   of layer 3. The audit table (command, decoder, encoder, golden source) lives in
   `ondra-protocol/src/test/resources/AUDIT.md` and a test fails when a new command id has no row.

**What is not committed.** Captures contain Mineclonia's node and item definitions (GPL data) and chat, so large
captures stay out of git ([ADR 0009](adr/0009-game-knowledge-packs.md)). Committed fixtures are small hand-built
bytes and a synthetic mini-game definition set; the capture script writes into an ignored directory
(`mcp-ondra/golden/`), and the tests that need those files skip with a clear message when they are absent.

## 3. Simulation

`FakeServer` is a scripted counterpart built from the test encoders: it performs the SRP server side (its own
implementation of `v`, `b`, `B`, `S`), answers `INIT`, sends definitions, blocks of a synthetic world (flat, caves,
a house with a door), entities that move, and applies the **server's own rules** where behaviour depends on them:

| Rule modelled | From |
|---------------|------|
| reach (`range + 2.6`), dead-player and hotbar checks | `checkInteractDistance`, `handleCommand_Interact` |
| dig timing and the lag pool, same-node check | `getDigParams`, `LagPool`, `noCheatDigStart` |
| placement prediction and block resend | `fixupNodePrediction` |
| inventory moves and `craftpreview` rules | `IMoveAction`, `ICraftAction` |
| punch damage scaling | `getHitParams` |
| bow charge, arrow flight | `mcl_bows` constants |
| mob behaviour | a small state machine: approach, attack every 1 s, knockback, die and drop |

A transport adapter connects `FakeServer` to the session in memory, so a test can run "log in, walk to the tree, dig
five logs, craft a pickaxe" in a few hundred milliseconds of real time and minutes of virtual time. Everything that
waits uses the injected `TimeSource` and `delay`, so `runTest` skips the waiting; there is **no `Thread.sleep` and no
wall-clock read** in production code to patch.

Because the fake server implements the same rules the real one enforces, a skill that sends `DIGGING_COMPLETED` too
early fails in simulation the same way it would live, which is what makes layer 3 worth having. It is *not* a
substitute for layer 5: when the real server disagrees with `FakeServer`, `FakeServer` is wrong and gets fixed.

## 4. Fuzz and robustness

- Every decoder is fed seeded random bytes, truncated valid packets, valid packets with a flipped bit, and packets
  with oversized length fields. Allowed outcomes: a decoded value or `WireException`. Forbidden: any other exception,
  an allocation larger than the declared bound, or an unbounded loop.
- `Zstd.decompressFrame` has an output ceiling (32 MiB); a test feeds a bomb (a tiny frame that expands hugely)
  and expects the limit to trigger.
- The session is fed a recorded stream with random datagrams dropped and duplicated, and must finish the handshake
  and keep a consistent world.
- The inbound channel is stalled for a while: the receive loop must back off and the reliable window must hold.

## 5. Integration

Tagged `@Tag("integration")`, excluded from the default build, run with `mvn verify -Pintegration` (failsafe).

- **Server**: the image from `luanti-postgresql-docker/step30-luanti-mineclonia-DemoWorld` (Luanti 5.18.1 with
  Mineclonia 0.125.0 and a demo world), started by `scripts/it-server.sh` (planned, M1) on a throwaway container
  and port. Tests read `ONDRA_IT_HOST` and `ONDRA_IT_PORT` and skip when no server answers.
- **Scenario setup** needs privileges. The repository will carry a tiny server mod, `server-mods/ondra_test`
  (our code, MIT): chat commands such as `/ot_tp`, `/ot_give`, `/ot_spawn`, `/ot_time`, `/ot_clear`, usable only by
  a configured admin name, mounted into the container. A second avatar (the "admin") runs them; the avatar under test
  never has extra privileges.
- **Scenarios**: A1 to A11 of [00](00-overview.md#acceptance-scenarios), each one test: connect and survive a night
  in a shelter, collect wood and craft a pickaxe, mine to a depth, open a door and a chest, equip armor, kill a
  zombie in melee, kill a mob with a bow, give an item to another player, respawn and recover items, reconnect after
  a server restart. Each asserts on the avatar's *observed* state and on server facts the admin reads back.
- **Calibration** tests record numbers instead of asserting them first (walk speed, dig times, bow flight), write
  them to `target/it-report.json`, and become assertions with tolerances once understood.
- Integration results are **not** required for a merge in the early milestones, but a milestone is not closed until
  its scenarios pass.

## 6. Record and replay

`ONDRA_RECORD=<file>` makes the transport write every datagram, both directions, with a monotonic timestamp and the
channel (a simple length-prefixed binary format; SRP proofs, the password-derived values and chat sent by the avatar
are redacted by the packet decoder before writing, and the file is documented as sensitive anyway).
`ReplayTransport` feeds a recording back in real or virtual time, and the session under test sees exactly what it saw
live. Uses:

- turning a live bug ("it walked into lava at 02:13") into a failing test from the recording;
- regression packs of real traffic from several Luanti versions, replayed in CI without a server;
- the source of calibration data for physics and the golden captures of layer 2.

## Cross-cutting rules

- **Determinism**: tests seed all random sources (`Random(seed)` printed on failure) and use the injected clock.
- **No flakiness budget**: a test that fails once in a hundred runs is a bug in the test or in the code; it is
  fixed or deleted, not retried. Integration tests retry the *scenario setup* once, never an assertion.
- **Naming**: `FooTest` per class; scenario tests `A03_MineToDepthIT`. Fixtures that mirror a C++ function carry
  the function name in the test name.
- **Parity contract with Python**: `ondra-mcp` has a contract test that loads the tool schemas and example results
  of the compatibility tier (`src/test/resources/python-contract/*.json`, written by hand from
  `luantibot/mcp_server.py`) and asserts the Kotlin tools expose the same names, the same required arguments and a
  superset of the result keys ([05](05-mcp-surface.md#compatibility-tier)).
- **Performance guards**: `BLOCKDATA` decode at least 500 blocks per second on one core, `MapStore` at most 24 KB
  per loaded block, the session thread never blocked for more than 20 ms by a single packet (measured in the
  simulation under real time).
- **Security hygiene**: no password in any fixture; logs in tests go through the same redacting appender as
  production.
- **Coverage** is reported by the build for `protocol`, `transport` and `world` (target 85 % lines); it is a smoke
  alarm, not a goal.
