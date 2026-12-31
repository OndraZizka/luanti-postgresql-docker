# batch

Called as `luantibot_batch`.

Run up to 50 allowed tool steps sequentially and stop on configured conditions.

## Arguments

- `steps` (array; required): At most 50 {tool, args} steps, in execution order.
- `stop_on` (object): Stop conditions. failure defaults to true; unsupported predicates are reported as ignored.
- `timeout` (number): Overall batch deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
