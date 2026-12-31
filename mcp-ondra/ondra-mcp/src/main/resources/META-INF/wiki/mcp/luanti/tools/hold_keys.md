# hold_keys

Called as `luantibot_hold_keys`.

Hold a small set of raw control keys for a short, bounded interval.

## Arguments

- `keys` (array; required): Keys: forward, back, left, right, jump, sneak, sprint, dig, place, zoom.
- `seconds` (number; required): Duration in seconds; at most 10.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
