# disconnect

Called as `luantibot_disconnect`.

Disconnect the avatar from its current server. When the operator set a minimum session length, an early disconnect is refused: keep playing until it has passed.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
