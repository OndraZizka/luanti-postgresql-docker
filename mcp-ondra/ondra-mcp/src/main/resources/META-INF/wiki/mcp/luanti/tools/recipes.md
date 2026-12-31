# recipes

Called as `luantibot_recipes`.

Look up known recipes and optionally filter by output, ingredient, or craftability.

## Arguments

- `output` (string): Optional output item name.
- `ingredient` (string): Optional ingredient item name.
- `craftable` (boolean; default false): Only return recipes craftable now.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
