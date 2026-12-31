# eat

Called as `luantibot_eat`.

Eat the specified food item or a suitable carried food.

## Arguments

- `item` (string): Optional food item name.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
