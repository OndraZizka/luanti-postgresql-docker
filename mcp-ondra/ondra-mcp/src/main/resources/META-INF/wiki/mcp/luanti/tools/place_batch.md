# place_batch

Called as `luantibot_place_batch`.

Place the requested item at 2 to 48 scattered target cells in build order. For a wall, floor, roof or any rectangular run use fill_region instead (one call, any size, support-aware order).

## Arguments

- `positions` (array; required): Two to 48 [x, y, z] node positions, in build order.
- `item` (string; required): Item name to place at each cell.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
