# place

Called as `luantibot_place`.

Place an item into the requested cell. For walls, floors, roofs or any run of blocks use fill_region instead: one call places the whole cuboid.

## Arguments

- `x` (integer; required): Cell node coordinate, east-west.
- `y` (integer; required): Cell node coordinate, vertical.
- `z` (integer; required): Cell node coordinate, north-south.
- `item` (string; required): Item name to place.
- `against` (string): Optional support node as 'x,y,z'.
- `sneak` (boolean): Sneak while placing against a node.
- `facing` (number): Optional facing yaw in degrees.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
