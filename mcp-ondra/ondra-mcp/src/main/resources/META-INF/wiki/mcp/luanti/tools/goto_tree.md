# goto_tree

Called as `luantibot_goto_tree`.

Walk to the ground beside the nearest reachable tree (up to 3 trunks are tried) and report the trunk. Only the walking; cut it with `chop_tree`, which you queue right after (`batch`). Trees within 70 nodes of (0, 0) are mostly protected: prefer groves further out.

## Arguments

- `radius` (integer; default 40): Search radius in nodes, 2 to 64.
- `timeout` (number; default 60.0): Deadline in seconds for the walk (5 to 120).
- `wait` (number): Seconds this call may block; default is 60.
- `async` (boolean; default false): Return a job id immediately instead of waiting.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
