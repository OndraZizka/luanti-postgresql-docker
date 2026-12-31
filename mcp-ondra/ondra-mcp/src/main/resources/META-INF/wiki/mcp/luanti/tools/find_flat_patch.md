# find_flat_patch

Called as `luantibot_find_flat_patch`.

Rank nearby width x depth patches by flatness: cost is the number of nodes that must change to get a level floor with the given free headroom (solid nodes to dig out plus missing nodes to fill). 0 is perfectly flat. Returns the best non-overlapping patches with their floor and free-volume corners, ready for fill_region and dig_region.

## Arguments

- `width` (integer; default 5): Patch size east-west, 1 to 16.
- `depth` (integer; default 5): Patch size north-south, 1 to 16.
- `height` (integer; default 2): Free headroom above the floor, 1 to 8.
- `radius` (integer; default 16): Search radius in nodes around the avatar (or x, z), 1 to 32.
- `x` (integer): Optional search centre, east-west.
- `y` (integer): Optional level (needs x and z): the patch floor is then at most 2 nodes above or below this y. Omit it to let the floor follow the terrain around you.
- `z` (integer): Optional search centre, north-south.
- `limit` (integer; default 5): How many patches to return.
- `max_cost` (integer): Drop patches that would need more changes than this.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
