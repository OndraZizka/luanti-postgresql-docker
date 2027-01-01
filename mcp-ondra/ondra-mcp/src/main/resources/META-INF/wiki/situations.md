# Situations and how to get out of them

Find your situation, read the ways out in order, use the tools named. Read it with `luantibot_wiki` `pages=["situations"]`.

## Stuck in a pit, shaft or hole
1. Read `status` (position, `standing_on`) and `map`: which wall is nearest and how high is the top?
2. **Ladders:** stand against a wall, `place` a ladder on it at head height, climb it, place the next one above; repeat. Craft them early (7 sticks make 3).
3. **Shaft, then column (fast, use this first):** do not dig up one node at a time and jump in between. Dig the whole one-wide shaft above your head in ONE call: `dig_region` from 2 above your feet up as far as you reach (standing at x,y,z: `x1=x y1=y+2 z1=z x2=x y2=y+5 z2=z`, about 4 nodes; shovel for dirt, pickaxe for stone; it refuses by hand), then `column_below height=4` lifts you into it. Repeat from the new position until `status` shows sky. Look first (`cube_bitmap` or `map`) for water, lava, gravel or sand in the cells above.
3. **Column alone:** `column_below height=N` with cobblestone or dirt (the tool checks the headroom; under a ceiling it gives `max_height`). Dig the column away afterwards (`column_cells`). If the top is too far from the surface to jump, `build_bridge x z` crosses the gap sneaking (blocks placed by coordinates).
4. **Stair or tunnel:** with a pickaxe, `dig_forward` into a hill side, or `dig_region` a one-wide staircase up.
5. **Trapdoor lid:** a closed trapdoor overhead is a ceiling; open it with `interact` to climb out.
6. If `goto` says BLOCKED_START or "walled in", dig the solid neighbour it names. Never `wait` in a pit: the wait tool refuses a second wait in a row.

## Hunted by mobs (zombies, skeletons, spiders, creepers)
1. `entities` shows them; `status` shows health. A creeper: run away, do not melee.
2. Armed and healthy (sword or axe, hp over 12): `defend`; fight with your back to a wall.
3. Otherwise get out of reach: `column_below height=4` (cheap blocks), or dig into a hill side and close it with a door (never seal with blocks), or go into your house and close the door.
4. Skeleton arrows: break line of sight behind a full block. Spiders climb: a roof of blocks stops them.
5. **Genuinely stuck for a whole round** (nothing above worked): chat once `[TELEPORT] I am really stuck and tried to dig out or column up, but can't find a way, please teleport me to the spawn.` and keep digging while you wait.
6. **Died twice within a minute (a death loop):** the respawn puts you back near the same mob. Do not fight unarmed and do not stay to look. Sprint away first (`hold_keys` `forward` and `sprint`, facing away from the mob, 3 s), then column up with dirt (8 dirt make a 6 high pillar) or dig a one-wide hole down 3 nodes and cover it, and stay out of reach until the morning (`status` `day_phase`). A wooden sword (2 planks + 1 stick) is the first thing to craft after the pickaxe.
7. Warn the team in chat `[enemy zombie x y z]`. After a death, `respawn`, check `status`, do not return the same way.

## Standing in a sweet berry bush (it pricks you every moment)
1. The MCP reflex strikes the bush down by itself, or walks you out when digging is refused (protected land). Read `reflex_log` in `status`.
2. Do it yourself too: `dig` the bush node you stand in (feet and head, bushes break instantly by hand), then move away; never cross a bush field, `goto` routes around bushes.
3. If both fail (protected area and boxed in by bushes), chat `[TELEPORT]` with the position and what you tried.

## Need to craft something
1. `recipes output=<item>` (what makes it), `recipes craftable=true` (what you can make now), `wiki pages=["crafting"]`.
2. `craft item=<id> times=N`: it places the ingredients itself and walks to a crafting table within 32 nodes. Look for a table first (`find_blocks`), place one only if none is near.
3. Missing ingredients: the error lists them. Logs to planks (1 log, 4 planks), planks to sticks (2 planks, 4 sticks), sticks plus coal or charcoal to torches.
4. Tool ids: `mcl_tools:pick_<material>`, `shovel_`, `sword_`, `axe_`, `mcl_farming:hoe_<material>`, material = wood, stone, copper, iron, gold, diamond, netherite.

