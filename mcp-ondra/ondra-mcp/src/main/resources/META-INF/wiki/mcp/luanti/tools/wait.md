# wait

Called as `luantibot_wait`.

Wait in place for a short interval, returning early if hurt.

## Arguments

- `seconds` (number; default 10.0): How many seconds to wait, from 1 to 30.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
