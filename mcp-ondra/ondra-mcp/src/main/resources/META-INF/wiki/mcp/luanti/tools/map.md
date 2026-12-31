# map

Called as `luantibot_map`.

Return a compact ASCII map slice around the avatar.

## Arguments

- `y` (integer): Optional vertical node coordinate; defaults to feet level.
- `radius` (integer; default 12): Slice radius in nodes, at most 24.
- `view` (string (top, slice_x, slice_z); default "top"): Slice orientation: top, slice_x, or slice_z.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
