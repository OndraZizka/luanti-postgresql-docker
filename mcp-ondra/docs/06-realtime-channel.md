# 06 Real-time channel

The brief asked for room for "a fast non-REST channel for reactions such as fights". This document says what "fast"
has to mean, which part of the design provides it, and what is built when. The decision is recorded in
[ADR 0007](adr/0007-realtime-channel.md).

## Where the time goes

Reacting to a zombie that hits the avatar, end to end:

| Step | Typical time | Note |
|------|--------------|------|
| Mob hits; the server notices at its next step | 0 to 90 ms (mean 45) | `dedicated_server_step` = 0.09 s, the whole game runs on that clock |
| Server sends `HP` / `ACTIVE_OBJECT_MESSAGES` | same step | UDP, unreliable-to-reliable depending on the packet |
| Network one way | under 1 ms on the host, 1 to 5 ms on a LAN, 20 to 100 ms over the internet | |
| Decode, reducer, event | under 1 ms | a `BLOCKDATA` is the only packet that takes milliseconds, and it is decoded off the session thread |
| Reflex or skill decides | at most one tick (50 ms), usually 0 | the reflex runs on arrival of the event, not only on the tick |
| Our `INTERACT` reaches the server and waits for its step | 0 to 90 ms (mean 45) | |
| **Total in-process** | **about 100 to 200 ms** | comparable to a human (200 to 250 ms) |
| REST or WebSocket hop added | 0.3 to 2 ms on localhost | negligible next to the step |
| MCP round trip through an LLM | **2,000 to 30,000 ms** | the only slow part |

Consequences:

1. **The transport between our process and a decision maker is not the bottleneck.** Replacing REST by gRPC,
   shared memory or UDP would save about 1 ms out of 150. What matters is *who decides* and *whether the decision
   waits for a model*.
2. **A fight cannot be run turn by turn through the LLM.** The decision loop for reactions has to run inside or next
   to the avatar, at tick rate, with the LLM only setting goals and arming policies.
3. A *push* channel is still needed: polling `status` through MCP at 1 Hz is both too slow and wasteful. That is
   what the stream is for, and what resources with subscriptions cover for MCP clients.

## Three tiers

```
 tier 2   LLM (MCP)           goals, plans, policy                         seconds        ondra-mcp
 tier 1   stream client       tactics at 10-20 Hz in any language          ~50 ms         ondra-stream (WebSocket)
 tier 0   reflex engine       declarative rules inside the avatar          ≤ 1 tick       ondra-control (ReflexEngine)
 ───────────────────────────────────────────────────────────────────────────────────────
          skills and control loop (20 Hz) · session · transport · UDP
```

### Tier 0: reflexes (built first)

A **reflex** is a rule the avatar evaluates itself: `when` a condition holds on the state or on an event, `do` an
action, with a priority and a cooldown. It runs on the session thread right after the reducer that produced the
event, so there is no queue between packet and decision, and it is deterministic and unit-testable under virtual
time. The LLM arms and disarms reflexes with `arm_reflex`, `disarm_reflex` and `reflexes` ([05](05-mcp-surface.md)),
or a preset is armed at startup (`ONDRA_REFLEXES=survival`).

```json
{
  "id": "guard",
  "priority": 50,
  "when": { "all": [
      { "entity": { "hostile": true, "within": 4.0, "visible": true }, "bind": "target" },
      { "hp": { "gt": 6 } } ] },
  "do": [ { "attack": { "entity": "$target", "retreat_hp": 6 } } ],
  "until": { "any": [ { "no_entity": { "hostile": true, "within": 8 } }, { "hp": { "lte": 6 } } ] },
  "cooldown": 0.5
}
```

