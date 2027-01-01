# Important recipes

Read one with page `mineclonia/recipes/<item id>` (a `:` in the id may be written as `_`). Every page starts with a header: what it needs and how many, how many it makes, and the station (none = the 2x2 hand grid, crafting_table, furnace). `mineclonia/recipes/all` lists every known recipe and `mineclonia/recipes/craftable` the ones you can make with what you carry now.

mcl_trees:wood_oak: oak planks: 4 from one log, no table needed; any wood works as `group:wood`
mcl_core:stick: sticks: 4 from two planks, no table needed; the handle of every tool
mcl_crafting_table:crafting_table: crafting table: 2x2 planks; place it and open it for 3x3 recipes
mcl_torches:torch: torch: coal above a stick, 4 at once, no table needed; light for stairs and mines
mcl_tools:pick_wood: wooden pickaxe: the first tool, digs stone and coal
mcl_tools:axe_wood: wooden axe: fast on logs and planks
mcl_tools:shovel_wood: wooden shovel: fast on dirt, sand and gravel
mcl_farming:hoe_wood: wooden hoe: turns dirt into farmland for crops
mcl_tools:sword_wood: wooden sword: the first real weapon
mcl_tools:pick_stone: stone pickaxe: digs iron ore, lasts longer than wood
mcl_tools:axe_stone: stone axe: better wood tool and a decent weapon
mcl_tools:shovel_stone: stone shovel: faster soil digging
mcl_farming:hoe_stone: stone hoe: a sturdier farming tool
mcl_tools:sword_stone: stone sword: the standard early weapon
mcl_tools:pick_iron: iron pickaxe: digs diamonds and everything softer
mcl_tools:axe_iron: iron axe: fast wood tool and strong weapon
mcl_tools:shovel_iron: iron shovel: fastest soil digging
mcl_farming:hoe_iron: iron hoe: durable farming tool
mcl_tools:sword_iron: iron sword: strong weapon for night fights
mcl_core:iron_ingot: iron ingot: smelt iron ore in a furnace; needed for iron tools and armor
mcl_furnaces:furnace: furnace: 8 cobblestone; smelts ore into ingots and cooks food
mcl_chests:chest: chest: 8 planks; stores items
mcl_armor:helmet_iron: iron helmet: head armor
mcl_armor:chestplate_iron: iron chestplate: body armor, the biggest single protection
mcl_armor:leggings_iron: iron leggings: leg armor
mcl_armor:boots_iron: iron boots: foot armor
mcl_shields:shield: shield: held in the off hand to block hits
mcl_tools:pick_diamond: diamond pickaxe: digs obsidian and every ore
mcl_tools:sword_diamond: diamond sword: the strongest common weapon
mcl_core:ladder: ladder: climbs walls and pits
mcl_buckets:bucket_empty: bucket: carries water or lava; water stops lava and fall damage
mcl_doors:door_oak: oak door: closes a doorway: craft it (6 planks make 3) and place it with `luantibot_place` into the doorway; open and close it with `luantibot_interact`
mcl_stairs:stair_cobble: cobblestone stairs: 4 from 6 cobblestone; steps for builds
mcl_beds:bed_red_bottom: red bed: sleep through the night and set the respawn point
mcl_farming:bread: bread: food from wheat
mcl_bows:bow: bow: ranged weapon, needs arrows
mcl_bows:arrow: arrow: ammunition for the bow
mcl_tools:shears: shears: cut leaves, wool and cobwebs
mcl_fire:flint_and_steel: flint and steel: lights fires
mcl_compass:compass: compass: points to the world spawn
