## MCP tool guide (backend: ondra Kotlin MCP)

This backend exposes the shared `luantibot_*` tools plus Ondra-specific
building, batch, crafting, and reflex tools. Prefer a complete action when its
targets and order are clear; this saves model turns and tends to produce
straighter walls, roofs, and excavations.

| Game action | Tool call |
|-------------|-----------|
| Inspect the player and area | `luantibot_status`, `luantibot_look_around`, `luantibot_map`, `luantibot_find_blocks`, `luantibot_entities` |
| Find building ground | `luantibot_find_flat_patch` (flatness cost: nodes to dig out plus fill; 0 = flat) |
| Build walls, floor, roof | `luantibot_fill_region` (modes solid, hollow, walls, floor, roof) |
| Dig a room, pit or corridor | `luantibot_dig_region` (tidy cuboid, top layer first) |
| Gather blocks | `luantibot_dig_batch` (results include `collected`) or `luantibot_dig` |
| Put on armor | `luantibot_equip_armor` |
| Eat | `luantibot_eat` |
| Climb or descend | `luantibot_goto` (add `dig: true` to tunnel when no walkable route exists), `luantibot_mine_to_depth` |
| Fight | `luantibot_defend`, `luantibot_attack`; the MCP also fights or flees by itself between your turns (see `reflex_log` in `luantibot_status`) |
| Craft and smelt | `luantibot_recipes` (what can I make), `luantibot_craft`, `luantibot_smelt`, `luantibot_container` |
| Walls, floor, roof, any rectangular run of blocks | `luantibot_fill_region`: ONE call per wall set or roof, never one placement per block |
| Place a single finishing block (torch, door step, repair) | `luantibot_place` (scattered cells: `luantibot_place_batch`) |
| Read signs and labels around you (radius up to 10) | `luantibot_read_signs` |
| Dump a structure as a blueprint (legend plus slices) to copy it | `luantibot_scan_region` |
| Keep one-line notes between sessions (append, tail) | `luantibot_notes` |
| Pillar up: jump and place blocks under you (pit escape, reach above) | `luantibot_column_below` |
| Get logs from the nearest tree (walks, cuts, collects; floating trunks with a dirt column) | `luantibot_chop_tree` |
| Standing combat orders that act without you (strategies in order, low-health strategies, retreat health) | `luantibot_combat_policy` |
| Set the respawn point (walks to the nearest bed and clicks it) | `luantibot_set_respawn` |
| The ground around you seen from above, as heights relative to you (hills, pits, cliffs; `0`, `A`..`Z` higher, `a`..`z` lower) | `luantibot_area_heightmap` (`diameter` up to 99) |
| The solidity of the cube around you (route, wall and cave planning; decode base 62 per column) | `luantibot_cube_bitmap` (`diameter` up to 49) |
| Shear a sheep, feed or breed an animal (right-click an entity) | `luantibot_use_entity` |
| Find the situation you are in and what to do | `luantibot_wiki` `pages=["situations"]` |
| Dig a straight 2x1 mining tunnel (stops at cavities, reports ores, torches on the right) | `luantibot_dig_forward` |
| Open or close a door | `luantibot_interact` on the door node |

## Build the starter house

After a compact status and area check, reuse a nearby intact house when it is safe. Otherwise:
`luantibot_find_flat_patch` (6×6, height 2) → level with `luantibot_dig_region` / `luantibot_fill_region` if the cost is
above 0 → `luantibot_fill_region` mode `walls` over two layers (40 blocks) → doorway by `luantibot_dig_region` on one wall
column → `luantibot_fill_region` mode `roof` (36 blocks) → torches with `luantibot_place`. A 3×3 or 5×5 works the same.
Read `placed`, `remaining`, `short_by` and `failures`; `short_by` means gather more blocks first.
