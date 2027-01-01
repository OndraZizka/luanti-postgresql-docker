# 05 MCP surface

What an LLM sees. The surface is deliberately two tiers: a **compatibility tier** that keeps the names, arguments
and result keys of the Python `luantibot` server (so `luanti-autoplayer`'s prompts keep working unchanged), and a
**new tier** for what the Python server cannot do. Both are thin wrappers over `AvatarApi`
([01](01-architecture.md)); no game logic lives in `ondra-mcp`.

## Principles

1. **Names and shapes of the old tools do not change.** Result keys are only ever *added* to.
2. **One result envelope**, structured and also rendered as text, so clients that ignore `structuredContent` still work.
3. **Gameplay outcomes are data, usage errors are errors.** `isError` marks a call the avatar refused or could not
   start; an action that ran and did not reach its goal returns `ok: false` with a reason (like the Python
   `arrived: false`).
4. **Long actions never hold a call hostage.** Every job tool blocks for at most `wait` seconds and then hands back a
   job id ([Long-running actions](#long-running-actions)).
5. **Every answer carries enough state to decide the next step** (position, HP, what changed), so the model does not
   spend a call on `status` after each action.
6. **Small outputs.** Lists are capped, numbers rounded; a full map is never returned, only slices on request.

The Kotlin MCP SDK stays behind the `AvatarMcpServer` port ([ADR 0006](adr/0006-mcp-sdk-behind-a-port.md)). SDK
0.17.1 provides what this needs: `Tool` with `outputSchema` and `ToolAnnotations`, `CallToolResult.structuredContent`
and `isError`, progress notifications, resources with `sendResourceUpdated`, and (experimental) tasks.

## Result envelope

Every tool returns one JSON object, as `structuredContent` and as pretty-printed JSON text in `content[0]`:

```json
{
  "ok": true,
  "...tool-specific keys, Python-compatible where a Python tool exists...": "...",
  "reason": null,
  "detail": null,
  "state": { "position": [10, 64, -3], "hp": 20, "link": "IN_GAME", "job": null }
}
```

| Key | Meaning |
|-----|---------|
| `ok` | The action achieved its goal. `null` while a job is still running. |
| `reason` | `null`, or a `FailureReason` ([04](04-actions.md#failure-taxonomy)) |
| `detail` | A sentence written for the model: the cause and the cheapest fix. Present whenever `ok` is not true. |
| `state` | Compact avatar snapshot taken *after* the action: `position` (nodes), `hp`, `link`, `job` (the running job, if any). |
| `job` | Only for job tools that did not finish: `{ "id": "j7", "running": true, "elapsed": 25.1, "progress": "..." }` |

Only the Python-compatible keys are stable promises; `state` and `detail` may grow.

## Errors

| Situation | Response |
|-----------|----------|
| Unknown tool, malformed JSON-RPC | JSON-RPC error (`-32601`, `-32602`), produced by the SDK |
| Invalid arguments (missing `x`, non-number, unknown enum) | `isError: true`, `reason: "INVALID_ARGUMENT"`, `detail` names the argument |
| Not connected, dead, unknown item or target, no permission, busy, not implemented | `isError: true`, with the `FailureReason` |
| Action ran, goal not reached (unreachable, timeout, nothing happened, rejected) | `isError: false`, `ok: false`, with the `FailureReason` |

An exception inside a tool never escapes as a protocol error: it becomes `isError: true`, `reason: "INTERNAL"`, with
the exception class and message in `detail`, and a stack trace in the log (stderr).

The M0 skeleton is simpler than this: its two placeholder tools map every `ActionResult.Failed` to `isError: true`
and have no envelope. The split above, the envelope and the `reason` strings arrive with the first real tools in M1.

## Long-running actions

`goto`, `mine_to_depth`, `defend`, `smelt`, `craft` for large batches, `give`, `attack` and `shoot` can take minutes.

```
call goto(x, y, z, timeout=600, wait=30)
  → finished within 30 s:  { ok: true, arrived: true, ... }
  → still walking:         { ok: null, job: { id: "j7", running: true, elapsed: 30.0, progress: "at (40, 63, 2), 52 to go" } }
call job_status(id="j7", wait=60)       # blocks up to 60 s more, returns the same shape
call job_cancel(id="j7")                # releases the keys and answers { ok: false, reason: "CANCELLED", ... } for the job
```

- `timeout` is the *action's* deadline (the Python meaning: give up after N seconds with `TIMEOUT`). `wait` is how
  long *this call* may block. Compatibility tools default `wait` to their `timeout` plus 5 s, so they behave exactly
  like the Python server (block until done). New tools default to `wait = 60`.
- `async: true` (any job tool) returns the job id immediately.
- If the client sends a `progressToken`, the server emits `notifications/progress` about every 2 s with a message such
  as `at (40, 63, 2), 52 to go`; clients that reset their request timeout on progress then never time out.
- **One movement job at a time** (the control lease, [01](01-architecture.md#concurrency-model)). Starting another
  movement job fails with `BUSY` and names the running one; `preempt: true` cancels it first. Chat, inventory
  reads, `status`, `entities` and all resources work while a job runs, which is how a model can watch a fight and
  call `job_cancel`.
- Jobs outlive their call: if the model forgets one, it finishes or times out by itself and its result stays
  readable through `job_status` for 10 minutes. Disconnecting cancels all jobs.
- MCP's experimental *tasks* feature maps one-to-one onto this (a job is a task) and can replace the explicit
  `job_*` tools for clients that support it; until then the explicit pattern works with every client.

## Compatibility tier

Same names, same required arguments, same result keys as `luantibot` (`mcp-server/luantibot/mcp_server.py`). The
autoplayer reaches them as `luantibot_<name>` because of the key under `mcp.servers` in its `opencode.json`.

**Snapshot.** The table follows the Python server at its submodule commit `32e82cd` *plus the uncommitted
`dig_batch` and `place_batch` additions in its working tree on 2026-12-30* (the autoplayer prompts already tell the
model to use them). The Python server is still changing, so diff its `TOOLS` list against this table before declaring
parity at M6.

**Why batches exist, and why they stay.** A model turn costs seconds while placing a block costs about one, so
one-block-per-call play is dominated by thinking time. The batch tools run a short pre-planned sequence in one call,
with guards that stop it when the situation changes. The new tier generalises the idea (`batch` below), and the same
guard predicates (HP floor, hostile within N, hazardous neighbour) are the vocabulary of reflexes
([06](06-realtime-channel.md)), so there is one implementation of "is it still safe to continue".

| Tool | Arguments (defaults) | Result keys kept | Added / changed |
|------|----------------------|------------------|-----------------|
| `connect` | `host`, `port`, `username`, `password`, `wait_for_map` (15) from `LUANTI_*` when omitted | `connected`, `username`, `position`, `hp`, `blocks_loaded`, `privileges`, `greeting_sent` | Idempotent when already connected to the same server and name. Waits for the map by `knownFraction`, not only by time. Greets in chat like Python (text from `ONDRA_GREETING`, off with an empty value). `link`, `protocol`, `server_version`. |
| `disconnect` | none | `connected` | Cancels jobs, sends a polite DISCO. |
| `status` | none | `position`, `exact_position`, `hp`, `dead`, `standing_on`, `blocks_loaded`, `lowest_y_known`, `hostiles_nearby`, `players_nearby`, `time_of_day`, `time_of_day_fraction`, `day_phase`, `privileges`, `connected_for_seconds` | `link`, `breath`, `velocity`, `on_ground`, `yaw`, `pitch`, `selected_slot`, `hotbar_size`, `open_container`, `job`. `hostiles_nearby` comes from the knowledge pack, not name keywords. |
| `inventory` | none | `items` (`slot`, `name`, `count`), `wield_index` | Per item `wear` and `meta` flags; `armor` (head, torso, legs, feet), `offhand`, `hotbar_size`. Slots are 0-based, as on the wire. |
| `goto` | `x`, `y`, `z`, `tolerance` (1), `timeout` (180) | `arrived`, `position`, `hp` | `distance_left`, `path_nodes`. Unknown space no longer blocks: the planner explores toward the goal. |
| `look_at` | `x`, `y`, `z` | `looked_at`, `yaw`, `pitch` | Accepts `entity` (id) instead of coordinates. |
| `dig` | `x`, `y`, `z`, `timeout` (30) | `dug`, `was`, `now`, `tool_slot`, `expected_seconds` | `tool` (item name) to force a tool; `collect` (true) waits for the drops; `drops`. |
| `place` | `x`, `y`, `z`, `item` | `placed`, `node` | `x y z` is the **cell to fill** (as Python); `against` (`"x,y,z"`) and `sneak` choose the support; `facing` (yaw degrees) orients stairs and chests. |
| `dig_batch` | `positions` (2 to 4 `[x, y, z]`, in order), `timeout` (30 per target, 1 to 60) | `results` (per target `position`, `dug`, `was`, `now`, `tool_slot`, `expected_seconds`, `error`), `dug_count`, `failed_count`, `failures`, `position`, `hp`, `stopped_reason` | Same guards as Python, which become reflex-style predicates ([06](06-realtime-channel.md)): stops when HP is 8 or below or a hostile is within 6 nodes, skips targets more than 8 nodes away, in the avatar's own body space or underfoot, or beside a known liquid or damaging node; a failed target does not stop the rest. |
| `place_batch` | `positions` (2 to 48 `[x, y, z]`, in build order), `item` | `results` (per target `position`, `placed`, `was`, `now`, `error`), `placed_count`, `failed_count`, `item`, `position` | Attempts every target even after failures; never fills the avatar's feet or head space; walks into reach without standing in the target cell. |
| `chat` | `message` | `sent` | Rate limiting (6 per 10 s) and splitting at 500 characters; `reply` for slash commands; `queued` when delayed. |
| `chat_read` | none | `messages` (`sender`, `text`, `kind`), `count` | Drains, as before, at most 100; `ts` and `dropped`. |
| `wait` | `seconds` (10, 1 to 30) | `waited_seconds`, `connected_for_seconds` | Returns early (`interrupted: "damage"`) when hurt. The avatar keeps its position and answers pings. |
| `find_blocks` | `name`, `radius` (32), `limit` (20) | `name`, `count`, `positions` | `name` may be `group:<g>`; `nearest_first`; `unknown_fraction` of the searched box. |
| `node_at` | `x`, `y`, `z` | `name`, `walkable`, `diggable`, `damage_per_second`, `metadata`, `inventory` | `param2`, `light`, `groups`, `loaded` (false for unknown space, never "air"). |
| `craft` | `item`, `times` (1) | `crafted` (`name`, `count`) | Uses the knowledge pack; walks to a crafting table when needed; `used` ingredients; `missing` list on failure. |
| `open_crafting_table` | `x`, `y`, `z` | `opened`, `craft_grid_slots`, `position` | Kept for compatibility; walks into reach and clicks the table. `craft` does this itself when needed. |
| `smelt` | `x`, `y`, `z`, `item`, `fuel`, `count` (1), `timeout` (180) | `output` | Works for furnaces, blast furnaces and smokers; `fuel_used`. |
| `mine_to_depth` | `target_y`, `timeout` (900) | `reached`, `position`, `hp`, `lowest_y_known` | `torches` (true) to light the way; safer descent (never digs under lava or into water without checking). |
| `defend` | `radius` (8), `timeout` (60) | `killed`, `hp`, `remaining` | `killed` is a list of names; `retreated` when HP fell below the floor. Armable as a standing reflex ([06](06-realtime-channel.md)). |
| `entities` | `radius` (24) | `entities` (`id`, `name`, `hp`, `is_player`, `position`, `distance`) | `kind` (`mob`, `item`, `player`), `hostile`, `velocity`, `item` for drops (name and count); `hp` is `null` when the game keeps it out of the engine (Mineclonia mobs). Still at most 40, nearest first. |

## New tier

Everything below is new. Arguments in `[]` are optional. Milestones refer to [08](08-roadmap.md).

### Acting on the world

| Tool | Arguments | Result | Milestone |
|------|-----------|--------|-----------|
| `batch` | `steps` (at most 50 of `{ tool, args }`, from `dig`, `place`, `goto`, `interact`, `select_slot`, `move_item`, `craft`, `wait`), `[stop_on]` (`failure`, `hp_below` default 8, `hostile_within` default 6, `hazard`), `[timeout]` | `results` (one envelope per step), `completed`, `stopped_at`, `stopped_reason` (job) | M4 |
| `interact` | `x`, `y`, `z`, `[sneak]`, `[item]` | `node_before`, `node_after`, `formspec` (name, if one opened), `container` (position) | M4 |
| `use_item` | `[item\|slot]`, `mode` (`use`, `activate`, `hold`), `[seconds]`, `[x,y,z\|entity]` | `used`, `item_before`, `item_after`, `count_left` | M5 |
| `eat` | `[item]` | `ate`, `food_left` | M5 |
| `drop` | `item`, `[count]`, `[all]` | `dropped`, `entity` ids | M5 |
| `give` | `player`, `item`, `[count]`, `[timeout]` | `given`, `picked_up_by`, `left_on_ground` (job) | M5 |
| `select_slot` | `slot` | `selected`, `item` | M4 |
| `respawn` | none | `respawned`, `position`, `death_position` | M4 |
| `recover_items` | `[timeout]` | `collected`, `lost` (job) | M5 |

### Inventory and equipment

| Tool | Arguments | Result | Milestone |
|------|-----------|--------|-----------|
| `move_item` | `from` (`{list, index}`), `to` (`{list, index}`), `[count]`, `[container]` (`x,y,z`) | `moved`, `from_after`, `to_after` | M5 |
| `container` | `x`, `y`, `z`, `action` (`list`, `take`, `put`, `close`), `[item]`, `[count]` | `lists`, `moved` | M5 |
| `equip_armor` | `[item]` (default: best of each piece), `[unequip]` | `equipped` per slot, `armor_points` | M5 |
| `recipes` | `[output]`, `[ingredient]`, `[craftable]` | `recipes` (output, grid, group ingredients), `craftable_now` | M5 |
| `describe` | `item` or `node` | groups, tool capabilities, dig times with carried tools, hardness, food value | M5 |

### Fighting

| Tool | Arguments | Result | Milestone |
|------|-----------|--------|-----------|
| `attack` | `entity` (id) or `name`, `[hits]`, `[until]` (`dead`, `gone`), `[timeout]`, `[retreat_hp]` | `hits_sent`, `target_gone`, `hp`, `drops_collected` (job) | M6 |
| `shoot` | `entity` or `x,y,z`, `[weapon]`, `[charge]` (0 to 1, default 1) | `fired`, `arrow_entity`, `arrows_left`, `predicted_hit` | M6 |
| `arm_reflex`, `disarm_reflex`, `reflexes` | see [06](06-realtime-channel.md) | rule ids and their statistics | M7 |

### Raw control (experts)

| Tool | Arguments | Result | Milestone |
|------|-----------|--------|-----------|
| `look` | `yaw`, `pitch` | the pose that was set | M3 |
| `hold_keys` | `keys` (`forward`, `back`, `left`, `right`, `jump`, `sneak`, `sprint`, `dig`, `place`, `zoom`), `seconds` (at most 10) | `position` before and after | M3 |
| `stop` | none | cancels the movement job and releases every key | M3 |

Raw tools take the control lease like any other movement job, never hold a key past `seconds`, and cannot be used to
send chat or inventory actions; they exist for debugging and for models that want fine control, not for routine play.

### Observation

| Tool | Arguments | Result | Milestone |
|------|-----------|--------|-----------|
| `map` | `[y]` (default feet level), `[radius]` (default 12, at most 24), `[view]` (`top`, `slice_x`, `slice_z`) | An ASCII slice with a legend (`#` solid, `.` air, `~` water, `L` lava, `?` unknown, `@` you, `M` mob) and a table of symbols to node names | M2 |
| `look_around` | `[radius]` (default 16) | counts of the nodes that matter (ores, water, lava, trees, containers), nearest of each with position, visible entities, light level, biome hint | M2 |
| `path_check` | `x`, `y`, `z` | `reachable`, `distance`, `steps`, `hazards` (no movement) | M3 |
| `job_status` | `[id]`, `[wait]` | the job envelope, or the list of recent jobs | M3 |
| `job_cancel` | `[id]` (default: the running job) | the cancelled job's envelope | M3 |

## Resources

For clients that support them (all read-only; each notifies with `resources/updated` at most twice per second):

| URI | Content |
|-----|---------|
| `avatar://state` | the `AvatarState` snapshot |
| `avatar://inventory` | all lists of the player inventory |
| `avatar://entities` | nearby entities |
| `avatar://chat` | the last 100 chat lines (not drained) |
| `avatar://events` | the last 200 events with timestamps |
| `avatar://jobs` | running and recent jobs |
| `avatar://map/{y}/{radius}` | the same slice as the `map` tool |
| `avatar://knowledge/{kind}/{name}` | a recipe, mob or item record from the knowledge pack |

Every resource has an equivalent tool, because many clients (the autoplayer's OpenCode among them) expose only
tools.

## Server instructions

Returned in the `initialize` result (the SDK's `instructions`), at most 25 lines, so any client explains the rules
to its model:

```
You control one avatar in a Luanti game. Coordinates are node positions (x east, y up, z north), integers.
Tools return { ok, reason, detail, state }. ok=false is normal gameplay feedback, not a crash: read `detail`,
adapt, retry differently. isError=true means the call was refused (not connected, dead, bad arguments).
Long actions (goto, mine_to_depth, defend, ...) may return a job id: poll with job_status or cancel with job_cancel.
Only one movement action runs at a time. Check `status` after surprises; check `entities` before fights.
Do not issue slash commands unless the task explicitly allows it.
```

(The last line mirrors the autoplayer's own policy; the text is configurable.)

## Annotations and descriptions

- `readOnlyHint: true` for `status`, `inventory`, `entities`, `node_at`, `find_blocks`, `map`, `look_around`,
  `path_check`, `recipes`, `describe`, `job_status`; `chat_read` is *not* read-only because it drains.
- `destructiveHint: true` for `dig`, `mine_to_depth`, `attack`, `shoot`, `drop`, `give`, `container` (take), `smelt`.
- `idempotentHint: true` for `look_at`, `look`, `select_slot`, `stop`, `connect`, `disconnect`.
- Descriptions are written for a model: one sentence of what it does, one of what it needs (tool, reach,
  privilege), one of what it returns on failure. Argument descriptions give units ("nodes", "seconds").

## Migrating from the Python server

1. Build and package: `mvn -q -pl ondra-app -am package -DskipTests` in `mcp-ondra/`.
2. In `luanti-autoplayer/opencode.json` replace only the command of the `luantibot` server (keep the key, so the
   permissions `luantibot_*` and every prompt stay valid); the environment variables are the same:

```json
"luantibot": {
  "type": "local",
  "command": ["../mcp-ondra/bin/ondra-mcp"],
  "environment": {
    "LUANTI_HOST": "{env:LUANTI_HOST}", "LUANTI_PORT": "{env:LUANTI_PORT}",
    "LUANTI_USER": "{env:LUANTI_USER}", "LUANTI_PASSWORD": "{env:LUANTI_PASSWORD}"
  },
  "protocol": "legacy",
  "timeout": { "startup": 30000, "catalog": 30000, "execution": 1200000 }
}
```

   (`protocol: "legacy"` is an OpenCode client setting; the SDK negotiates the MCP version in `initialize`, so check
   once that OpenCode lists the tools.) To run both side by side, register the Kotlin server under a different key
   (`ondra`), and a copy of the autoplayer agent whose permissions allow `ondra_*`.
3. Python stays as the fallback until milestone M6 ([08](08-roadmap.md)); the parity checklist is: every compatibility
   tool answers with the old keys, the same prompts complete the same tasks, and the A1 to A11 scenarios in
   [00](00-overview.md#acceptance-scenarios) pass.

Known differences a prompt may notice: positions in `status` are integers plus `exact_position`; `entities.hp` may
be `null`; `place` refuses nothing silently (it fails with a reason); `connect` is idempotent; `goto` may explore
unknown space instead of failing at the edge of the loaded map; tool results gain `ok`, `reason`, `detail` and `state`.

## Traffic counters and throttling

`status` carries a `traffic` object (`received` and `sent`: packets, packets/s, bytes/s and the busiest command types
with counts) plus `send_interval_seconds`; a one-line summary is written to stderr when the avatar disconnects
(`[ondra] traffic over ...`). Outgoing traffic is limited as a real client does it: at most one `PLAYERPOS` per
server-announced interval (usually 0.05 s) unless the pressed keys change, a standing-still pose only once per second,
and block acknowledgements (`GOTBLOCKS`) batched up to 255 per packet. Throttled poses are counted as
`PLAYERPOS(throttled)` and excluded from the totals.

## Geometry primitives

The server has no game-policy tool such as "build a shelter"; composition is the caller's job, from three primitives.

| Tool | Purpose |
|------|---------|
| `find_flat_patch` | Ranks `width` x `depth` patches near the avatar by flatness cost: solid nodes standing in the free volume (`height` above the floor) that must be removed, plus nodes missing under the floor, for the best floor level of each patch. Cost 0 is perfectly flat. Returns `floor` and `free_volume` corners for the following tools. Water and unloaded columns are rejected. |
| `fill_region` | Places blocks in a cuboid between two corners; modes `solid`, `hollow`, `walls`, `floor`, `roof`; bottom layer first; skips solid nodes; reports `placed`, `remaining`, `short_by`, failures, and cells it could not fill because the avatar stands there. |
| `dig_region` | Digs the selected cells of a cuboid, top layer first, nearest first, collecting drops; stops for low health, hostiles or the deadline. |

Both region tools are jobs and cap a region at 600 nodes.

## Name

The server announces itself as `luantimcp`; opencode therefore exposes its tools as `luantimcp_<tool>`. The autoplayer rewrites
the `luantibot_` prefix in its prompts to match (see `McpBackend`).

## Signs

`read_signs` (`radius` 1 to 10, default 10) lists the signs and other text labels around the avatar, nearest first, with
position, node name, decoded text and distance. It reads the node metadata the server sends with the map blocks: Mineclonia
keeps a sign's text in the `utext` field as a serialized Lua table of code points (`return {72,105,...}`), which is decoded
back into text. Signs can be read only while their map block is loaded (a few dozen nodes around the avatar). Writing signs
is not implemented yet (it needs the sign's edit formspec answered with `NodeMetaFields`).

## dig_forward

`dig_forward direction=N|S|E|W length=16 torch_every=16`: digs a straight tunnel, 2 high and 1 wide, at the level of the feet
(N is +z, E is +x), walking into it. It stops, with a `stopped_reason`, at a cavity (both cells already open), liquid ahead or
above, a missing floor, a hazard beside the cell, a hostile mob, low health or the timeout. The result lists the ores seen in the
walls (`ores`: node and position), the `collected` drops, and the torches hung on the right wall (relative to the digging
direction) every `torch_every` nodes (0 disables; needs torches in the inventory). It runs as a background job like `dig_region`.

`dig_forward` is rejected (`NO_SUCH_TARGET`) unless a node in the `pickaxey` group (stone, ores, ...) lies within the first 3 nodes
ahead at foot or head level: air, liquids, wood and dirt do not count.

## scan_region

`scan_region x1 y1 z1 x2 y2 z2 [ignore=[...]]` dumps a cuboid (at most 32 per side, 8000 nodes, map loaded) as a blueprint: a
`legend` of lines `<char> <material id> <orientation>` (one character per material and facing; orientation is the facing part
of param2 for facedir, wallmounted and 4dir nodes, 0 otherwise) and `slices` from the lowest y up. In a slice the first row is
the northernmost z and the first column the westernmost x. Air and anything whose name contains an `ignore` part is `.`;
`?` marks nodes not loaded yet. The caller chooses the corners so the box holds the structure and little ground.

## notes

`notes action=append text=<one line, at most 200 characters>` appends `- <text>` to `agents/<player>/notes.md` below the working
directory of the MCP server; `notes action=tail count=15` returns the last notes (at most 200), oldest first. `<player>` is
`LUANTI_USER` without its trailing account number (`Mcp-haiku-3` -> `Mcp-haiku`), so a replacement account keeps the notes.

## column_below

`column_below height=4 [item]` builds a one-wide column under the avatar: jump, place a block where the feet were, repeat `height` times
(1 to 32). Without `item` it takes the cheapest block it carries (cobblestone, dirt, deepslate, netherrack, ... never sand or gravel,
which fall) and fails with `short_by` when there are fewer than `height`; the chosen stack is moved into the hotbar first. The
result gives `base`, `top` and `column_cells` (a box for `dig_region`) so the column can be dug away from the top afterwards.
`ThreatResponse`'s `build_column` strategy uses the same code.

A column combined with ladders placed up its side is a reusable way up (to a roof, ledge or lookout); it should be removed when no longer in use.

`column_below` checks the room overhead: the lowest walkable node (solid, or a closed trapdoor) within `height + 3` above the feet is the ceiling,
and the top of the column must stay 2 below it (`max_height = ceiling_y - feet_y - 2`). If the height does not fit the call fails with
`ceiling_y` and `max_height`; dig the blocks above away (or open the trapdoor) and build the next column.

## wait

A second `wait` in a row fails with `INVALID_ARGUMENT` ("wait refused ...") and a list of things to do instead. Observation calls (`status`, `chat_read`, `inventory`, `map`, `notes`, ...) do not reset the streak; any other tool call does.

## goto and doors

The route planner treats doors and fence gates (node groups `door`, `fence_gate`) as passable, at a small extra cost, and lists them in the path
data. `goto` cannot see whether a door is open (that is node metadata), so when it gets stuck beside a door of its route it toggles that
door once or twice with an interaction and walks on. A successful result carries `route_doors` (the door nodes on the last route) and
`doors_toggled` (the ones it interacted with).
