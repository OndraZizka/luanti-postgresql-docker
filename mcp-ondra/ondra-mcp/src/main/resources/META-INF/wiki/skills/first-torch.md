# Your first torch

A torch needs **one coal lump above one stick** (2x2 grid, makes 4 torches). Without light, monsters spawn around you and you cannot see a cave. So get the first coal before you go anywhere dark.

1. **Wood first** (page `skills/wood`): a wooden pickaxe and at least 2 sticks. Coal ore (`mcl_core:stone_with_coal`) drops coal only when dug with a pickaxe, and a wooden one is enough.
2. **Mine right under the dirt at the beginning.** Coal shows up in the first layers of stone right under the grass and dirt, in hill sides, cliff faces, river banks and ravines, so you do not need a cave. Pick a hillside 100 or more nodes from the spawn (near it the ground is protected and digs drop nothing) and dig a horizontal tunnel one node under the dirt, two high, into the stone: `luantibot_dig_forward` (or `luantibot_dig_region`). Look at the walls after every few nodes (`luantibot_map`, or `luantibot_find_blocks` with `mcl_core:stone_with_coal`, radius 30). A tunnel just under the surface stays close to daylight, so you can walk out in seconds.
3. **Dig the coal** (`luantibot_dig`), take 4 to 8 lumps, and craft `mcl_torches:torch` (`luantibot_craft`, item `mcl_torches:torch`, times 1 to 2). Wield a torch or place one (`luantibot_place`) on the tunnel wall every 4 to 6 nodes.
4. **No coal within reach? Charcoal works too:** a furnace (8 cobblestone, see `skills/first-stone-pickaxe`) burning a log gives `mcl_core:charcoal_lump`, which crafts torches the same way.
5. Keep at least 8 torches before you go deeper than a few nodes below the surface, and read `skills/mining`.
