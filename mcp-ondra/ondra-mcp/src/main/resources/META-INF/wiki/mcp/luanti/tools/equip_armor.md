# equip_armor

Called as `luantibot_equip_armor`.

Equip the requested armor item, or the best available piece for each slot.

## Arguments

- `item` (string): Optional armor item name.
- `unequip` (boolean; default false): Remove equipped armor instead of equipping.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
