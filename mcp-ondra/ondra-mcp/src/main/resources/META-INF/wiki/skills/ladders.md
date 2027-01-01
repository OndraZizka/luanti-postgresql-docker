# Ladders: craft them early and use them whenever you dig

Read this page (`luantibot_wiki` with `pages=["skills/ladders"]`) before you act in this direction.

**Ladders: craft them early and use them whenever you dig.** A ladder (`mcl_core:ladder`) is 7 sticks in a U shape and gives
3 ladders; 7 sticks are 3.5 planks, so 24 ladders cost only about 28 planks (8 crafts, `luantibot_craft` with `times`).
Craft 24 or more as one of your first goals after wood and the pickaxe, and keep them in the hotbar. They end the worst
trap of digging: being stuck at the bottom of your own hole or shaft.
- **Dig with one straight wall.** When you dig down, up or into a hill, make the shaft or room with one wall kept flat and
  vertical (a clean cuboid, never a ragged hole), and put a ladder on that wall (`luantibot_place` a ladder against the wall
  node, one above the other, as you go down: ladders attach to the face of a solid node).
- **Leave by ladder.** To get out, build the ladder up the straight wall from the floor to the surface and climb it: walk
  into the ladder and hold jump (`luantibot_hold_keys` with `jump` and `forward`, or `luantibot_goto` if it finds the route
  along the ladder). Ladders also climb a cliff or a wall of your house, and let you go back down.
- **`luantibot_column_below` (Kotlin MCP)** builds a one-wide pillar under you: it jumps and places a block, `height` times (1 to 32),
  with the cheapest blocks you carry (cobblestone, dirt, ...). It checks you have enough and puts them in the hotbar, and
  fails with `short_by` if not, so dig a stack of cobblestone first (a stack of 20+ is a good thing to carry anyway). Use it to
  get out of a pit, to reach something above (a floating tree, a roof, a ledge), or to get out of reach of ground mobs. A
  column is a scar on the landscape: when you no longer need it, stand next to it and dig it away from the top (the result
  checks the room above you: the top of the column must stay 2 below the lowest solid node overhead (a closed trapdoor counts),
  and it answers `max_height` when the height does not fit. Under a ceiling, build a column, dig away the blocks above
  (`luantibot_dig_region`), then build the next column on top of it. The result also
  lists `column_cells` for `luantibot_dig_region`), and do not leave columns in front of the spawn. **A column plus a ladder is a
  reusable way up:** build the column next to a wall or a second column, then place ladders up its side (`luantibot_place`,
  against the column), so you and your teammates can climb to the top and come back down at any time (a roof, a ledge, a
  lookout, a floating tree). Such a stair-shaft is worth keeping while it is in use; dig it away when it no longer is.
- **A pit can have a lid.** You may cover the opening of a pit shelter with trapdoors (`mcl_doors:trapdoor_<wood>`, 6 planks
  make 2), and they must be **closed** to be a ceiling that mobs cannot drop through. Open one (`luantibot_interact`) to climb
  out with a ladder or column, and close it behind you.
- **`luantibot_status` shows a `pit` field when you stand in a pit** (walls 2 or more high on all four sides). Then getting out is
  your only job, in this order, and you do not stop until `pit` is gone: (1) dig the lowest wall into a one-wide staircase up
  with `luantibot_dig_region` (bare hands dig dirt and sand; a pickaxe digs stone), moving up one step at a time; (2) if you
  carry blocks (dirt, cobblestone), `luantibot_column_below` up out of it; (3) ladders on the wall. Do not wait, do not ask for
  help first, do not disconnect: a pit is a few nodes of digging.
- **Boxed in a pit or shaft? Never wait there.** Waiting leaves you stuck until the session ends (a bot did exactly that
  with 100 s left). With ladders: stand against a wall, place a ladder on it at head height (`luantibot_place`, against the wall
  node), climb it, place the next one above, and repeat until you are out. With a pickaxe: dig a straight 2x1 tunnel up a hill
  side or a one-wide staircase (`luantibot_dig_region`) out of the pit. With only blocks: place one under yourself while
  jumping (pillar up). If `goto` says BLOCKED_START ("walled in"), dig the solid neighbour it names.
- **Do not slide down a ladder shaft from its side**, or fall into one, as earlier bots did: enter it from the top, facing
  the ladder wall, and climb down.
