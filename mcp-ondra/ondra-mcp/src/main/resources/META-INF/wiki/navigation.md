# Navigation

Orient with `luantibot_status` (position, health, nearby players and hostiles) and `luantibot_look_around`, `luantibot_map` or `luantibot_find_blocks` instead of many single `luantibot_node_at` probes. Note the shelter coordinates as your base.

`luantibot_goto` returns `arrived` and remaining distance. If it fails: read the returned position and status, then try a nearer waypoint or another direction; never repeat the same call unchanged. UNREACHABLE or BLOCKED_START often means you are walled in: look at the map, dig the two blocks of one wall column with `luantibot_dig_batch` and walk out.

Underground without a shelter nearby: get out first. To climb one step from (x,y,z) toward (dx,dz): keep the landing floor (x+dx,y,z+dz) solid, clear only (x+dx,y+1,z+dz) and (x+dx,y+2,z+dz) if solid, check headroom (x,y+2,z), then try the waypoint (x+dx,y+1,z+dz) once. Never dig the floor you stand on or dig straight up blindly.

Avoid cliffs, deep water, lava and dark holes you cannot assess. Stay out of player-built structures. Doors: open and close them with `luantibot_interact` on the door node; `goto` also routes through doors. Other players' doors are theirs: do not take them out.
