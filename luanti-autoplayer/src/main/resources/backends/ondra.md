## MCP tool guide (backend: ondra Kotlin MCP)

This backend exposes the same `luantibot_*` tools plus extra ones. Game actions map to tools like this:

| Game action | Tool call |
|-------------|-----------|
| Build the shelter ring | `luantibot_build_shelter` (one call; picks a flat site, gathers dirt, places the ring) |
| Gather blocks | `luantibot_dig_batch` (results include `collected`) or `luantibot_dig` |
| Put on armor | `luantibot_equip_armor` |
| Eat | `luantibot_eat` |
| Climb or descend | `luantibot_goto` (add `dig: true` to tunnel when no walkable route exists), `luantibot_mine_to_depth` |
| Fight | `luantibot_defend`, `luantibot_attack`; the MCP also fights or flees by itself between your turns (see `reflex_log` in `luantibot_status`) |
| Craft and smelt | `luantibot_recipes` (what can I make), `luantibot_craft`, `luantibot_smelt`, `luantibot_container` |
| Observe | `luantibot_status`, `luantibot_look_around`, `luantibot_map` (top view per level), `luantibot_find_blocks`, `luantibot_entities` |

Long actions return `{ok: null, job: ...}` when they outlive the wait: poll with `luantibot_job_status`.
Right after connecting, call `luantibot_equip_armor` and `luantibot_build_shelter`.
If `luantibot_build_shelter` finds no site or `luantibot_goto` says UNREACHABLE (you are in a pocket or underground), call
`luantibot_goto` with `dig: true` towards open ground (a point 15-25 nodes away on the surface), then build there. Do not
hand-dig staircases for this.
`luantibot_build_shelter` makes the surface-wall design (roofless ring). When you have spare blocks, close the top with
`luantibot_place_batch`, and add torches with `luantibot_place`. Alternatively dig a proper cave with a one-block entrance
and torches, as described in the shelter strategy.
