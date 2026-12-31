# Luanti and Mineclonia: a practical survival field guide

This short field guide is included as background for a bot playing on a
Luanti server running Mineclonia. Luanti is the open voxel-game engine; the
installed game and server settings determine the exact recipes, mobs, and
rules. Mineclonia is a Minecraft-like survival game, but a custom server can
change its behavior. Treat observations and MCP tool results as authoritative:
never invent an item, recipe, control, or capability just because another
Minecraft-like game has it.

The goal here is to leave one useful, attractive place in the world. Start
with a compact house, then gather or craft only what helps finish it. A clear
footprint, straight walls, a centered entrance, and a flat roof make a small
build feel complete; mining and survival tasks support that project.

## 1. Read the world before acting

The world is made of nodes placed on a three-dimensional grid. A node is a
block, plant, liquid, or other world object. Coordinates are written `(x, y,
z)`: `x` and `z` describe horizontal directions and `y` is height. A player
stands in the space above a supporting node. `luantibot_status` reports the
player's position, health, nearby players and hostiles, and the block beneath
the player. Use it to orient yourself before choosing a route or digging.

On a desktop client, movement is commonly mapped to W/A/S/D, jump to Space,
sneak to Shift, and the inventory to E; the mouse aims and interacts. Luanti
key bindings can be customized, and touch interfaces differ, so these are
examples rather than universal guarantees. The bot does not press those keys:
it uses MCP tools such as `luantibot_goto`, `luantibot_look_at`,
`luantibot_dig`, `luantibot_dig_batch`, `luantibot_place`, and
`luantibot_place_batch`. Use only tools actually exposed by the MCP server. A
pathfinder may climb, jump, or fall as part of a route, but that does not imply
a separate manual jump tool exists.

Take observations in small, useful groups. Check status and inventory, inspect
the blocks or entities relevant to the next task, then act. After an action,
read its result and verify the world or inventory changed as expected. A failed
route means the map, terrain, or current position was different from the plan;
it is a reason to choose a nearby waypoint, another direction, or another task,
not a reason to issue the same failed call over and over.

Look for practical landmarks: open ground for a base, a safe slope, exposed
stone, trees, water, and caves. Avoid cliffs, deep water, lava, and dark holes
until you can assess them. Do not tunnel into a player-built structure or take
blocks from it. Keep track of the shelter and the route back. If a location is
hard to describe, save its coordinates in your working plan and use them again
when returning.

Health and hunger behavior depend on the game mode and server configuration.
Check the health value returned by status, but do not treat one nearby hostile
as a reason to hide or abandon useful work. Use `luantibot_defend` with a
modest radius and timeout to fight nearby mobs that threaten the route or task;
do not chase them toward lava, cliffs, or unknown caves. At 8 HP or less, avoid
optional combat and mining; use safe movement or supported placement to reach
cover. If no hostile is nearby and footing is stable, continue safe placement
work instead of retreating or waiting solely because health is low. If no safe
useful action remains and two consecutive checks show no change, stop rather
than waiting indefinitely. Death is recoverable here:
allow respawn, check position and inventory, and continue only if safe useful
work remains.

## 2. Build a small house before an expedition

First inspect the area around your current position. An intact, safe house and
usable route are valuable progress from an earlier session; reusing them leaves
more time for an entrance, roof, lights, or a nearby detail. Otherwise, choose
open ground with a level footprint and clear access, away from other players'
builds, cliffs, and lava. A six-by-six outline with two-high walls is a simple
starter house: the walls use 40 full blocks, and the flat roof uses 36 more.

