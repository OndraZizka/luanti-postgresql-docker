# interact

Called as `luantibot_interact`.

Right-click a node to open or activate it, and report any opened form or container.

## Arguments

- `x` (integer; required): Node coordinate, east-west.
- `y` (integer; required): Node coordinate, vertical.
- `z` (integer; required): Node coordinate, north-south.
- `sneak` (boolean; default false): Sneak while interacting.
- `item` (string): Optional item to hold while interacting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
