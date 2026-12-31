# connect

Called as `luantibot_connect`.

Connect this avatar to a Luanti server.

## Arguments

- `host` (string): Server host; defaults to LUANTI_HOST.
- `port` (integer): Server port; defaults to LUANTI_PORT.
- `username` (string): Player name; defaults to LUANTI_USER.
- `password` (string): Server password; defaults to LUANTI_PASSWORD.
- `wait_for_map` (number; default 15.0): Seconds to wait for nearby map data.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
