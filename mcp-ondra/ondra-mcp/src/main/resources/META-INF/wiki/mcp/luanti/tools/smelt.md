# smelt

Called as `luantibot_smelt`.

Smelt an item in the furnace-like node at the supplied position.

## Arguments

- `x` (integer; required): Furnace node coordinate, east-west.
- `y` (integer; required): Furnace node coordinate, vertical.
- `z` (integer; required): Furnace node coordinate, north-south.
- `item` (string; required): Input item name.
- `fuel` (string; required): Fuel item name.
- `count` (integer; default 1): Number of items to smelt.
- `timeout` (number; default 180.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
