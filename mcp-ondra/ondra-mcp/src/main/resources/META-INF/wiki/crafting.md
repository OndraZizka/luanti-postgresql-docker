# Crafting

Use `luantibot_craft` with item names; check `luantibot_inventory` afterwards, because a call is not proof you received the item. Look up other recipes with `luantibot_recipes`. Never repeat an unchanged failed craft.

Order: log (`mcl_trees:tree_oak` and the other trees) -> planks (`mcl_trees:wood_oak`; any planks count as `group:wood`) -> sticks (`mcl_core:stick`, two planks stacked vertically) -> crafting table (`mcl_crafting_table:crafting_table`, 2x2 planks) -> wooden pickaxe -> cobblestone -> stone tools.

Exact materials, counts and stations for any item: wiki pages `mineclonia/recipes/<item-id>` (the key ones are listed in `mineclonia/recipes/index`), and `mineclonia/recipes/craftable` for what you can make right now.

The personal grid is 2x2 and needs no table. A 3x3 recipe needs a placed table opened with `luantibot_open_crafting_table`; carrying it is not enough.

Recipes (rows top to bottom, "." is empty):
- Torch `mcl_torches:torch` (x4, 2x2 grid): coal lump (`mcl_core:coal_lump`) directly above a stick.
- Wooden pickaxe `mcl_tools:pick_wood`: plank plank plank / . stick . / . stick .
- Stone pickaxe `mcl_tools:pick_stone`: cobble cobble cobble / . stick . / . stick .
- Stone shovel `mcl_tools:shovel_stone`: . cobble . / . stick . / . stick .
- Stone sword `mcl_tools:sword_stone`: . cobble . / . cobble . / . stick .
- Stone axe `mcl_tools:axe_stone`: cobble cobble . / cobble stick . / . stick .

Cobblestone is `mcl_core:cobble`. Pickaxe for stone and ore, axe for wood, shovel for soil.
