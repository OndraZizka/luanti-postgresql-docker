# Open-top ring shelter, 5x5, two high
Purpose: fastest starter barrier; a roofless 5x5 wall ring on flat open ground, built in one call.

Origin (X, Y, Z): south-west corner. Y is the first node ABOVE the ground surface. Footprint x X..X+4, z Z..Z+4. Interior 3x3 (x X+1..X+3, z Z+1..Z+3). 16 blocks per layer, 32 total.

Top view (# wall, . free interior):
```
z+4  # # # # #
z+3  # . . . #
z+2  # . . . #
z+1  # . . . #
z    # # # # #
     x x+1 ... x+4
```

Material: dirt (fine), cobblestone (better against creepers). Carry at least 32 blocks.

Build:
1. Pick a flat patch: `luantibot_find_flat_patch` width 5, depth 5, pick cost 0 or the lowest.
2. One call: `luantibot_fill_region` x1=X, y1=Y, z1=Z, x2=X+4, y2=Y+1, z2=Z+4, mode `walls`.
3. Read the result; repair any gaps with one `luantibot_place_batch`.
4. Stand inside the footprint while closing the last side. Never place into your own feet or head node.

Known limits: no roof, so it does not stop a mob that walks around; ranged mobs lose line of sight only behind full opaque blocks.
