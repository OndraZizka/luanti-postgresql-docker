# entities

Called as `luantibot_entities`.

Observe nearby entities (players, mobs, dropped items), nearest first, with optional range and kind filters. It can also react automatically when a hostile mob comes close.

## Reacting to hostile mobs (`on_threat`)

Give `on_threat` a list of strategies. If at least one hostile mob is within `trigger_distance`, the MCP performs the FIRST strategy in your list that is possible right now (weapon, blocks, soil and space all permitting) and reports it in `reaction`. Put the strategy you prefer first. If a strategy turns out to be impossible, or starts and fails, the next one is tried. The entity list in the result is read after the reaction.

Strategies:
- `hit_if_weapon_then_run`: wields the best weapon (sword or axe), hits the mob a few times and runs a couple of blocks away. Without a weapon it hits only when exactly one weak mob (zombie, spider, skeleton) is near and health is above 7; with several mobs, a creeper or low health it runs far away instead. Always possible.
- `run_away`: sprints away from all nearby hostile mobs for about five seconds. Always possible.
- `call_for_help`: writes one chat message asking for help, with a mob name and your coordinates. Needs a player within 40 nodes and at most one call per 20 s. It does not move you, so list it last or follow it with another call.
- `build_wall`: puts a two-high wall (five wide, or three with few blocks) two nodes away on the mob's side, using the `fill_region` logic and any placeable block you carry. Needs at least 6 blocks and the mob at least 2.5 nodes away.
- `dig_and_hide`: digs a 1x1 pit three deep by hand, drops into it and covers the opening with a block (the dug dirt is enough). Needs three nodes of hand-diggable soil under your feet, a solid floor below that, solid pit walls (no water, lava or cave) and the mob at least 3 nodes away. Afterwards you can tunnel sideways, for example with `dig_forward`.
- `build_column`: jumps and places a block under your feet six times, ending on top of a one-wide column six high. Needs 6 placeable blocks, solid ground and eight free nodes above you. Zombies cannot climb it; skeletons can still shoot and spiders can climb.

Strategy names also accept hyphens or spaces (`hit-if-weapon-then-run`, `call for help`).

`watch_seconds` keeps the same order armed for that many seconds (at most 600) as a reflex: while you are busy thinking, the MCP applies it whenever a hostile mob comes within `trigger_distance`, at most every four seconds, and records what it did in `reflex_log` (see `status`). While armed it replaces the default melee reflex. It cannot interrupt another running action: strategies that need the body wait for it to be free.

The `reaction` object has `threat` (false when no hostile mob is close, and then nothing is done), `mobs`, `strategy` (the one performed), `result` (what it did), `skipped` (each strategy that was impossible or failed, with the reason) and `watching`. When no listed strategy could be used, `reaction.ok` is false and `detail` says why.

## Arguments

- `radius` (number; default 24.0): Observation radius in nodes.
- `kind` (string (mob, item, player)): Optional kind filter: mob, item, or player.
- `hostile` (boolean): Optional hostile-only filter.
- `on_threat` (array of strategy names): hit_if_weapon_then_run, run_away, call_for_help, build_wall, dig_and_hide, build_column. Tried in order; the first possible one is performed.
- `trigger_distance` (number; default 6, at most 32): Distance in nodes at which a hostile mob triggers `on_threat`.
- `watch_seconds` (number; default 0, at most 600): Keep applying `on_threat` automatically for this many seconds.

## Result

Returns `{ ok, reason, detail, state, count, entities: [...] }` and, when `on_threat` was given, `reaction`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
