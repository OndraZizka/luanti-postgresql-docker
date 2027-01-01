# area_heightmap

Called as `luantibot_area_heightmap`.

The ground around you seen from above, as a square of characters: one character per x/z column, the height of that column's ground relative to the level you stand at. Use it to see hills, pits, cliffs and flat places at a glance, before walking or building.

## Arguments

- `diameter` (integer; default 25): Square edge in nodes, odd, 1 to 99 (an even number is raised by one). You are at the centre.
- `wait` (number): Seconds this call may block.

## Result

`rows` is a list of strings: `rows[i]` is z = `z_min` + i and character j of it is x = `x_min` + j. Also `diameter`, `standing_y`, `centre`, `unknown_fraction` and a `legend`.

Characters: `0` is the same level as yours; `A`..`Z` are 1..26 nodes higher (A = 1, B = 2, ...); `a`..`z` are 1..26 nodes lower (a = -1, b = -2, ...); larger differences are clamped; `?` is a column that is not loaded or has no ground within 26 nodes.

The height is that of the level you would stand on: the topmost solid node plus one. Trees, leaves and roofs count as ground, so look at the column below a roof with `cube_bitmap`. Water does not count, its floor is shown. A pit next to you shows as a lowercase letter, a wall as an uppercase letter.
