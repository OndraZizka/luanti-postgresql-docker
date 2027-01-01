# Keeping and breeding animals, shearing sheep, shears from iron

## Why
Wool (for a bed: 3 wool + 3 planks), meat and leather (food), milk, and a renewable supply. A small pen near your house gives you all of it.

## Find them
`entities` (`kind=mob`, a radius up to 48) lists sheep, cows, pigs and chickens; `find_blocks group:grass_block` shows meadows. Passive animals wander in grass fields and forests.

## Pen them in a fence
1. A fence stops animals from walking out and mobs from walking in. Craft fences: 4 planks + 2 sticks (`craft item=mcl_fences:oak_fence`), and a gate: 4 sticks + 2 planks (`mcl_fences:oak_fence_gate`). Other woods work the same way (`mcl_fences:<wood>_fence`).
2. Make the pen 5x5 or larger on grass, a ring of fence (`fill_region mode=walls item=mcl_fences:oak_fence`), one gate in it. A fence is 1.5 nodes high: animals cannot jump it. Torch the inside so no mobs spawn there.
3. Lead the animals in: hold the food they like (wheat for sheep and cows, carrots or potatoes for pigs, seeds for chickens); animals follow the food in your hand (`look_at` them, `goto` the gate, then into the pen). Close the gate.

## Breed them
1. Two adults of the same kind, in the pen. Feed each one its food with `use_entity` (`name=<animal>` or `entity=<id>` from `entities`, `item=mcl_farming:wheat_item`). Hearts appear; a baby is born after a few seconds. Breeding has a cool-down of about 5 minutes per animal.
2. Food: sheep and cows eat wheat (`mcl_farming:wheat_item`); pigs eat carrots (`mcl_farming:carrot_item`); chickens eat seeds (`mcl_farming:wheat_seeds`, from breaking tall grass). Plant wheat seeds on farmland (a hoe on dirt next to water) to grow wheat.
3. Keep the pen to about 4 to 6 animals of each kind; kill the surplus for food (`attack`, then cook the meat in a furnace: raw meat plus wood or coal fuel, `smelt`).

## Wool from sheep
1. Shears: `craft item=mcl_tools:shears` needs 2 iron ingots (diagonal). Iron ingots come from smelting iron ore (see below).
2. `use_entity name=sheep item=mcl_tools:shears` shears a sheep: it drops 1 to 3 wool and stays alive. It grows the wool back after eating grass, so shear each sheep again later. Without shears you can kill the sheep to get one wool.
3. Wool of any colour works for a bed: 3 wool + 3 planks (or `craft item=mcl_beds:bed_red_bottom` style recipes from `recipes output=...`).

## Iron for shears, tools and more
1. Iron ore (`mcl_core:stone_with_iron`, deepslate variants deeper) needs a stone pickaxe or better; it is found deeper down (around y = -80 is rich; see `situations` "mining trip").
2. Smelt it: furnace, ore in, wood or coal as fuel, `smelt`: one iron ingot (`mcl_core:iron_ingot`) per ore. 9 ingots make an iron block, which you can turn back into 9.
3. What iron makes: iron pickaxe (3 ingots + 2 sticks), axe (3 + 2), shovel (1 + 2), sword (2 + 1), hoe (2 + 2), shears (2), bucket (3), and iron bars from ingots (6 ingots make 16 bars, for windows and cages).
4. Next goal after the house: get a lot of iron (a stack), smelt it, craft the iron pickaxe first, then the rest.
