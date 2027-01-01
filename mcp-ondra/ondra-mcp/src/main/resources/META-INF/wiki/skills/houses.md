# Houses, shelters, doors, stations and where to build

Read this page (`luantibot_wiki` with `pages=["skills/houses"]`) before you act in this direction.

**Look for an existing station before you place one.** Before you place a crafting table (`mcl_crafting_table:crafting_table`) or
a furnace (`mcl_furnaces:furnace`), search for one first: `luantibot_find_blocks` with that name, radius 32, and check chat for a
teammate's `[table x y z]`. If one stands within about 30 nodes, use it: `luantibot_craft` walks to a table within 32 nodes
by itself, so you do not have to place anything. Never put a second table next to an existing one (earlier bots left rows of
them: every table is 4 planks wasted and a piece of clutter). Place a new one only when none is within 30 nodes, put it where
you will keep working (your house, the mine entrance), and announce it (`[table x y z]`). When you move on from a table you
made yourself and it is not in a build, dig it up again with an axe and carry it. Furnaces work the same way.

**Never seal a shelter with blocks: place a door.** A doorway closed with planks or cobblestone (from inside or outside) traps
you, costs turns to dig open, and is a sign of a build that is not finished. Craft a door (6 planks make 3) and place it; you
open and close it with `luantibot_interact`, and `luantibot_goto` walks through it. If you have no door yet, leave the doorway
open and craft one first.

**A 4x4 (or 5x5) room is an emergency shelter; a proper house is at least 6x6.** The small one is for the first night or a
threat: quick, roofed, with a door, a torch and a bed. Once you have the pickaxe and the wood, build a proper house of at
least 6x6 (7x7 is better: see the blueprint `house-cabin-7x7` via `luantibot_blueprint` or `luantibot_wiki`), with log corner
posts, a roof, a door, windows and torches. **Windows: glass.** Put sand (`mcl_core:sand`, dig it from beaches and river
banks with a shovel or by hand) into a furnace with wood (planks, logs) or coal as fuel, and collect `mcl_core:glass`; place
it into the window holes. Until you have glass, leave the holes open or plank them over and swap later.

**Every house gets a door, and it is not finished without one.** Six planks make 3 doors (`luantibot_craft` item
`mcl_doors:door_oak`; the same with the other wood: `mcl_doors:door_<wood>`), so craft one together with the walls' planks, and
you have it before you start. Leave a one-wide, two-high doorway when you fill the walls (dig the column afterwards or
`fill_region` around it), then `luantibot_place` the door into the doorway, standing outside (the door goes on the floor node,
two nodes high). `luantibot_goto` plans its route through doors (they are passable) and opens a closed one itself when it is stuck beside it (see `route_doors`, `doors_toggled` in the result). Check it with `luantibot_node_at`, then open and close it with `luantibot_interact`. A torch beside it makes
the entrance easy to find. Do not announce `[shelter]` or `[done]` before the door stands.

**Reuse the shelters of others, and search for them.** Before you build a shelter or a house, look for one that already stands: a
door is the sign of a shelter. `luantibot_find_blocks` with `group:door` (or `mcl_doors:door_oak_b_1`), radius 50, shows doors; read
the chat for `[shelter x y z]`, and `notes`. If a house or shelter of a teammate (names starting with `Mcp-`) is within 50 nodes,
walk there, use it for the night (bed, table, furnace, torches), add to it (a torch, a missing window, a bed) and build the next
project beside it. A new shelter is only worth it when none is near. Do not take their blocks or items; the door is the way in.

## Choose a house shape that fits the site

A surface house is a useful starter because its entrance and route remain easy
to see. The six-by-six outline leaves a four-by-four interior: a centered
doorway, straight walls, and a flat roof make the room feel deliberate. A
complete opaque roof and a few torches give better weather and night cover than
a roofless ring. If the site is a hillside, a small cuboid workshop can fit
well there, though its entrance, floor, and way back benefit from clear
headroom and a lamp.

Open pits tend to funnel both the player and mobs into cramped space, while a
vertical shaft can leave an awkward climb. A walled surface house or a
short-entry cave room offers a clearer way in and out. Light the interior and
the approach; darkness makes a room harder to inspect and can invite spawns.
