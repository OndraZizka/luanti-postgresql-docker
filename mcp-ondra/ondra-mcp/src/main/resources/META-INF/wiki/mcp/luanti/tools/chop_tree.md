# chop_tree

Called as `luantibot_chop_tree`.

Get logs: find the nearest trees, walk to the lowest log of a trunk and cut it (the whole tree falls on a server with the falling_trees mod), and collect the drops. A trunk that floats above the ground (a tree in a canopy, on a ledge) is reached with a column of the cheapest blocks you carry; dirt is enough, so dig a few dirt first. It tries up to 5 trunks until logs arrive and reports what it tried. Leaves are not harvested: dig leaves for saplings and plant them (`place` a sapling on dirt or grass). If it finds no tree the map may simply be unexplored there: walk 30 nodes on and call it again, or go to the tree areas in your notes.

## Arguments

- `radius` (integer; default 40): Search radius in nodes, 4 to 64.
- `timeout` (number; default 10.0): Action deadline in seconds, 2 to 10; the call never takes longer than 10 seconds (walking, cutting and picking up the logs).
- `wait` (number): Seconds this call may block; default is 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }` plus `logs_gained`, `logs_now` and `tried` (each trunk tried and what happened). `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged.
