# drop

Called as `luantibot_drop`.

Drop some or all of a carried item into the world.

## Arguments

- `item` (string; required): Item name to drop.
- `count` (integer): Optional item count to drop.
- `all` (boolean; default false): Drop the full matching stack.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
