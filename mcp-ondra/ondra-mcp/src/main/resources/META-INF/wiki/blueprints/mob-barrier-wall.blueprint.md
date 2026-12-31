# Two-high barrier wall
Purpose: quick straight wall to break line of sight to skeletons or to split up a zombie group so you fight one mob at a time.

Origin (X, Y, Z): the node left of where you want the wall, on the ground side facing the mobs (Y is the first node above ground). This layout runs along x for 5 nodes; swap x and z for a north-south wall.

Front view (# block):
```
y+1   # # # # #
y     # # # # #
      x x+1 x+2 x+3 x+4
```

Build:
1. Stand 1-2 nodes behind the line, on the side away from the mobs.
2. `luantibot_fill_region` x1=X, y1=Y, z1=Z, x2=X+4, y2=Y+1, z2=Z, mode `solid` (10 blocks of dirt or cobblestone).
3. For the one-at-a-time fight, skip the middle column (x X+2): leave a one-wide gap, stand directly behind it and use `luantibot_defend`; mobs can only come through one at a time.
4. After the fight dig the wall back out with `luantibot_dig_region` if it is in the way; it is only a temporary tool.

Notes: use full opaque blocks (dirt, cobblestone), not glass or leaves. A wall does not stop mobs from walking around its ends, so place it against a cliff, water or your shelter when you can. It does not help against creepers: keep away from them.
