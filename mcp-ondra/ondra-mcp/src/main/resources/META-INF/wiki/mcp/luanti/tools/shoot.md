# shoot

Called as `luantibot_shoot`.

Fire the selected or named ranged weapon at a visible entity or node position. It needs an entity id or x, y, z.

## Arguments

- `entity` (integer): Target entity id; use this or x, y, z.
- `x` (integer): Target node coordinate, east-west.
- `y` (integer): Target node coordinate, vertical.
- `z` (integer): Target node coordinate, north-south.
- `weapon` (string): Optional weapon item name.
- `charge` (number; default 1.0): Bow charge between 0 and 1.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
