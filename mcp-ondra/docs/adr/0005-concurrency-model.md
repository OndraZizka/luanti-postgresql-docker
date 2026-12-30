# ADR 0005: Coroutines, one writer, immutable snapshots

- Status: accepted
- Date: 2026-12-30

## Context

An avatar reacts to a stream of packets, runs a 20 Hz control loop, serves MCP calls that may last minutes, and may
have a fast stream and reflexes on top. The Python client does all of it on one blocking thread, so a long action
starves everything else (no packet pump during a `goto`, no chat read during a fight), and shared state is guarded
by luck.

Requirements: deterministic state changes, no locks to reason about, cancellable long actions that always release
the keys they hold, reads from any thread without stalls, and tests that run minutes of game time in milliseconds.

## Decision

Kotlin coroutines with these rules ([01](../01-architecture.md#concurrency-model)):

1. **One writer.** A single-threaded dispatcher (`limitedParallelism(1)`) runs the reducers, the tick loop, skill
   state machines and reflexes. It is the only context that mutates avatar state.
2. **I/O and decoding are elsewhere.** The UDP loops run on `Dispatchers.IO`; decompression and block parsing on
   `Dispatchers.Default` and produce immutable values the writer only swaps in.
3. **Readers never lock.** `AvatarState`, entity tables, inventories and chat are immutable snapshots published
   through atomic references; `MapStore` is a concurrent map of immutable blocks; events flow through a `SharedFlow`
   with `DROP_OLDEST`, reporting loss with a synthetic `EventsDropped`.
4. **Actions are coroutines.** Cancelling the caller cancels the action; every action releases held keys in a
   `finally` block run as `NonCancellable`.
5. **A control lease** with priorities arbitrates movement, look and held keys between skills, reflexes and stream
   clients ([06](../06-realtime-channel.md)).
6. **Time is injected** (`TimeSource`) and waits use `delay`, so tests use `runTest` virtual time.

## Consequences

- No data races by construction on the avatar state, and ordering is the order of arrival.
- A slow reducer stalls everything, so the design bounds the work on the writer: decode off-thread, a watchdog that
  logs any packet taking more than 20 ms, bounded queues, and no blocking calls (a lint rule in review).
- Copy-on-write snapshots cost allocation; at tens of entities and one block per packet it is cheaper than locks
  and keeps readers trivial.
- Everything that waits is testable under virtual time; production code never calls `Thread.sleep` or reads the
  wall clock directly.
- Coroutine stack traces are harder to read; the logging adds the avatar and job ids to the MDC.

## Alternatives considered

- **Virtual threads (JDK 25) with blocking code**: attractive for plain I/O, but state still needs one writer, and
  structured cancellation and virtual time in tests are better in coroutines.
- **An actor per component (Akka-style)**: more machinery than one writer thread needs, and many more message types.
- **Shared mutable state with locks**: what the Python code does without locks; unattractive in a code base meant to
  grow.
- **Reactive streams (Flow, Reactor)**: good for the event feed (and used there), awkward for imperative action
  sequences such as "walk, aim, dig, wait, check".
