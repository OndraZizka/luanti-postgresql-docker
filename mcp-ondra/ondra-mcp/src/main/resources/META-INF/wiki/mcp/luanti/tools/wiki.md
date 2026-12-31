# wiki

Called as `luantibot_wiki`.

Reads bundled guide pages. Tool descriptions are kept brief; the full documentation of every tool is a wiki page.

Page ids:
- a topic, for example `shelter`, `crafting`, `mining`, `combat` (listed when you call `wiki` without `pages`)
- `blueprints/<id>`, a building plan, for example `blueprints/house-roofed-5x5`
- `tools/<tool>`, the full documentation of one tool, for example `tools/fill_region` (the long form `mcp/luanti/tools/<tool>` also works)
- `mineclonia/recipes/<item-id>` (or `recipes/<item-id>`), one recipe page, for example `recipes/mcl_tools:pick_wood`; a `:` may be written as `_`

Recipes: `mineclonia/recipes/index` lists the 40 key recipes as `<item id>: <description>`. Every recipe page starts with a header giving, for each way to make the item, how many it produces, the station (none = the 2x2 hand grid, crafting_table, furnace) and the materials with counts (`group:wood*3` means any three items of the group wood). `mineclonia/recipes/all` lists every known recipe, one line each, as `item xCOUNT [station] materials*count`. `mineclonia/recipes/craftable` lists only the recipes the carried items can pay for now; it checks materials, not whether a crafting table or furnace is nearby. Use `filter` and `limit` to narrow these two lists.

You can request several pages across all areas in one call, up to 12. Ids are not case sensitive. Unknown ids are returned in `missing`; if none exist the call fails and says how to list the pages.

## Arguments

- `pages` (array of strings): page ids to read, for example `["shelter", "blueprints/house-roofed-5x5", "tools/fill_region", "recipes/mcl_core:stick"]`. A single string with ids separated by commas also works. Omit it to list the topics, the blueprints, the tool names and the recipe pages.
- `filter` (string): for `mineclonia/recipes/all` and `mineclonia/recipes/craftable`, keep only item ids containing this text, for example `pick` or `stairs`.
- `limit` (integer; default 60): most recipe lines to return from those two lists, 1 to 300. The page reports the total and whether it was cut.

## Result

Returns `{ ok, reason, detail, state, pages: [{ id, text }], missing }`. The two recipe lists also carry `count` and `truncated`. Without `pages` it returns `topics`, `blueprints`, `tools` and `recipes` entries instead.