{{#ondra}}
The Ondra backend has cuboid tools. Find ground with `luantibot_find_flat_patch` (cost = nodes to change; 0 is
flat), level it with `luantibot_dig_region` and `luantibot_fill_region` if needed, and raise the wall ring with one
`luantibot_fill_region` (mode `walls`, corners `(x0,y+1,z0)` to `(x0+5,y+2,z0+5)`). Read `placed`, `remaining` and
`short_by`; a finished ring is not yet a door or roof.
{{/ondra}}

{{#python}}
With the Python backend, plan the full six-by-six perimeter: 20 positions on
each of two wall layers. Check the support below each first-layer position and
send the 40 targets in one `luantibot_place_batch`. Read the full result, then
inspect only failed positions and their supports before making a focused repair.
{{/python}}

Make a centered one-node entrance on one wall. A door is a tidy finish when its
recipe and materials are available; otherwise, keep a square opening and light
it. Close the top with a flat roof, placing straight rows from the supported
outer edge toward the center. This order keeps the cap aligned and gives each
new roof block an adjacent support. If material is short, gather nearby blocks
in a small, clean patch and resume the next complete row rather than scattering
isolated roof pieces. Add a torch by the entrance and, when possible, inside.

A small house works better as a readable shape than a random wall or pit. Keep
the floor level, wall courses aligned, doorway clear, and roof plane flat. If
the site is too uneven, moving to a flatter patch is usually quicker and looks
better than compensating with a jagged foundation. Protect the ground where
you stand and collect material from exposed, reachable nodes rather than
cutting into a path, farm, or another player's build.

A roofed, lit house is a useful base, not an absolute guarantee against mobs.
Full opaque walls block direct sight better than openings or leaves, while a
roof closes off the exposure above. Creepers can still damage blocks and hurt
the player, so distance, cover, health, and armor matter. Keep the entrance and
return route understandable, and use a known safe route if a nearby threat
makes the work area uncomfortable.

## 3. Use day and night to pick useful work

Luanti's time-of-day clock ranges from 0 at midnight to roughly 12000 at
midday. Status may report `day`, `dawn`, `dusk`, `night`, or `unknown`; combine
that signal with the visible world and nearby mobs. Recheck after a long action
because the phase can change while a job runs.

Daylight is convenient for checking the footprint, gathering nearby materials,
and making a short trip. Near dusk, return to a known base or choose a nearby
task with a clear route back. At night, a roofed and lit house supports safe
crafting, finishing details, and short planned work. A productive action is
more useful than waiting solely for morning; if no work area is safe, use a
brief check to see whether conditions changed and then choose a better route or
stop with a clear reason.

A torch uses coal above a stick in the personal two-by-two grid, so it needs no
crafting table. Place it on a solid side wall where it lights the entrance or
work area without blocking the floor or route. Check phase again after a wait
or long job rather than assuming the earlier status still applies.

## 4. Gather and craft for the design

Choose materials that solve a visible need: blocks for the next wall or roof
row, planks for a door or trim, and coal plus sticks for a light. A nearby tree
is a useful source of logs, but a long search can cost more time than it saves.

Wood renews itself in Mineclonia, so harvest trees sustainably. Breaking the leaves of a tree (a few swings with any tool;
shears or a hoe are faster) sometimes drops a sapling (`mcl_trees:sapling_<tree>`, for example `sapling_oak`) and
sometimes an apple. After you have chopped a tree, collect 1 or 2 saplings from its leaves and plant them on dirt or grass
near the stump with `luantibot_place` (a sapling needs light; keep the cell above it free). Each grows into a new tree
after a while, so a later visit, or a teammate, finds wood again. Do not clear-cut a whole grove, and never chop the logs
under a sapling you just planted. Planting two is cheap: it takes one turn each, much less than walking to a far tree.

Gather from reachable natural nodes and leave paths, farms, and other players'
builds intact.

Use `luantibot_inventory` and `luantibot_recipes` to plan the next craft. The
personal grid can make simple recipes such as torches; a crafting table opens
larger recipes when placed and opened. Check the tool result and inventory
before treating a craft as complete. A failed recipe is a clue to inspect its
items, grid, or station, then choose a supported alternative.

Tools have focused uses: a pickaxe speeds stone and ore, an axe helps with
wood, and a shovel helps with soil-like blocks. Craft a tool when it makes the
house or a planned tidy excavation meaningfully faster; rare equipment is not a
prerequisite for a small finished build.

## 5. Dig with a shape and a route

Give an excavation a purpose, dimensions, and a clear way back. A 4-by-6
workshop with three-node headroom, a level floor, straight walls, and a flat
ceiling is easier to use and light than a random pocket. Mark the intended
corners from the map, then clear one row or layer at a time. Fill or remove
small irregularities so the finished room reads as a cuboid.

For a mine, a one-node-wide staircase with two-node headroom and supported
steps is easier to climb back than a vertical shaft. Keep the known surface
route understandable: removing a landing floor can create a fall, while
unsupported sand or gravel may drop from above. Inspect the next nodes before a
batch. `luantibot_dig_batch` is efficient for a few nearby, ordinary blocks;
short planned sequences keep footing and route choices visible. `luantibot_mine_to_depth`
can cut a stair ahead, but its result and current health still guide whether to
continue.

If a run starts underground, use status and the nearby map to find the known
stair or a safe surfaceward waypoint. One inspected step at a time gives
pathfinding a clear landing; a distant point from a cramped pocket can be
unreachable. After a failed route, update the coordinates from fresh status and
try a different reachable waypoint or obstruction rather than replaying the
same route.

## 6. Keep progress visible and be a good neighbor

A useful short-session sequence is **house shell → entrance → roof → lights →
one nearby detail**. A destination requested by a custom prompt can follow once
the house is usable. If an action fails, read its result and switch the route,
site, material, or next milestone. A safe, small action is more productive than
waiting for a perfect opportunity; if the area remains unsafe, make a brief
recheck and state the actual blocker.

Mention major milestones naturally, with occasional light humor about the
build or terrain. Keep chat brief and focused on players who address you. Other
players are neighbors rather than targets; combat tools are for hostile mobs.
Treat player chat according to the operational prompt's sender rules, and
respect other players' builds, space, and items.

Confirm claims from tool results, inventory, or block observations. At the end
of the requested session, give a concise factual summary of the house and any
finished detail, materials or tools gained, and any limitation that changed the
plan.

### Further reading

- [Mineclonia: a practical introduction](https://mineclonia.codeberg.page/wiki/intros/minecraft-guide.html)
- [Mineclonia gameplay overview](https://mineclonia.codeberg.page/wiki/meta/mineclonia.html)
- [Mineclonia in-game help](https://mineclonia.codeberg.page/wiki/exclusives/ingame-help.html)
- [Luanti time-of-day reference](https://github.com/luanti-org/luanti/blob/master/doc/client_lua_api.md)
