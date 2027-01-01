# Catching animals, fencing them in, shearing sheep for wool

Read this before going after animals. Goal: a few sheep (wool for beds), cows and pigs (food) kept next to your base instead of chased across the map each time.

## 1. Find them
- `entities` with `kind=mob`, `radius=48` lists sheep, cows, pigs and chickens with their positions. Hostile ones are filtered out with `hostile=false`.
- They stay on grass (`find_blocks name=group:grass_block`), in meadows and at forest edges. Not underground, not on sand.
- Adults only for shearing: a baby (small, `child`) cannot be sheared.

## 2. Catch them (there is no lead in Mineclonia)
Animals cannot be carried. You lure them: an animal follows you while you hold its food within a few nodes.
- Sheep and cows: `mcl_farming:wheat_item`. Pigs: `mcl_farming:carrot_item` (or potato, beetroot). Chickens: `mcl_farming:wheat_seeds`.
- Get wheat seeds by digging tall grass; wheat grows from seeds on farmland. No food yet: skip luring and build the pen around where they already stand (step 3).
- Lure: `select_slot`/`use_item mode=hold` the food, `look_at` the animal, then `goto` a point a few nodes ahead of it; walk in short steps (5 to 8 nodes), re-check with `entities`, repeat until it follows you to the pen gate.

## 3. Build the pen
- Fence: 4 planks + 2 sticks (`craft item=mcl_fences:oak_fence`); gate: 2 planks + 4 sticks (`mcl_fences:oak_fence_gate`). Other woods: `mcl_fences:<wood>_fence`.
- A fence is 1.5 nodes high, so animals cannot jump it, and it does not block light. Use at least 5x5 of grass inside (`find_flat_patch` finds a level spot).
- Ring of fence in one call: `fill_region from=... to=... mode=walls item=mcl_fences:oak_fence` on the ground layer (fill_region keeps existing solid nodes, so trees and stones that stand in the line stay: close those gaps by hand). Leave one node open and place the gate there with `place`.
- Walls around animals already standing in a meadow also work: build the ring around them, gate last.
- Put a torch inside (on a fence post or a block) so no hostile mob spawns in the pen; then nothing inside needs to be fought.
- Check: `entities kind=mob` shows the animals inside the ring; walk around the fence once; `wait` a few seconds and list again: none outside, none missing.
- Close the gate after you (`interact` on it once; it toggles as a whole, do not click it twice).

## 4. Shear sheep for wool
- Shears: 2 iron ingots, diagonal: `craft item=mcl_tools:shears`. Iron: smelt iron ore (see `skills/mining`).
- `use_entity name=sheep item=mcl_tools:shears` (or `entity=<id>` from `entities`). The server rule: adult sheep that is not already sheared. It drops 1 to 3 wool of its own colour (white, grey, brown, ...) and stays alive; the shears lose a little durability. Pick up the wool items lying next to it (walk over them or `recover_items`).
- A sheared sheep grows its wool again after eating grass (about a minute or two in a pen with grass floor; do not pave the pen). Shear it again later.
- Without shears: killing the sheep drops 1 wool (and mutton) but you lose the animal: use only for a single bed.
- Wool use: bed = 3 wool (same colour) + 3 planks (`recipes output=mcl_beds:bed_red_bottom` shows the exact item names). A bed next to you sets your respawn point (`set_respawn`).

## 5. Food from the pen
- Kill the surplus, keep at least 2 adults of each kind for breeding (see wiki `animals`: feed each adult its food, a baby follows after a few seconds). `attack` the animal, pick up the meat, cook it in a furnace (`smelt`): cooked meat restores far more hunger than raw.
