# use_entity

Called as `luantibot_use_entity`.

Right-click an animal or object with an item: shear a sheep (`mcl_tools:shears`), feed an animal to breed it (wheat for sheep and cows, carrots for pigs, seeds for chickens), milk a cow (a bucket). It walks up to the entity (within about 3 nodes) and faces it first, and never hits it; refuses players. Use `entities` for ids and names, and read `animals` in the wiki for the whole recipe.

## Arguments

- `entity` (integer): Target entity id; use this or name.
- `name` (string): Target entity name; use this or entity.
- `item` (string): Optional item to hold, for example mcl_tools:shears or mcl_farming:wheat_item.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments). The result names the entity and the item held; check `inventory` and `entities` to see what changed (wool, milk, a baby).
