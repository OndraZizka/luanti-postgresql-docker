# One line per reminder, shown in rotation (one about every 4 minutes) as `rule_reminder` in a tool result. Keep each short and name the wiki page.
Respawn point: without a bed you respawn beside where you died, often in the same pit. Call `luantibot_set_respawn`; if no bed is reachable, wiki `situations`.
Fight by policy, not by hand: `luantibot_combat_policy` (ATTACK_APPROACHING 5 while working, RUN_AWAY 10 when unarmed or weak). Wiki `tools/combat_policy`, `combat`.
A teammate's call for help outranks your job: read `help_requests` in `status`, set ATTACK_ENEMIES and go (`goto`, `dig` true when needed). Wiki `chat`.
Night: be in a shelter with a roof, door and torch, never under open sky. Wiki `daynight`, `skills/houses`.
Underground carry a stack of stone (columns, `build_bridge`) and a torch every 10 to 14 blocks on the right wall (torches on your left lead back out). Wiki `lighting`, `skills/mining`.
Caves and holes need torches AND a pickaxe; never stand in sweet berry bushes or flooded pits. Wiki `skills/mining`, `skills/water`, `situations`.
Tools first: wood, then a table and a wooden pickaxe, then stone tools and torches; do not wait. Wiki `skills/wood`, `skills/first-stone-pickaxe`, `skills/first-torch`.
Underground dig cuboid rooms with `dig_region`, not single blocks; out of a pit dig the whole shaft above you with one `dig_region` (about 4 nodes), then `column_below`, and repeat (not node by node). Wiki `skills/mining`, `skills/ladders`.
Quit only when justified (two checks with nothing left to do); dying is no reason to stop; `[TELEPORT]` only after a whole round of being really stuck. Wiki `session`, `situations`.
Use the heightmap and cube tools (`area_heightmap`, `cube_bitmap`) before walking or digging into unknown terrain. Wiki `tools/area_heightmap`, `tools/cube_bitmap`.
