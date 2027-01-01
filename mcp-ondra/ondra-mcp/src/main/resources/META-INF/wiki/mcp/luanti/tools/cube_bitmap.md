# cube_bitmap

Called as `luantibot_cube_bitmap`.

The solidity of the cube around you as a compact bitmap, for planning routes, holes, walls and caves without many `map` calls. Viewed from above, every x/z column is one number written in base 62 with the digits `0-9a-zA-Z`; its bit k is 1 when the node at `y_min + k` cannot be passed through (solid, a closed door, a fence) and 0 for air, water, plants and other passable nodes. Bit 0 is the lowest node. Unloaded nodes count as 1 (see `unknown_fraction`).

## Arguments

- `diameter` (integer; default 15): Cube edge in nodes, odd, 1 to 49 (an even number is raised by one). Your feet are at the centre.
- `wait` (number): Seconds this call may block.

## Result

`rows` is a list of strings: `rows[i]` is z = `z_min` + i, and in it cell j (`cell_width` characters) is x = `x_min` + j. Also `diameter`, `cell_width`, `x_min`, `y_min`, `z_min`, `centre`, `unknown_fraction` and a `legend`.

Decoding a cell: read its `cell_width` characters as a base-62 number (0-9 are 0-9, a-z are 10-35, A-Z are 36-61); bit k of that number says whether the node at `y_min + k` is blocked. A cell with value 0 is free over its whole height; a column that is solid from the floor up to your head has the bits of your feet and head cells set.
