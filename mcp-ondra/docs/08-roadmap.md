# 08 Roadmap

Eight milestones after the skeleton, ordered so that every one ends in something that runs against the real server
and that a person can try through MCP. Estimates are rough working days for one developer who has read these
documents; they are for ordering and for noticing slippage, not promises.

**Definition of done for every milestone:** `mvn verify` is green; the scenarios listed under *Exit* pass as
integration tests ([07](07-testing.md)); the tools it adds are in [05](05-mcp-surface.md) with the shapes shown there;
the documents it touched are updated in the same change; no behaviour was copied from the Python code
([ADR 0002](adr/0002-clean-room-protocol-implementation.md)).

**Python stays the fallback until M6.** The Python `luantibot` server keeps working and keeps being what
`luanti-autoplayer` runs by default; the Kotlin server is switched in per [05](05-mcp-surface.md#migrating-from-the-python-server)
once the compatibility tier is complete, which is the end of M6.

| | Name | Adds | Days |
|-|------|------|-----:|
| M0 | Design and skeleton | these documents, eight modules, 45 tests, stdio MCP smoke test | done |
| M1–M6 | Connect to fight | implemented and run live on Mineclonia: handshake, map, movement, dig/place, crafting, smelting, armor, containers, mining down; plus `fill_region`/`dig_region`/`find_flat_patch`, reflexes (fight/flee/respawn), `goto dig`; 23 play-test sessions with the AI autoplayer drove the fixes; `shoot` and `smelt` of multiple items remain lightly tested | usable |
| M1 | Connect and know | UDP transport, MTP reliability, handshake and SRP, definitions, session, reconnect | 6 |
| M2 | See | map streaming, entities, queries | 5 |
| M3 | Move | physics, tick loop, A*, control lease, jobs | 8 |
| M4 | Touch | dig, place, interact, respawn | 5 |
| M5 | Items and knowledge | inventory actions, crafting, containers, armor, give, game knowledge | 8 |
| M6 | Fight | melee, bow, defend; Python retired as default | 6 |
| M7 | React | reflex engine, WebSocket stream | 6 |
| M8 | Harden | HTTP MCP, auth, soak, packaging | 5 |

## M0 Design and skeleton (done)

The documents 00 to 09 and the ADRs; the Maven build with eight modules and downward-only dependencies; the wire
primitives, MTP codec, command ids, key bits, compression and handshake builders; `MapStore`, `InputState`, the
`AvatarApi` port with an offline implementation; a stdio MCP server with two placeholder tools that passes a
protocol smoke test. **Exit:** met (`mvn verify`, 45 tests, stdout clean).

## M1 Connect and know

- `UdpTransport` on a `DatagramChannel` with the receive and send loops of [01](01-architecture.md); MTP reliability
  (windows, ACKs, resend with RTT estimate, reorder buffer, split sending and reassembly, ping and 30 s timeout).
- `Srp` (SHA-256, 2048-bit group), `FIRST_SRP` registration, the handshake state machine, `ACCESS_DENIED` handling.
- Decoders and reducers for `HELLO`, `AUTH_ACCEPT`, `NODEDEF` (all 2,600+ Mineclonia nodes), `ITEMDEF`, `MOVEMENT`,
  `TIME_OF_DAY`, `HP`, `BREATH`, `PRIVILEGES`, `INVENTORY`, `CHAT_MESSAGE`, `MOVE_PLAYER`, `UPDATE_PLAYER_LIST`,
  `SHOW_FORMSPEC`, `HUD_SET_PARAM`, `CSM_RESTRICTION_FLAGS` (ignored). Everything else is counted and ignored.
- `AvatarSession` with the state machine and backoff reconnect; definitions cached by hash.
- Tools: `connect`, `disconnect`, `status` (without map-derived fields), `inventory`, `chat`, `chat_read`, `wait`.
- The stdio smoke test of M0 (initialize, tools, errors, clean exit, stdout holds only JSON) becomes an automated test
  against the packaged launcher.
- Settles the open questions of [02](02-protocol.md): is `REQUEST_MEDIA` required, how the spawn position arrives,
  the real peer timeout.

**Exit:** the avatar logs in to the docker server, sits there for 10 minutes without being kicked, reads and sends
chat, lists its inventory, survives `docker restart` (A10) and the server shutting it out and in again; the
decoders match golden bytes captured from a stock client. SRP is verified against the real server for a new and
an existing account.

## M2 See

- `BLOCKDATA` decode off-thread, `GOTBLOCKS`/`DELETEDBLOCKS`, `MapStore` eviction, `ADDNODE`/`REMOVENODE`,
  `NODEMETA_CHANGED`, the view-cone policy (fov 255, `wanted_range`).
- Active objects: `ACTIVE_OBJECT_REMOVE_ADD`, `MESSAGES` (position, properties, punched, armor, attach), `EntityTable`.
- World queries: `findNodes`, `isStandable`, `raycast`, `lineOfSight`, `knownFraction`.
- Tools: `entities`, `find_blocks`, `node_at`, `map`, `look_around`; `status` completes (`standing_on`, hostiles).
- Resources `avatar://state`, `inventory`, `entities`, `chat`, `map`.

**Exit:** `find_blocks` and `node_at` answer like the Python server on the same world; the `map` slice of the
spawn area looks right to a human with the game open next to it; the world cost stays under its memory budget in a
30-minute soak with the avatar standing still and turning; the server stops resending blocks (no GOTBLOCKS stall).

## M3 Move

- `Physics` calibrated against a recording of the real client; `TickLoop`; `PLAYERPOS` cadence and de-duplication;
  fall damage report; `MOVE_PLAYER` handling.
- `Pathfinder` (A*, costs, frontier exploration), `ControlLease`, `Job` and progress reporting.
- Tools: `goto`, `look_at`, `look`, `hold_keys`, `stop`, `path_check`, `job_status`, `job_cancel`.

**Exit:** A1 (100 nodes of mixed terrain and a 1-node ledge with no `moved_too_fast`); a calibration report of
speeds, jump and fall against the real client committed under `docs/`; goto across unknown space reaches a goal 60
nodes beyond the loaded map; cancelling a job releases every key.

## M4 Touch

- `INTERACT` builder, `DigParams` from item definitions and stack metadata, the dig timeline with prediction,
  placement with facing and sneak, `interact` on nodes, container open and close, `select_slot`, `respawn`.
- `Digger` with tool choice and drop collection; `mine_to_depth` with hazard checks.
- Tools: `dig`, `place`, `interact`, `select_slot`, `respawn`, `mine_to_depth`.

**Exit:** A2, A3, A5 (best tool picked, stone and iron mined), the tree-chopping half of A4, death and respawn
without human help; every silent-refusal case in [04](04-actions.md#digging) has a simulation test.

## M5 Items and knowledge

- `INVENTORY_ACTION` encoder; `InventoryModel` merging and reservation; `Crafter` (2x2, 3x3 near a table, preview
  check); furnace and container work; `Equipper`; `Giver`; `Eater`; `use_item`.
- The knowledge-pack loader and the server dump mod ([09](09-game-knowledge.md)); probing fallback.
- Tools: `craft`, `open_crafting_table`, `smelt`, `move_item`, `container`, `equip_armor`, `drop`, `give`, `eat`,
  `use_item`, `recipes`, `describe`, `recover_items`.

**Exit:** A4 complete (wood to a wooden pickaxe), A6 (iron armor on, both ways), A9 (10 cobblestone handed to a
named player 5 nodes away); `craft` finds recipes for every craftable item of the dump without a hand-written list.

## M6 Fight

- `Fighter` (approach, aim, cooldown-timed punches, strafe, retreat to an HP floor), `Archer` (zoom-bit route, the
  place-bit route as fallback, ballistics, target lead), hostile classification from the knowledge pack,
  knockback handling, `defend` as a skill.
- Tools: `attack`, `shoot`, `defend` (the compatibility `defend` becomes the real one).

**Exit:** A7 (kill a zombie at night, no death, or a clean respawn) and A8 (skeleton at range with a bow), twenty runs
each, with initial targets of 18 of 20 without dying for the zombie and 14 of 20 kills for the skeleton (revisited
after the first live runs, because both depend on the game's difficulty settings); the whole compatibility tier
answers with the old keys. **Decision gate:** the Kotlin server becomes the default in `luanti-autoplayer`; the
Python server stays in the repository, marked legacy, for one more release.

## M7 React

- `ReflexEngine`, the rule DSL with its validator, the presets, `arm_reflex`/`disarm_reflex`/`reflexes`, the lease
  levels of [06](06-realtime-channel.md).
- `ondra-stream`: WebSocket server, subscriptions with conflation, commands, raw input under the lease, lag
  accounting, token auth; an example client (about 100 lines of Python) that kites a mob.

**Exit:** A11 (retreat within two server steps of damage, no model in the loop, latency percentiles reported by
`reflexes`); the example stream client wins a fight the MCP path would have lost; slow-client backpressure test passes.

## M8 Harden

- Streamable HTTP transport for MCP next to stdio; rate limits and quotas on every front-end; `ONDRA_STREAM_SOCKET`.
- An 8-hour soak with the autoplayer prompts against the docker server (no crash, no leak, no stuck lease); a fuzz
  corpus from the soak's recordings; the performance guards of [07](07-testing.md) as build failures.
- Packaging: a distribution archive with `bin/ondra-mcp`, the runtime jars and the knowledge-pack generator;
  optionally a container image (tagged `<image>:<YYYY-MM-DD>-<short-git-hash>` and `:latest`, as for the other images
  in this repository); README and runbook polished; a CI workflow running layers 1 to 4 on every change.

**Exit:** the soak passes; a new machine can go from `git clone` to a connected avatar with the README alone.

## Risks

| Risk | Likelihood | Effect | Mitigation |
|------|-----------|--------|------------|
| Physics differs from the client enough for the server to reset us | medium | A1 fails, long walks stutter | Calibrate against recordings (M3 is the biggest milestone for this reason); move below nominal speed; the server tolerance is a lag pool, not a fixed limit; fall back to teleport-aware planning |
| SRP or handshake subtlety | low | no login | FakeServer implements the server side independently; real server in M1 before anything else |
| View-cone starvation makes the map spotty | medium | planning fails in caves | fov 255 and `wanted_range` steering, frontier exploration, `knownFraction` waits; recorded in 03 |
| Mineclonia hides mob health from the wire | certain | fights guess | knowledge pack (stats per mob) plus inference from hits, knockback and removal; reflex on the avatar's own HP, which is observable |
| Protocol changes in a newer Luanti | medium over a year | decode failures | pinned version, `AUDIT.md` per command, version check on HELLO that refuses unknown protocol versions loudly |
| MCP SDK churn | medium | rework in `ondra-mcp` | the SDK sits behind `AvatarMcpServer`; pinned; contract test for the tool schemas |
| `zstd-jni` native library problems on a platform | low | no map | the jar bundles natives for common platforms; the decompressor is behind one interface; a pure-Java fallback is a documented option |
| The LLM spams actions | high | chat ban, wasted game time | per-tool rate limits, chat bucket, `BUSY` for second movement jobs, safe reflex presets |
| Session thread stalls (a slow decode, a bug) | medium | missed packets, timeouts | decode off-thread, a watchdog that logs any packet taking more than 20 ms, bounded queues |
| Scope creep from "the game has X" | high | schedule | everything beyond the scenarios goes to the backlog below |

## Backlog (after v1)

Reading the hunger and armor HUD bars from `HUD_ADD`/`HUD_CHANGE`; sleeping and beds; boats and minecarts; fishing;
villager trading (right-click an entity, then a formspec); redstone helpers; generic formspec parsing for arbitrary
mods; several avatars in one process; a companion server mod over mod channels for live recipes and mob data; SSE
or gRPC front-ends; a Luanti 5.19+ upgrade checklist (diff `networkprotocol.h`, re-run the audit); learned
behaviours from recordings.
