# craft

Called as `luantibot_craft`.

Craft an item using known recipes and available ingredients.

## Arguments

- `item` (string; required): Output item name.
- `times` (integer; default 1): Number of recipe batches to craft.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
