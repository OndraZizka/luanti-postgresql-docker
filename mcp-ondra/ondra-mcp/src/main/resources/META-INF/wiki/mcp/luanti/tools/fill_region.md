# fill_region

Called as `luantibot_fill_region`.

Place blocks into a cuboid between two opposite corners (inclusive), bottom layer first, skipping nodes that are already solid. Modes: solid (the whole box), hollow (shell: walls, floor and roof), walls (four sides only), floor (lowest layer), roof (top layer). Needs the blocks in the inventory; returns placed, remaining and short_by.

## Arguments

- `x1` (integer; required): First corner, east-west.
- `y1` (integer; required): First corner, vertical.
- `z1` (integer; required): First corner, north-south.
- `x2` (integer; required): Opposite corner, east-west.
- `y2` (integer; required): Opposite corner, vertical.
- `z2` (integer; required): Opposite corner, north-south.
- `mode` (string; default "walls"): solid, hollow, walls, floor or roof. Solid nodes already in the box are kept and only the rest is filled around them. `replace_type` fills the whole box and first digs away solid nodes of other types than the block (the result reports `replaced_other_types`).
- `item` (string): Block item; default is the most plentiful carried block.
- `timeout` (number; default 120.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
