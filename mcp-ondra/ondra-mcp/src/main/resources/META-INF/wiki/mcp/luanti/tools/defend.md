# defend

Called as `luantibot_defend`.

Fight nearby hostiles and report kills and remaining threats.

## Arguments

- `radius` (number; default 8.0): Hostile search radius in nodes.
- `strategies` (array): optional. Fight by these strategies instead of plain attacking, the same names as `entities on_threat`: `hit_if_weapon_then_run`, `run_away`, `call_for_help`, `build_wall`, `dig_and_hide`, `build_column`. While a hostile mob is within `radius`, the first possible strategy is performed, again and again, until no hostile has been near for 3 seconds, you die, none is possible twice in a row, or the timeout passes. Example: `["hit_if_weapon_then_run","build_wall","run_away"]`: hit and step back while armed, wall off and then run when not. The result lists every action (`actions`) and `hostiles_left`.
- `timeout` (number; default 60.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
