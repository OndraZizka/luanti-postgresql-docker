# column_below

Called as `luantibot_column_below`.

Build a one-wide column under yourself: jump and place a block where your feet were, `height` times. Uses cheap blocks (cobblestone, dirt, ...) and checks you carry enough, putting them in the hotbar. Refuses a height that would put your head into a ceiling: the top must stay 2 below the lowest solid node above (a closed trapdoor counts), and the error gives `max_height`. Use it to get out of a pit: first dig the shaft above you with one `dig_region` call (from 2 above your feet up as far as you reach, about 4 nodes), then `column_below` into it, and repeat; never dig and jump node by node. Also use it to reach something above (a floating trunk, a ledge) or to get out of reach of mobs. A column that ends too far from the surface to jump: `build_bridge` crosses the gap with sneaking, `area_heightmap` shows the terrain and the gaps around you. The column stays: dig it away with `dig_region` on the `column_cells` of the result when you no longer need it. Combine it with ladders placed up its side for a reusable way up; dig away the blocks above and build the next column when a ceiling stops you.

## Arguments

- `height` (integer; default 4): How many blocks high, 1 to 32.
- `item` (string): Optional block to use; default the cheapest you have (cobblestone, dirt, ...).
- `wait` (number): Seconds this call may block; default is 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
