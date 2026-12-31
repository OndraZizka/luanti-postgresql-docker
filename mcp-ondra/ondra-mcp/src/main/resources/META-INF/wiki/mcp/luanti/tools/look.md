# look

Called as `luantibot_look`.

Set the avatar's yaw and pitch directly.

## Arguments

- `yaw` (number; required): Yaw angle in degrees.
- `pitch` (number; required): Pitch angle in degrees.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
