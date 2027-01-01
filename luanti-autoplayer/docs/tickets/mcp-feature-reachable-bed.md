# Ticket: bots cannot set a respawn point (no reachable bed)

**Problem (runs 539-547, every bot, every round).** `set_respawn` fails in the first seconds for all bots: "no bed within 96 nodes in the loaded map" (they
start where their account was last seen, far from the plaza), or "the nearest bed ... is N nodes above you" (beds on the walled plaza at y=9..10, copper
doors the bots cannot open, no route up). The bots then respawn beside their death place, often in the same pit or in front of the same mob (death loops
of 20-57 deaths seen in earlier series). The prompt, `connect` hint and reminder lines all tell the bots to set the respawn first; they try and fail.

**What would fix it (not all MCP work):**
1. Server side (preferred): a few beds at ground level outside the plaza wall, e.g. 4 beds around (0, ?, -40), unprotected or protected with a
   "beds usable" flag, and a line in `docs/` so the prompt can name their coordinates.
2. MCP: `set_respawn` could accept `x y z` of a bed (it already walks to the nearest); a `nearest_beds` list in `connect` exists. A new read-only tool
   `find_beds` (all beds known in the loaded map with a route check: `reachable: true/false`, `blocked_by: copper_door`) would let the bot stop trying
   unreachable ones.
3. Bots make their own bed: 3 wool + 3 planks; wool needs shears and sheep (`skills/animals`). A wiki page `skills/bed` with the short path
   (shears, sheep, planks, place, sleep or use `set_respawn`) and a `craft`-side hint when `set_respawn` fails would shorten it.
4. Accept spawn at account position: `respawn` teleport-to-spawn privilege for bots after a death loop (server side).

**Check next:** after (1) or (3), `set_respawn` `ok=true` in the first minutes of a run; fewer deaths at the same coordinates.
