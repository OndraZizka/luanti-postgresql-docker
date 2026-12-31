# Shelter

Goal: a square 5x5 ring of full blocks, two high, no roof. That is 16 blocks per layer, 32 for both layers.

Easiest: two calls. `luantibot_find_flat_patch` (width 5, depth 5, height 3; take a patch with a small cost, at most two searches), then one `luantibot_fill_region` with mode `walls` over the two wall layers (see `blueprints/shelter-ring-5x5` for the exact corners). Read `placed`, `remaining` and `short_by`: if you lack blocks, dig dirt first. Repair single gaps with `luantibot_place_batch` (2-48 scattered cells).

Do not place a wall block by block: every call is a model turn. Put the walls on the patch's own floor level; if the ground varies by more than one node, pick a flatter patch or level it with `luantibot_dig_region`. A region may hold at most 600 nodes.

Rules:
- A place target must be an empty node next to a solid node.
- Never place into your own feet node or the node above your head; the MCP refuses it. Step clear and approach from another side.
- Do not dig under or take material from other players' builds. Dirt is fine; cobble or stone is sturdier against creeper blasts.
- A partial wall (bar, L-shape, one layer) is not a shelter. Do not claim success until the result confirms it.
- If a complete ring already exists nearby, reuse it and repair gaps instead of building a second one.
- Until a shelter exists, do not start a deep mine or a long trip.
