# move_item

Called as `luantibot_move_item`.

Move a stack between inventory lists or an open container.

## Arguments

- `from` (object; required): Source inventory list and 0-based index.
- `to` (object; required): Destination inventory list and 0-based index.
- `count` (integer): Optional number of items to move.
- `container` (one of: array / object): Optional container position [x, y, z].

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
