# Descending staircase mine
Purpose: safe way down into stone to mine cobblestone and coal that you can always walk back up.

Origin (X, Y, Z): the first feet node of the stair, ideally just inside or next to your shelter. Direction east (+x) here; mirror for others. Step i (i = 0, 1, 2 ...) has its feet node at (X+i, Y-i, Z).

Side view:
```
y     F . . .        F = feet node of a step, H = head node
y-1   # F . .
y-2   # # F .        # solid floor/steps stay in place
y-3   # # # F
      x x+1 x+2 x+3
```

For each step i: the nodes (X+i, Y-i, Z) and (X+i, Y-i+1, Z) must be empty, plus (X+i, Y-i+2, Z) so you can walk in; the node below the feet (X+i, Y-i-1, Z) must stay solid.

Build, easiest first:
1. `luantibot_mine_to_depth` with a short timeout (20-30 s) and a small depth; read `reached`, position and health, then check the return route.
2. Or by hand, per step: `luantibot_dig_region` x1=X+i, y1=Y-i, z1=Z, x2=X+i, y2=Y-i+2, z2=Z, then `luantibot_goto` onto (X+i, Y-i, Z).
3. For a flat tunnel at one level use `luantibot_dig_forward` (direction, length, torch_every).
4. Every 8 or so steps place a torch on a side wall, not on the floor or in the route.

Rules: never dig the node below your feet, never dig straight down or up, do not dig toward lava, water or a cave you cannot see into, and always remember the stair direction so you can retrace it. Under 8 HP retreat up the stair.
