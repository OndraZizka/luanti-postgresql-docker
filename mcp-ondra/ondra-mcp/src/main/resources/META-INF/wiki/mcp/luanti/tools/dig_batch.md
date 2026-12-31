# dig_batch

Called as `luantibot_dig_batch`.

Dig 2 to 4 node positions in order, continuing after individual failures. To clear a rectangular area (a room, pit, corridor, building plot) use dig_region.

## Arguments

- `positions` (array; required): Two to four [x, y, z] node positions, in order.
- `timeout` (number; default 30.0): Deadline in seconds for each target.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
