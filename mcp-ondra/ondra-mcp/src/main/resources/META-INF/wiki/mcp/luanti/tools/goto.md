# goto

Called as `luantibot_goto`.

Walk to the integer node coordinates and report arrival and remaining distance.

## Arguments

- `x` (integer; required): Target node coordinate, east-west.
- `y` (integer; required): Target node coordinate, vertical.
- `z` (integer; required): Target node coordinate, north-south.
- `tolerance` (number; default 1.0): Arrival tolerance in nodes.
- `timeout` (number; default 180.0): Action deadline in seconds.
- `preempt` (boolean): Cancel the current movement job before starting.
- `dig` (boolean): When no walkable route exists, tunnel through diggable blocks (slow; never through protected builds).
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
