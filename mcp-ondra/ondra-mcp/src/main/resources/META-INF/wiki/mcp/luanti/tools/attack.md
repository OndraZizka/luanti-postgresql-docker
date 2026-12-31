# attack

Called as `luantibot_attack`.

Attack an identified nearby entity until it is gone or the hit limit is reached. It needs an entity id or name.

## Arguments

- `entity` (integer): Target entity id; use this or name.
- `name` (string): Target entity name; use this or entity.
- `hits` (integer; default 20): Maximum number of hits.
- `until` (string (dead, gone)): Stop condition: dead or gone.
- `timeout` (number; default 30.0): Action deadline in seconds.
- `retreat_hp` (integer; default 6): Retreat when health falls below this value.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
