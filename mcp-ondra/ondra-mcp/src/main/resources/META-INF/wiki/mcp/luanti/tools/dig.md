# dig

Called as `luantibot_dig`.

Dig the node at the supplied position and optionally collect its drops.

## Arguments

- `x` (integer; required): Node coordinate, east-west.
- `y` (integer; required): Node coordinate, vertical.
- `z` (integer; required): Node coordinate, north-south.
- `timeout` (number; default 30.0): Action deadline in seconds.
- `tool` (string): Optional item name to use as the digging tool.
- `collect` (boolean; default true): Wait for the drops to be collected.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
