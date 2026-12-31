# look_at

Called as `luantibot_look_at`.

Turn the avatar toward a node or visible entity. It needs either x, y, z or an entity id.

## Arguments

- `x` (integer): Target node coordinate, east-west.
- `y` (integer): Target node coordinate, vertical.
- `z` (integer): Target node coordinate, north-south.
- `entity` (integer): Visible entity id; use this instead of x, y and z.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
