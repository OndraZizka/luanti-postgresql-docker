# node_at

Called as `luantibot_node_at`.

Inspect one node without moving or changing it.

## Arguments

- `x` (integer; required): Node coordinate, east-west.
- `y` (integer; required): Node coordinate, vertical.
- `z` (integer; required): Node coordinate, north-south.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
