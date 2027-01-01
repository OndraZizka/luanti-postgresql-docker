# dig_region

Called as `luantibot_dig_region`.

Dig out a cuboid between two opposite corners (inclusive), top layer first, collecting drops. Modes as for fill_region (solid digs the whole box: a room, a pit, a corridor). Stops for low health, hostiles or the deadline. Keep rooms rectangular: flat floor, straight walls. It never digs by hand: the right tool for each node (pickaxe for stone and ore, shovel for dirt, sand and gravel, axe for wood) is taken from the hotbar or the backpack (moved into the hotbar), and a region that needs a tool you do not carry is refused as a whole (`needs_tools`), nothing dug. A single `dig` still works by hand: for a 2x1 entrance (feet and head cell of a doorway or the first tunnel step) queue the same column twice with `dig_batch` (positions [[x,y,z],[x,y+1,z]]) or two `dig` calls.

## Arguments

- `x1` (integer; required): First corner, east-west.
- `y1` (integer; required): First corner, vertical.
- `z1` (integer; required): First corner, north-south.
- `x2` (integer; required): Opposite corner, east-west.
- `y2` (integer; required): Opposite corner, vertical.
- `z2` (integer; required): Opposite corner, north-south.
- `mode` (string; default "solid"): solid, hollow, walls, floor or roof.
- `timeout` (number; default 180.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
