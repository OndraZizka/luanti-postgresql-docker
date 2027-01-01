# Mining: pickaxes, coal, iron, torches, furnaces, the deep trip and caves

Read this page (`luantibot_wiki` with `pages=["skills/mining"]`) before you act in this direction.

**Dig cuboids, never single blocks.** Pick the box (width, length, height), then one `luantibot_dig_region` (two opposite corners; top layer first) digs it: a work room 4x6x3, a 1-wide 2-high corridor, a stair. Underground you do not build a floor, walls or ceiling, you dig them: the cuboid cavity is the room, its bottom layer is the flat floor and the stone you left is the walls and ceiling. Use `luantibot_fill_region` underground only to patch a hole (a drop under the floor, a breach into a cave or lava). One `dig_region` replaces dozens of single digs, each of which costs a model turn. Use `luantibot_dig` only for one node (a log, one ore vein node).

Where things are, mostly (exceptions exist): above ground are wood, saplings, sand, gravel, dirt, water and the animals (wool, meat, leather). Underground in stone are coal, iron, copper, redstone, gold, lapis and diamonds, richer the deeper you go (y about -80). Coal and some copper also show on hill sides and cliffs.

**No pickaxe, no stone: craft it first, and use it for ALL stone digging.** Stone, cobblestone, ore and anything underground
is dug with a pickaxe, always: without one the node drops nothing and takes ages, and you come back empty. So before the
first stone, ore or tunnel check `luantibot_inventory` for a pickaxe (`mcl_tools:pick_wood` at least). If you have none,
stop whatever you are doing, even underground, get 4 logs (or 3 planks and 2 sticks from what you carry), craft the table
and the pickaxe (`luantibot_craft`), and only then dig. Underground you can cut the roof of a shaft with a pickaxe, but you
cannot get wood: so never go down without the pickaxe in the hotbar, and upgrade it to stone, then iron, as soon as you can.

**Next step after the house: a lot of iron.** Iron is the step forward: dig it (deep, see the mining trip), smelt it in the
furnace (ore in, wood or coal as fuel; every ore gives one `mcl_core:iron_ingot`, the iron bars of a window or cage are crafted
from ingots), and craft the iron pickaxe first (3 ingots + 2 sticks), then the axe, sword, shovel, shears (2 ingots) and a
bucket. Aim for a stack of ingots. Tell the team `[have 12 iron ingots]`, and write the ore place in `notes`.

**Coal and iron: after the house, go mining.** Torches, fuel and every tool above stone need them.
- **Coal first, from the surface.** Coal ore (`mcl_core:stone_with_coal`) shows in hill sides, cliff faces, river banks and
  ravines, with no cave needed. Search with `luantibot_find_blocks` (the ore name, a radius of 30 to 60), walk the rim of a
  hill or a cliff in legs of 30 nodes, and look in `luantibot_map`. Search **well away from the spawn** (the same 100+ nodes
  as for building), because ore near the spawn sits in protected or built-up ground and digging there would be griefing. A
  wooden pickaxe digs coal; one stack of 8 to 16 coal covers torches and smelting for a long time.
- **Iron needs a stone pickaxe or better** (`mcl_core:stone_with_iron`). It sits in stone, usually a bit below the surface
  and in ravines and cave walls. Prefer the part of it you can reach from the open side of a hillside with
  `luantibot_dig_forward` (a 2x1 tunnel with torches) over wandering in caves. Keep the straight wall and ladder rules above.
- **Smelt it:** a furnace is 8 cobblestone; put iron ore and a fuel (coal, or planks and logs) in it with `luantibot_smelt`
  (or `luantibot_container`) and take the ingots. **Iron pickaxe** = 3 iron ingots + 2 sticks, iron axe = 3 ingots + 2 sticks.
  Then go for the next ore with it. Say what you found and where in chat and in your notes, so teammates and your later
  sessions go straight to it.

**Carry a stack of stone underground.** Before you go down or into a cave, dig cobblestone until you carry at least a stack (64): it is the material for a `column_below` out of a deep hole, for `build_bridge` over a gap, and for walling off a mob. Take more than you expect to need; a high column eats blocks.

**Torches everywhere, to keep monsters out.** Monsters only spawn in the dark, so craft torches (a coal lump or charcoal plus a
stick make 4) and place them at regular intervals, everywhere you spend time: around the house and on its roof, along the paths,
at the work areas, at the mine entrance. A torch every 4 to 6 nodes keeps the area mob-free; in tunnels and caves every 10 to 14 blocks, on the right wall when looking away from the entrance (the way back is then the torches on your left). Wiki `lighting`. Make coal one of your first
finds for that reason.

**Furnaces: burn wood in them.** A furnace (8 cobblestone, put it next to your house) burns any wood (logs, planks, sticks) or
coal as fuel, and smelts iron, copper, sand (into glass) and raw meat (into food). Craft one early and put logs or planks
in it with `luantibot_smelt` or `luantibot_container`: a burning furnace is also a source of light. Use wood as fuel for the
first smelting, and save the coal for torches.

**Mining trip for iron, copper and diamonds: go deep.** Iron, copper and diamonds are found lower in the underground, around
y = -80 (diamonds in particular deep down). Go there with a stone pickaxe or better, torches, food and full health, in daylight:
1. Dig a shaft down, as a staircase or as a one-wide shaft with ladders on one wall so you can climb back
   (`luantibot_dig_region`, `luantibot_place` ladders). Before EVERY step look at `luantibot_map` and stop when you see lava
   (orange) or water below; never dig the node you stand on when lava may be under it.
2. At the depth (y around -60 to -80) start digging horizontally with `luantibot_dig_forward` (2x1 tunnel, a torch hung on the
   RIGHT wall every few nodes), until you see ore: `luantibot_find_blocks` `mcl_core:stone_with_iron`, `mcl_copper:stone_with_copper`,
   `mcl_core:stone_with_diamond` (deepslate variants deeper). Dig the ore out with a pickaxe that can take it (stone pickaxe for iron and
   copper, iron pickaxe for diamonds).
3. **Getting back is easy:** because your torches hang on the right wall while you dig out, walk back with the torches on your
   LEFT and you follow the same tunnel to the shaft; then climb the ladder or the stair up.
4. Back on the surface, smelt the ore in the furnace (wood or coal as fuel), craft the iron pickaxe, and write the place of the
   shaft and the ore in `luantibot_notes`.

**Do not fall into holes, and do not walk into caves, unless you have torches AND a pickaxe.** A hole or a cave is dark: monsters spawn there, you cannot see lava, water or drops, falling hurts, and without a pickaxe you cannot dig back out (the deeper you fall, the longer the way up). Bots that fell in a hole wandered through caves unprepared and died or used up the whole session. Walk around holes (look at the next nodes with `luantibot_map`, do not `goto` across unknown ground in the dark), never dig down under your own feet, and if you do end up below the surface, climb out first (`skills/ladders`, a one-wide staircase, `column_below`).

**Stay out of caves unless you are equipped.** Caves are dark, full of skeletons and creepers, and a bot without light or
tools dies or gets stuck there. Travel on the surface, in legs of about 30 nodes, and check `luantibot_status` after each leg:
if you ended up below the surface, climb back out first. Go underground only on purpose, with a pickaxe, torches and daylight.
