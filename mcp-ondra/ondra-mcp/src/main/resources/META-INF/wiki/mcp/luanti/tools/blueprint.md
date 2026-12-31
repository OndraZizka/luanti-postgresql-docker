# blueprint

Called as `luantibot_blueprint`.

Lists building plans, or returns one plan by id. Each plan gives origin-relative node offsets, a diagram, the materials needed and the exact tool calls (`find_flat_patch`, `fill_region`, `dig_region`, ...) to build it. Plans: house, open-top shelter ring, dug-out room in stone, staircase mine, barrier wall.

The same pages can be read with `luantibot_wiki` as `blueprints/<id>`, together with other pages in one call.

## Arguments

- `id` (string): blueprint id from the list, for example `house-roofed-5x5`. Omit it to list ids with a one-line purpose each.

## Result

Returns `{ ok, reason, detail, state }` plus `blueprints` (the list) or `id` and `text`. An unknown id fails with `NO_SUCH_TARGET` and the valid ids.
