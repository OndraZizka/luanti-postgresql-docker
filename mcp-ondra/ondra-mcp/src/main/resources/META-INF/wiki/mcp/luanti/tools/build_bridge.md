# build_bridge

Called as `luantibot_build_bridge`.

Cross a gap at the level of your feet: sneaks (you cannot fall off the edge), places a block ahead next to the one you stand on, steps onto it, and repeats until `x`,`z` (x first, then z; at most 32 nodes). Use it when a column out of a pit leaves you too far from the surface to jump, or when any gap is in your way. Stand at the edge first, on a solid block at the height you want to cross at (`area_heightmap` shows the gap). It needs enough blocks (cobblestone, dirt, ...); otherwise the error gives `short_by`. It stops at anything solid in the route: dig that away first. The bridge stays, so you can walk back over it.

## Arguments

- `x` (integer, required): Target x.
- `z` (integer, required): Target z.
- `item` (string): Optional block to use; default the cheapest you have.
- `wait` (number): Seconds this call may block; default is 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }` with `blocks_placed`, `from` and `now_at`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