| Part | Vocabulary |
|------|------------|
| Triggers | `tick` (default), `event` (`Damaged`, `EntityAppeared`, `Chat`, `Died`, `Teleported`, `ItemDropped`, `NodeChanged` in a region, `SoundHeard`) |
| Predicates | `hp`, `breath`, `time_of_day` / `night`, `in_liquid`, `standing_in` (node group), `entity` (kind, hostile, name, within, visible, bind), `no_entity`, `has_item`, `job` (is a job running), `chat_from` (exact sender) |
| Actions | `attack`, `flee` (away from a bind, toward a safe spot), `swim_up`, `step_back`, `eat`, `equip_armor`, `shoot`, `look_at`, `say`, `cancel_job`, `respawn`, `select_slot` |
| Control | `priority`, `cooldown`, `until` (when to stop), `max_fires`, `resume` (give the lease back to the preempted skill) |

Design rules:

- **Declarative, not a script.** No loops, no user code in the process; a rule is data that can be validated,
  listed, logged and replayed. Anything more complex is tier 1.
- **Bounded.** At most 32 rules; a rule fires at most 20 times per second; actions are rate-limited like the MCP
  ones; a rule that fires 100 times without effect is disarmed and an event says so.
- **Safe by default.** Reflexes cannot send chat that starts with `/`, cannot drop, give or craft, and cannot move
  items unless the rule says `allow_inventory`. All reflexes disarm on disconnect and are not persisted.
- **Observable.** `reflexes` returns, per rule, `fired`, `last_fired` and `last_result`; each firing is an event.

Built-in presets (JSON files in the `ondra-control` resources):

| Preset | Rules |
|--------|-------|
| `survival` | `drown` (breath low: swim up or pillar), `burn` (in fire or lava: leave), `defend` (hit by a hostile within reach: fight back), `flee` (HP at or below 4: run from hostiles, eat if possible) |
| `autorespawn` | respawn after the death screen, then `recover_items` if it is safe |
| `none` | the default in compatibility mode, so behaviour matches the Python server until a prompt asks for more |

### The control lease and priorities

