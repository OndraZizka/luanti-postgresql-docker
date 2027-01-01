# Proper house: oak cabin, 7x7, with windows and a door
Purpose: a proper starter house (7x7 outside, 5x5 inside, walls 3 high, flat roof) with log corner posts, a cobblestone floor, a door and glass windows.

Adapted from the common 7x7 starter-cabin plans (for example mcseedmaps.com "Easy Starter Cabin", games.gg "Starter House 7x7", 9minecraft "How to Build Minecraft House"); the blocks are the Mineclonia ones. A 4x4 or 5x5 room is an emergency shelter; this is the house.

Origin (X, Y, Z): south-west corner. Y is the first node ABOVE the ground surface. Footprint x X..X+6, z Z..Z+6; interior x X+1..X+5, z Z+1..Z+5 (5x5). Door: south wall at x X+3, z Z, two nodes high (Y and Y+1). Windows: at height Y+1, one in the middle of the east, west and north walls (x X+6 / X / X+3, z Z+3 / Z+3 / Z+6) and one on each side of the door (x X+1 and X+5, z Z).

Top view (W wall, L log post, D door, G window glass, . interior):
```
z+6  L W W G W W L
z+5  W . . . . . W
z+4  W . . . . . W
z+3  G . . . . . G
z+2  W . . . . . W
z+1  W . . . . . W
z    L G W D W G L
     x x+1 x+2 x+3 x+4 x+5 x+6
```

Material (about 145 blocks): planks 40 walls + 49 roof (or cobblestone for the walls), 12 logs for the four posts (3 each), 25 cobblestone or planks for the floor (optional), 6 glass, 1 door (6 planks), 4 torches. 26 logs cover all planks. Count it first and gather it in one trip.

Glass: put sand in a furnace (`luantibot_smelt` `mcl_core:sand`) with wood or coal as fuel; every sand gives one `mcl_core:glass`. If you have no glass yet, leave the window holes open or fill them with planks and swap later.

Build:
1. `luantibot_find_flat_patch` width 7, depth 7, height 5.
2. Floor (optional): `luantibot_fill_region` x1=X, y1=Y-1, z1=Z, x2=X+6, y2=Y-1, z2=Z+6, mode `solid`, item cobblestone.
3. Walls: `luantibot_fill_region` x1=X, y1=Y, z1=Z, x2=X+6, y2=Y+2, z2=Z+6, mode `walls`, item planks.
4. Corner posts: four `luantibot_fill_region` calls of one column each, x/z = the corners, y Y..Y+2, item an oak log.
5. Roof: `luantibot_fill_region` x1=X, y1=Y+3, z1=Z, x2=X+6, y2=Y+3, z2=Z+6, mode `solid`, planks.
6. Openings: `luantibot_dig_region` the door column (X+3, Y..Y+1, Z) and each window node (height Y+1).
7. Door: `luantibot_place` `mcl_doors:door_oak` into the doorway at (X+3, Y, Z), standing outside. Open and close it with `luantibot_interact`; never seal the doorway with blocks.
8. Windows: `luantibot_place` `mcl_core:glass` into each window hole, from inside.
9. Light and furniture: torches on the inside walls and one beside the door outside, a bed (3 wool + 3 planks), a crafting table and a furnace inside. Torches on the roof stop mobs from spawning on it.

Do not build on top of or beside another player's structure, and not within 100 nodes of the spawn.
