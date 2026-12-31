# open_crafting_table

Called as `luantibot_open_crafting_table`.

Open a crafting table at the given node position.

## Arguments

- `x` (integer; required): Node coordinate, east-west.
- `y` (integer; required): Node coordinate, vertical.
- `z` (integer; required): Node coordinate, north-south.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
