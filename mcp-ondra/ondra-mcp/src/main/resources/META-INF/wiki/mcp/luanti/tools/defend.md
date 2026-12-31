# defend

Called as `luantibot_defend`.

Fight nearby hostiles and report kills and remaining threats.

## Arguments

- `radius` (number; default 8.0): Hostile search radius in nodes.
- `timeout` (number; default 60.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
