# look_around

Called as `luantibot_look_around`.

Summarize nearby useful nodes, visible entities, light, and biome hints.

## Arguments

- `radius` (integer; default 16): Observation radius in nodes.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
