# select_slot

Called as `luantibot_select_slot`.

Select a 0-based inventory slot and report its item.

## Arguments

- `slot` (integer; required): 0-based inventory slot index.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
