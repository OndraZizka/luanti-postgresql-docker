# scan_region

Called as `luantibot_scan_region`.

Dump a structure as text so you can copy it: a legend of lines `<char> <material id> <orientation>` and the slices from the bottom to the top (rows north to south, columns west to east). Choose the corners so the box holds the house and as little ground as you can, and list ground and plants in `ignore` to drop them. At most 32 per side and 8000 nodes; the map must be loaded, so stand within a few nodes of it first.

## Arguments

- `x1`, `y1`, `z1` (integers; required): First corner.
- `x2`, `y2`, `z2` (integers; required): Opposite corner.
- `ignore` (array of strings): Name parts to leave out as air, for example `["dirt", "grass", "stone", "sand", "leaves", "flowers", "water"]`.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
