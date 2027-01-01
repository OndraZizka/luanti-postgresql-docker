# Dug-out room in solid stone, 3x3x2
Purpose: no-building shelter dug into a stone hillside or cliff face; needs only a pickaxe and gives walls, roof and floor for free.

Origin (X, Y, Z): the first stone node you dig, in the face of the hill, at the height of your feet. This layout digs east (+x); mirror the x offsets for other directions. Size: entrance corridor 3 long, room 3 wide, 3 deep, 2 high.

Top view (. dug, S stone around it):
```
z+1   S S S . . .
z     E . . . . . <- entrance at x=X, corridor x X..X+2, room x X+3..X+5
z-1   S S S . . .
      x x+1 x+2 x+3 x+4 x+5
```

Build:
1. Choose a spot where the face is natural stone at least 8 nodes deep and 4 high. Check with `luantibot_look_around` or `luantibot_find_blocks` that no cave, water, lava, gravel or sand is behind it, and that it is not a player's build.
2. Corridor: `luantibot_dig_region` x1=X, y1=Y, z1=Z, x2=X+2, y2=Y+1, z2=Z (mode `solid`).
3. Room: `luantibot_dig_region` x1=X+3, y1=Y, z1=Z-1, x2=X+5, y2=Y+1, z2=Z+1 (mode `solid`).
4. Torch: place one at (X+5, Y+1, Z) against the back wall (needs a torch, see crafting).
5. Door: craft `mcl_doors:door_oak` (6 planks make 3) and `luantibot_place` it into the entrance at (X+2, Y, Z), standing outside. Never seal the entrance with blocks; open and close the door with `luantibot_interact`.

Notes: the digging stops by itself at hazards or hostiles; if it opens into a cave, stop and fill that opening with cobblestone. Keep the dug cobblestone; it is useful material. Never dig straight up or down from the room.
