# mine_to_depth

Called as `luantibot_mine_to_depth`.

Safely mine downward until reaching the requested y node level.

## Arguments

- `target_y` (integer; required): Target vertical node coordinate.
- `timeout` (number; default 900.0): Action deadline in seconds.
- `torches` (boolean; default true): Place torches while descending.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
