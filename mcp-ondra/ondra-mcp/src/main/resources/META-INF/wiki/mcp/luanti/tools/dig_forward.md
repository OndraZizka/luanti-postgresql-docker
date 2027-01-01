# dig_forward

Called as `luantibot_dig_forward`.

Dig a straight mining tunnel, 2 nodes high and 1 wide, at the level of your feet, in a compass direction (N is +z, E is +x), walking into it as it goes. Stops by itself at a cavity, liquid, a drop below, a hazard, a hostile mob, low health or the timeout, and says why. Reports the ores seen in the walls and the nodes collected, and hangs a torch on the RIGHT wall (in the direction of digging) every torch_every nodes if you carry torches. Rejected unless something a pickaxe digs (stone, ore) lies within 3 nodes ahead: not air, water, lava, wood or dirt. Use this instead of digging holes by hand to explore underground. It never digs by hand: the right tool for each node (pickaxe for stone and ore, shovel for dirt, sand and gravel, axe for wood) is taken from the hotbar or the backpack (moved into the hotbar), and a region that needs a tool you do not carry is refused as a whole (`needs_tools`), nothing dug. A single `dig` still works by hand: for a 2x1 entrance (feet and head cell of a doorway or the first tunnel step) queue the same column twice with `dig_batch` (positions [[x,y,z],[x,y+1,z]]) or two `dig` calls.

## Arguments

- `direction` (string (N, S, E, W); required, default "N"): Compass direction: N (+z), S (-z), E (+x), W (-x).
- `length` (integer; default 16): How many nodes to dig, 1 to 200.
- `torch_every` (integer; default 12): Hang a torch every this many nodes (0 = none); 10 to 14 is right for tunnels.
- `timeout` (number; default 300.0): Action deadline in seconds.
- `wait` (number): Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
