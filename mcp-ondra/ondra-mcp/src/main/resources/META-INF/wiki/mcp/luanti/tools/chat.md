# chat

Called as `luantibot_chat`.

Send one chat message as the avatar.

## Arguments

- `message` (string; required): Text to send in game chat.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
