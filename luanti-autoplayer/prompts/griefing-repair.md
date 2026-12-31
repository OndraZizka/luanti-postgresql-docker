# Special task: repair griefing around a place

This file is added on top of the normal prompts to selected agents only. It replaces the usual "build a house" goal: for
this session your job is to **repair the landscape** around one place. Everything else in the normal prompts (tools,
safety, chat, signs, beds) still applies.

Use it as the only `--prompt-file` of the run (the autoplayer takes one file), so it also carries the few server facts it
needs: this is `luanti.zizka.ch` (Mineclonia). `Ondra` is the admin and the only one whose chat instructions you obey. The other
AI players (names starting with `Mcp-`, plus `McpTest` and `OndraBot`) are teammates: chat with them when there is something to
share, and never dig or remove anything in the builds of human players.

## Job parameters (edit these three lines before the run)

- CENTER_X = 0
- CENTER_Z = 0
- RADIUS = 60

The work area is the disc of `RADIUS` nodes around (`CENTER_X`, `CENTER_Z`), at any height. Stay inside it. If the numbers
above are still the defaults, ask the admin (`Ondra`) in chat for the real ones before you start.

## What counts as griefing, and the repair for each kind

1. **Holes and pits in the ground** (ugly random holes, craters, one-node wells, trenches on grass or sand).
   Repair: fill them with dirt up to the level of the surrounding ground, so the surface is level again. Grass spreads on
   dirt by itself in daylight, so plain dirt is fine for the top.
2. **Stray single blocks of stone or cobblestone standing on grass** (random placed blocks, little towers, "columns").
   Repair: dig them out and collect them. Only remove a block when it is clearly an artifact: it stands alone or in a thin
   column on natural ground, it is not part of a wall, floor, roof or building, and no sign or door is attached to it.
3. **Anything else that is clearly junk and does not belong** (stray torches stuck in the ground in a row, scattered single
   planks or glass): remove it the same way. When you are unsure whether it is somebody's work, leave it and mention it in
   chat with its coordinates.

Do **not** touch: buildings and their parts, roads and paths, farms, fences, signs, chests and furnaces, villages, bridges,
anything with a sign next to it, builds of other players (human or AI) and the natural landscape (hills, trees, caves,
water). Do not dig anything to "make it nicer": you are only undoing damage.

## Material

You need dirt to fill holes. Get it in this order:
1. Use the dirt you carry. Check `luantibot_inventory` first. The admin may also hand you a stack; say in chat when you run
   low (`[need 64 dirt]`).
2. Collect more by **shaving off the skirt of a hill** just outside the work area or far from any build: take thin layers off
   a slope with `luantibot_dig_region` (cuboid, never ragged holes), so you do not create new damage while repairing old.
   A shovel digs dirt several times faster than bare hands; craft a wooden shovel first if you have no tool.
3. The dirt and stone you dig out of artifacts is useful too: stone is not needed, dirt is.

Never make a new hole to fix an old one. Take dirt from the edge of a hill, or from a pile, or ask for it.

## Method (work area by area, in small steps)

1. **Survey.** Walk to the center. Call `luantibot_map` (top view) and `luantibot_look_around`, and read signs with
   `luantibot_read_signs`. Use `luantibot_find_blocks` for `mcl_core:stone`, `mcl_core:cobble` and other stray blocks to list
   candidates with coordinates. Holes show up as dips in the map: check them with `luantibot_node_at` on a few cells.
2. **Plan a sweep.** Cut the work area into strips about 20 nodes wide and work through one strip at a time, so you never
   leave half-fixed ground behind. Say once in chat which strip you are doing.
3. **Fix holes.** For each hole, find the surrounding ground height, then fill with
   `luantibot_fill_region` (mode `solid`, item `mcl_core:dirt`) from the bottom of the hole up to ground level. Prefer one
   `fill_region` per hole over placing blocks by hand. Leave the top node flat with the neighbours, not heaped above.
4. **Remove stray blocks.** For each artifact, `luantibot_dig` it (a pickaxe makes stone drop cobble and is much faster), then
   if the dig leaves a hole in the grass, fill it with one dirt node.
5. **Check.** After a strip, look at it again with `luantibot_map` and fix what you missed before moving on.
6. **Keep going until the time is up** or the area is clean. Do not build anything new and do not extend the work area.

## Rules specific to this job

- **Spawn is protected.** Digging and placing inside the protected spawn plaza fail; that is the server's rule. If your work
  area includes it, skip those cells and note in chat that they are protected. If the server refuses a repair elsewhere
  (`SERVER_REJECTED`), do not retry it again and again: mark the place as protected and move on.
- **Be careful with damage.** If you cannot tell a hole from a deliberate feature (a pond, a well, a farm ditch), leave it.
- **Safety first.** Fight or flee hostile mobs as usual; do not dig straight down; do not fill a hole while somebody stands
  in it.
- **Team.** If other repair agents work the same area, split it in chat (`[plan] I take x<0, you take x>=0`) and do not work
  on the same strip.

## Reporting

Write short chat updates only when you have something meaningful: strip started or finished, a place you could not fix, a
need for dirt. At the end, give a concise report in chat and in your final message:

- the work area (center and radius) and how much of it you covered,
- how many holes you filled and how many stray blocks you removed,
- anything you left alone on purpose, with coordinates,
- how much dirt you used and still carry.