Every action that moves, looks or holds a key takes the **control lease** ([01](01-architecture.md#concurrency-model)).

| Level | Holder | Preempts |
|-------|--------|----------|
| 90 | `SAFETY` reflexes (`drown`, `burn`) | everything |
| 60 | `REFLEX_HIGH` (`flee`, `defend`) | skills, stream, raw input |
| 40 | stream client holding the lease | skills |
| 30 | `REFLEX_LOW` (opportunistic, such as picking up items) | skills |
| 10 | skills (`goto`, `dig`, `attack` started by the LLM) | nothing |

When a higher level takes the lease, the lower holder is *suspended* if it declared itself resumable (`goto`,
`mine_to_depth`, `dig` of a single node) and *cancelled* otherwise (`craft`, inventory work, which would be unsafe
half-done). A suspended skill resumes where it was when the reflex releases the lease, replanning first; if it
cannot, it ends with `CANCELLED` and a `detail` naming the rule ("preempted by flee at 12:03"). The LLM sees the
preemption as an event and in the job result, which is how it learns that its goto was interrupted by a fight.

### Tier 1: the stream (built after reflexes)

For programs that want more than rules allow: a local tactical bot in Python or Rust, a small fast model, a
dashboard, a recorder. Module `ondra-stream`, a sibling of `ondra-mcp`, depends only on `ondra-skills`
([01](01-architecture.md)). It exposes **a WebSocket on `127.0.0.1:${ONDRA_STREAM_PORT}`** with JSON text frames. It
is not REST: the connection is persistent, bidirectional and push-based, which is what a reactive loop needs; the
payloads are small enough (state at 20 Hz is about 150 bytes) that JSON costs nothing measurable.

**Client to server** (every frame has `"t"`; `"v": 1` in the first):

| `t` | Fields | Effect |
|-----|--------|--------|
| `hello` | `v`, `client`, `token` | Authenticates (the token is `ONDRA_STREAM_TOKEN`, mandatory when bound to a non-loopback address) |
| `subscribe` | `topics` (`state`, `entities`, `events`, `chat`, `inventory`, `map_changes`), `rate` per topic (Hz), `filter` (`entity_within`, `event_types`) | Starts the feed; can be repeated to change it |
| `cmd` | `id`, `op`, `args` | Runs an `AvatarApi` operation; `op` and `args` are the MCP tool names and arguments ([05](05-mcp-surface.md)) |
| `cancel` | `id` | Cancels that command's job |
| `lease` | `op` (`acquire`, `release`), `priority` (at most 40) | Takes or gives up the control lease for raw input |
| `input` | `seq`, `keys`, `yaw`, `pitch`, `speed`, `direction` | Sets the desired `InputState`; only while holding the lease; the avatar keeps stepping physics and sending `PLAYERPOS` |
| `reflex` | `op` (`arm`, `disarm`, `list`), `rule` | Same as the MCP tools |
| `ping` | `n` | Answered with `pong` for latency measurement |

**Server to client:**

| `t` | Fields |
|-----|--------|
| `welcome` | `v`, `avatar`, `tick`, `ts`, `protocol` |
| `state` | `tick`, `ts`, `pos`, `vel`, `yaw`, `pitch`, `hp`, `breath`, `on_ground`, `link`, `job`, `lease` (latest-wins) |
| `entities` | `tick`, `added`, `changed`, `removed` (deltas against the previous frame sent to this client; a full list on subscribe) |
| `event` | `seq`, `tick`, `ts`, `type`, `data` (the `AvatarEvent`, see [03](03-world-model.md#events)) |
| `result` | `id`, the envelope of [05](05-mcp-surface.md#result-envelope) |
| `lag` | `dropped` (count), `topic` |
| `pong` | `n`, `ts` |
| `error` | `code`, `message`, `id` when it concerns a command |

**Backpressure.** Each client has a bounded outbound queue (256 frames). `state` and `entities` are
**conflated**: a newer frame replaces an unsent older one, so a slow client sees fewer frames, never stale ones.
`event` and `chat` are lossless until the queue is full; then the oldest are dropped and the client receives
`lag` with the count (and with `seq` gaps it can detect the loss). A client that stays more than 2 s behind is
disconnected. Inbound: at most 100 commands per second and 30 `input` frames per second; excess commands get
`error` `RATE_LIMITED`.

**Why WebSocket JSON rather than gRPC or a binary protocol:** the bottleneck is the 90 ms server step, not
serialization; JSON is debuggable with a browser or `websocat`, needs no code generation, and any language has a
client. The `AvatarApi` port and the frame vocabulary are transport-agnostic, so a gRPC or Unix-socket front-end
can be added later as one more sibling module without touching the core.

**Security.** Loopback only by default; a non-loopback bind requires a token and logs a warning at startup. The
stream has exactly the permissions of the MCP surface: no slash commands, no raw packets, no access to the
password.

### Tier 2: MCP

Slow deliberation. The LLM sets goals (`goto`, `mine_to_depth`), arms policies (`arm_reflex`), and watches through
resources or polling. Because the policy runs below it, a tool call that takes the model 20 seconds to issue does
not leave the avatar defenceless in between.

## What is built when

| Milestone | Delivers |
|-----------|----------|
| M3 | Control lease and `InputState`, tick loop; no reflexes yet |
| M6 | `attack` and `defend` as skills, the first hard-coded safety behaviour |
| M7 | `ReflexEngine`, the DSL, presets, `arm_reflex` tools; `ondra-stream` with state, events, commands and input |
| M8 | Hardening: rate limits, auth, soak tests, `ONDRA_STREAM_SOCKET` for a Unix-domain socket, optional streamable HTTP MCP |

## How reaction latency is measured

Each event carries the arrival time of the packet that caused it; each action records the time its packet was
sent. The difference is the **in-process reaction time**, logged per reflex firing and exposed in `reflexes`
(minimum, median, maximum). Together with the round-trip time the MTP layer measures, it lets the test suite
assert a budget (for example "reflex fires within 60 ms of the event under virtual time") and lets a live run show
how much of the remaining delay belongs to the server's step.
