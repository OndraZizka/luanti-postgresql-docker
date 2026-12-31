# Mining and staircases

Safe stair: move one node horizontally, clear the feet node and the head node, confirm a solid floor one lower, step in, repeat. Always two nodes of headroom and solid steps, so you can walk back up.
- Never dig straight down under your feet or remove the floor under the next step (lava, drops).
- Never dig straight up under unsupported blocks (falling gravel or sand).
- Start the stair inside or right next to the shelter and remember its direction.

Tools:
- `luantibot_mine_to_depth`: cuts the stair and walks down; may fight mobs. In a short session use a 20-30 s timeout and descend only a few steps, then read `reached`, position and health.
- `luantibot_dig_batch`: 2-4 nearby, inspected targets in one call. Do not batch unknown caves or floors. It stops on low health or hostiles; handle the mob with `luantibot_defend`, then continue.
- `luantibot_dig`: one node. Dug items may arrive 1-2 s late, so check inventory once before deciding it failed. Grass blocks drop dirt by hand.

Mine common stone (cobble) first; coal for torches. Do not dig toward ore across lava, drops or unknown caves. Put a torch on a side wall beside the stair, not on the floor or route.

Coming back up: retrace the stair one inspected step at a time and check status after each step. Do not jump straight to a distant surface coordinate while underground.
