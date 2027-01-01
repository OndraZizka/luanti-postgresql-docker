# chop_tree

Called as `luantibot_chop_tree`.

Get logs from the tree you stand next to: cut the lowest log of the nearest trunk within `radius` (the whole tree falls on a server with the falling_trees mod) and pick up the drops, in at most 10 seconds. It does not walk: get next to the tree first (`goto_tree`, or `goto`) and queue the two (`batch`). A trunk that floats above the ground is reached with a column of the cheapest blocks you carry (dirt is enough: dig some first). Leaves are not harvested: dig leaves for saplings and plant them.

## Arguments

- `radius` (integer; default 6): Search radius in nodes, 2 to 64; the default 6 is for standing next to the tree.
- `wait` (number): Seconds this call may block; default is 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
