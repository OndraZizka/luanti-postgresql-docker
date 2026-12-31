# give

Called as `luantibot_give`.

Give an item to a nearby player and wait for pickup.

## Arguments

- `player` (string; required): Nearby player's name.
- `item` (string; required): Item name to give.
- `count` (integer): Optional item count.
- `timeout` (number; default 60.0): Pickup deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
