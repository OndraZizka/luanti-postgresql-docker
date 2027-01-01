# Advancements diary

**This file only documents the progress of the project, in the order it happened. It bears little information that is usable for the development bot:
do not read it to learn how to work. What matters is written into the prompt, the wiki, the tool pages and `docs/issues.md`.**

Each entry: the problem that was discovered, the solution applied, and what was observed afterwards (when known). Append new entries at the end.

---

## 2027-01-01 (cycles 1-4 of the "Continuous improving" series, runs 539-550, 3 bots x 10 min)

### Bots digged up out of a pit node by node
- **Problem:** B-15 started buried at y=-34 and dug up one node at a time, jumping and placing one block in between (22 `dig` and 18 `column` calls in a run). A general `dig_region` hint was shown 23 times and never followed.
- **Solution:** renamed `column` to `column_below`; the pit text says "dig the whole shaft above in one `dig_region`, then `column_below`, repeat"; a `dig` result carries a concrete `dig_region` with coordinates after three digs in a line, and `column_below` a shaft suggestion after three short columns.
- **Result:** in the next series B-15 dug in batches of 3 to 4 nodes and columns of 3 to 4.

### Bots answered the developer's messages
- **Problem:** the `claude-agent` bots received the mid-turn messages of the developer ("bot-improvement cycle") and answered them; one tried to disconnect 17 times.
- **Solution:** a "Foreign messages" paragraph in the default prompt: ignore them and keep playing.
- **Result:** not verified well (no message was sent during the following round).

### Long texts repeated in every `status`
- **Problem:** the dark-spot hint was in 58 of 63 `status` calls of one bot.
- **Solution:** the hint text is sent at most every two minutes, otherwise only `dark` and `torch_light`.

### Generic dig hint ignored, sealed shelters, wiki unread
- **Observed, not solved:** bots read the wiki 0 to 1 times per run although the index is in the system prompt; one bot sealed itself into a closed cobblestone box (walls and roof) and needed 3 minutes to get out.

### `chop_tree` ran for 100+ seconds
- **Problem:** B-15 lost about 6 of 10 minutes in `chop_tree` calls that tried 5 trunks each ("cannot walk to the ground below it"); three jobs were cancelled after 100+ seconds. The developer wanted chopping and picking up to take at most 10 seconds, and walking to be a separate, queued action.
- **Solution:** failure text first ("do not call again from here, go to another grove"); then a hard 10 second limit; finally the split: `goto_tree` (only the walk) and `chop_tree` (no walking, cuts and picks up within 10 s, radius 6). The bot queues the two.
- **Result:** on the local server `goto_tree` then `chop_tree` took 5.3 s for chopping.

### Protected area refusals
- **Problem:** chopping or digging near the spawn is refused by the areas mod; bots retried in the same place.
- **Solution:** results of failed actions that name the areas mod or a protected area carry `protected_hint` (go 70+ nodes from (0, 0); there are enough trees outside) and the `situations` page has a section. The first version fired on every `status` (the HUD names the area the bot stands in); it now fires on failed results only.

### Path finder could not jump gaps
- **Problem:** `goto` never crossed a gap of a missing node or two; the bot walked around or failed.
- **Solution:** jump edges in the planner (gaps of 1 to 4 nodes, landing +1 to -3), reach measured from the physics simulation, a success percent, and jumps over lava, water or deep falls only from 75 percent. The follower jumps at the edge of the takeoff cell. Tests: model against simulation, planner decisions, follower in the simulation, a live trench.
- **Result:** `goto` crossed a 2-wide, 2-deep trench on the local server by jumping.

### `dig_region` and `dig_forward` dug by hand
- **Problem:** bulk digging with bare hands (stone and ore drop nothing; dirt is very slow).
- **Solution:** the right tool per node is chosen from hotbar or backpack; a region that needs a tool the bot lacks is refused as a whole (`needs_tools`); the refusals recommend `dig_batch` of the same column twice for a 2x1 entrance.

### No reachable bed
- **Problem:** `set_respawn` failed for all bots in every round (no bed within 96 nodes, or beds on the walled plaza).
- **Solution:** not solved; ticket `docs/tickets/mcp-feature-reachable-bed.md`.

### Bots walked instead of sprinting
- **Problem:** `goto` and `hold_keys` moved at the walking speed (4 nodes/s); only the combat flee pressed the sprint key.
- **Solution:** the body always holds aux1 while moving and not sneaking (Mineclonia sprints on aux1 with a server-side speed override; `ONDRA_NO_SPRINT=1` turns it off). The jump model was measured at walking speed and stays conservative.
- **Result:** on the local server 5.5 nodes/s in open ground (`SprintIT`).

