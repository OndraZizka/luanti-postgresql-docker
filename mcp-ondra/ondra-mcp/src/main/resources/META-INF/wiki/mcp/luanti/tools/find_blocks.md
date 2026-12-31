# find_blocks

Called as `luantibot_find_blocks`.

Find nearby loaded nodes matching a node name or group.

## Arguments

- `name` (string; required): Node name or group:<name> to search for.
- `radius` (integer; default 32): Search radius in nodes.
- `limit` (integer; default 20): Maximum number of matching positions.
- `nearest_first` (boolean; default true): Sort matching positions nearest first.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
