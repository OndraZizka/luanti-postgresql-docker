# Emergency shelter, roofed 5x5, three high
Purpose: an emergency shelter (a small closed room with roof and a door) for the first night; a proper house is at least 6x6, see house-cabin-7x7.

Origin (X, Y, Z): south-west corner. Y is the first node ABOVE the ground surface. Footprint x X..X+4, z Z..Z+4, interior 3x3 and 3 high. Door in the south wall at x X+2, z Z (2 nodes high).

Front view (south wall, z = Z), y up:
```
y+3  # # # # #   roof layer
y+2  # # # # #
y+1  # # . # #   doorway at x+2
y    # # . # #
     x x+1 x+2 x+3 x+4
```

Material: cobblestone or planks, about 16*3 walls + 25 roof = about 73 blocks; dirt works if nothing else. Check inventory first; dig or gather the shortfall before starting.

Build:
1. `luantibot_find_flat_patch` width 5, depth 5, height 4.
2. Walls: `luantibot_fill_region` x1=X, y1=Y, z1=Z, x2=X+4, y2=Y+2, z2=Z+4, mode `walls`.
3. Roof: `luantibot_fill_region` x1=X, y1=Y+3, z1=Z, x2=X+4, y2=Y+3, z2=Z+4, mode `solid` (place it from outside or inside, standing under it; fill goes support-aware).
4. Doorway: `luantibot_dig_region` x1=X+2, y1=Y, z1=Z, x2=X+2, y2=Y+1, z2=Z (digs the 2 wall blocks).
5. Light: craft torches, then `luantibot_place` one at (X+1, Y+1, Z+1) against the wall.
6. Door: craft `mcl_doors:door_oak` (6 planks make 3) and `luantibot_place` it into the doorway at (X+2, Y, Z), standing outside. Never seal the doorway with blocks; open and close the door with `luantibot_interact`.

Do not build on top of or beside another player's structure.
