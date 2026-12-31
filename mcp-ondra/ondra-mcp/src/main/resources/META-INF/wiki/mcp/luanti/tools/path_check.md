# path_check

Called as `luantibot_path_check`.

Check whether a target can be reached without moving the avatar.

## Arguments

- `x` (integer; required): Target node coordinate, east-west.
- `y` (integer; required): Target node coordinate, vertical.
- `z` (integer; required): Target node coordinate, north-south.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