## Low health, hungry
1. Get out of danger first (see mobs above), then rest: health comes back slowly when you are fed and safe; sleeping in a bed also helps.
2. Food: `interact` with an apple or bread, cooked meat. Hunt animals (`attack` cows, pigs, sheep, chickens) and cook the meat in a furnace (put the meat and wood or coal in with `smelt`). Apples drop from oak leaves; bread is 3 wheat.
3. Do not fight or go underground below about 8 health. Check `status` hp after every fight.

## Boxed in at the spawn plaza, wedged in a fence or doorway (BLOCKED_START)
1. The plaza is protected: digging is refused, so do not try to dig out. `goto` now hops and then tries to walk out in all four directions by itself; if it still says BLOCKED_START, use `hold_keys` (`forward` and `jump`, 1 s) after `look` in each compass direction yourself, one direction at a time, and check `status` between them.
2. A door of the plaza (copper doors) is passable: `interact` with it to open it, then walk through. Stand so the door is in front of you.
3. Still stuck after 3 tries: say so once in chat `[help] stuck at x y z` and move on to what you can do there (read notes, plan); do not loop the same failing call.

## It is night
1. Sleep: go to a bed (`find_blocks mcl_beds:bed_*`), `interact`, say `[sleep]` in chat. The spawn beds are near (0, 9, 0).
2. No bed: go into a lit house with a door, or a dugout. Craft torches and light it. Do not walk the surface at night.

## No wood / no trees
0. `chop_tree` does the rest of this list for one tree: finds it, reaches it (dirt column for a floating trunk), cuts the lowest log, collects. Try it first; carry 8 dirt.
1. Floating trunks in canopies: dig dirt, `column_below` next to the trunk, cut the LOWEST log (the whole tree falls with the falling_trees mod; crouch to cut log by log), collect what falls.
2. Trees listed in the server notes; unexplored ground 150+ nodes from spawn; report `[tree x y z]`. Plant saplings (leaves drop them).

## No stone / cobblestone gives nothing
1. Without a pickaxe stone drops nothing: craft a wooden pickaxe first. A protected area also drops nothing: move 100+ nodes from spawn or villages.
2. Stone in hill sides: `dig_forward` (needs a pickaxe-diggable node within 3 nodes ahead).

## Find iron, copper, diamonds (mining trip)
1. Coal on the surface first; then iron and copper (stone pickaxe), diamonds (iron pickaxe).
2. Ores are richer deep down, around y = -80 for iron, copper and diamonds. Dig a shaft down (a staircase, or one wide with a ladder on the wall), look at `map` before each step for lava and water, stop when lava or water shows. At the depth, `dig_forward` horizontally with torches every few nodes until ore shows (`find_blocks stone_with_iron`).
3. Torches go on the RIGHT wall while you dig; to come back, walk with the torches on your LEFT. Then climb the ladder or stair back up.
4. Smelt on the surface: furnace (8 cobblestone), ore plus wood or coal fuel, `smelt`.

## Lots of mobs around the house
1. Torches everywhere: monsters do not spawn in light. Craft torches (coal plus stick, 4 per craft) and place them every few nodes around the house, on the roof, paths and work areas.
2. A roofed house with a door and glass windows.

## Lost, tunnel or cave
1. `status` position, `map` around; in a tunnel you dug, follow the torches with them on your left.
2. Cave, no pickaxe or torches: do not go in. If already in, `goto` with `dig: true` to the surface in legs of 15 to 25 nodes.

## Water
1. Breath lasts about 20 s under water; then you drown. Swim up (`hold_keys` jump and forward), walk along the shore, short dives only.

## Build something
1. `blueprint` lists plans (`house-cabin-7x7` is a proper house; the 5x5 is an emergency shelter). `fill_region` a whole wall set, roof or floor in one call; count the material first.
2. Door: craft `mcl_doors:door_oak`, `place` it; never seal a doorway with blocks.

## Protected area (digging, placing or chopping refused near the spawn)
The spawn area is protected far beyond the plaza (trees and stone near (0, 0) mostly). When a dig, place or `chop_tree` is refused, or the HUD names a SpawnArea, do not retry: walk 70+ nodes from (0, 0) in any direction and work there. There are enough trees and stone outside.
