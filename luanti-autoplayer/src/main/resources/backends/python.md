## MCP tool guide (backend: python luantibot)

This backend exposes the 21 `luantibot_*` tools. Game actions map to tools like this:

| Game action | Tool call |
|-------------|-----------|
| Build the shelter ring | plan the coordinates, then `luantibot_place_batch` (2-48 positions) |
| Gather blocks | `luantibot_dig_batch` (2-4 targets) or `luantibot_dig` |
| Climb or descend | `luantibot_goto`, `luantibot_mine_to_depth` |
| Fight | `luantibot_defend` |
| Craft | `luantibot_craft`, 3x3 recipes after `luantibot_open_crafting_table` |
| Observe | `luantibot_status`, `luantibot_inventory`, `luantibot_entities`, `luantibot_find_blocks`, `luantibot_node_at` |

There is no armor, eating, container, map-view or reflex support: do not plan around them.
