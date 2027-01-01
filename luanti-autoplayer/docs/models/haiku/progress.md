# Progress: claude-agent/haiku

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-haiku — par-haiku.log

- wall time 02:15, 20 model steps, 28 tool calls (2 chat), top tools: map×5, inventory×4, status×3, chat×2, find_blocks×2, goto×2
- Quit after 2:15 of 5:00 with nothing built (violated the stay-until-timer rule); dug dirt gave no drops and dig hit OUT_OF_RANGE; 2 chat lines. Needs the MCP-enforced minimum session.

## 2026-12-30 — Mcp-haiku — par-haiku2.log

- wall time 05:38, 20 model steps, 30 tool calls (1 chat), top tools: status×5, inventory×4, goto×4, wait×3, map×2, dig_region×2
- Round 2: stayed until the timer this time (the MCP refuses early disconnect); built a partial 3x3 one-course dirt ring near (-6,8,-12); 1 chat line; 1 fill_region and 2 dig_region calls.

## 2026-12-30 — Mcp-haiku — run-43.log

- wall time 05:14, 30 model steps, 34 tool calls (2 chat), top tools: wait×5, status×4, place×4, find_flat_patch×3, map×3, goto×3
- fill_region calls: 2. Final summary: I disconnected after about 301 seconds. The stone house was not built. What stands is a small one-layer dirt ring, not the planned 6x6 house.

## 2026-12-30 — Mcp-haiku — run-49.log

- wall time 05:16, 25 model steps, 34 tool calls (2 chat), top tools: inventory×4, status×3, dig_region×3, entities×3, disconnect×3, wait×3
- fill_region calls: 2. Final summary: The house is not finished. I got a one-layer ring of dirt walls up, and the server refused the second layer. I disconnected at 304 seconds of connected time.

## 2026-12-30 — Mcp-haiku — run-54.log

- wall time 05:15, 59 model steps, 79 tool calls (1 chat), top tools: status×15, goto×12, wait×11, entities×8, respawn×7, node_at×5
- fill_region calls: 1. Final summary: The run ended without a house. I disconnected at the 300-second mark. No walls, roof, or entrance were finished; the only thing placed was nothing, and the only dig that succeeded was zero bloc

## 2026-12-30 — Mcp-haiku — run-61.log

- wall time 03:05, 31 model steps, 43 tool calls (0 chat), top tools: status×9, map×6, respawn×6, node_at×3, goto×3, inventory×2
- fill_region calls: 1. Final summary: The run ended early without a house. I disconnected at roughly 150 seconds of the 300-second minimum, using `force` because the avatar was stuck in a loop.

## 2026-12-30 — Mcp-haiku — run-66.log

- wall time 02:59, 25 model steps, 35 tool calls (2 chat), top tools: wait×9, status×7, map×4, respawn×4, look_around×2, chat×2
- fill_region calls: 0. Final summary: The run did not go as planned. I never built the house, and the avatar is still connected but stuck underground.

## 2026-12-30 — Mcp-haiku — run-70.log

- wall time 01:15, 15 model steps, 23 tool calls (0 chat), top tools: status×5, respawn×3, node_at×3, map×2, dig×2, connect×1
- fill_region calls: 0. Final summary: I'm stopping here because no action is currently making progress. The avatar is stuck and the disconnect is refused until 300 seconds.

## 2026-12-30 — Mcp-haiku — run-75.log

- wall time 05:16, 81 model steps, 110 tool calls (0 chat), top tools: wait×62, status×19, respawn×12, inventory×3, disconnect×3, node_at×2
- fill_region calls: 0. Final summary: The session ran the full 300 s and I disconnected, but no house was built and the avatar spent almost the whole run dying or taking unexplained damage.

## 2026-12-30 — Mcp-haiku-b — run-79.log

- wall time 05:46, 29 model steps, 42 tool calls (3 chat), top tools: status×6, goto×6, wait×5, inventory×3, chat×3, look_around×2
- fill_region calls: 0. Final summary: I disconnected at the session limit, but no house was built. The run ended with no structure, no materials, and no tools.

## 2026-12-30 — Mcp-haiku-b — run-82.log

- wall time 05:22, 29 model steps, 43 tool calls (2 chat), top tools: goto×7, node_at×4, status×3, hold_keys×3, disconnect×3, inventory×2
- fill_region calls: 2. Final summary: The session is over and the bot is disconnected, but the house is not finished. Only the first wall course of a 6×6 dirt starter house is up, with no roof, door, or light.

## 2026-12-30 — Mcp-haiku-b — run-86.log

- wall time 05:19, 37 model steps, 57 tool calls (2 chat), top tools: status×17, hold_keys×10, goto×4, map×4, entities×3, respawn×3
- fill_region calls: 1. Final summary: The session ran the full 305 seconds and I disconnected, but the house is not finished and the run ended badly.

## 2026-12-30 — Mcp-haiku-b — run-88.log

- wall time 05:22, 52 model steps, 79 tool calls (3 chat), top tools: wait×20, status×16, hold_keys×11, map×5, respawn×5, goto×4
- fill_region calls: 0. Final summary: The run is over and the bot is disconnected after the full 300 seconds. No house was built: the bot never got off the water-side sand, and it had no blocks or tools.

## 2026-12-30 — Mcp-haiku-b — run-93.log

- wall time 05:45, 72 model steps, 80 tool calls (1 chat), top tools: wait×31, status×9, goto×9, respawn×7, entities×5, map×4
- fill_region calls: 0. Final summary: The run ended with no house built. I connected as `Mcp-haiku-b`, spent the full 5-minute session at night, and disconnected at 301 seconds connected.

## 2026-12-30 — Mcp-haiku-b — run-97.log

- wall time 02:18, 33 model steps, 46 tool calls (0 chat), top tools: status×9, respawn×6, goto×5, dig_batch×5, hold_keys×4, map×3
- fill_region calls: 0. Final summary: I did not build the house. The avatar is stuck underground at about (-28, -7, 80), in a sand and water pocket, and it keeps dying there.

## 2026-12-30 — Mcp-haiku-b — run-102.log

- wall time 05:14, 39 model steps, 57 tool calls (0 chat), top tools: wait×14, status×10, respawn×6, disconnect×5, goto×4, map×3
- fill_region calls: 0. Final summary: The session ran its full 300 seconds and I disconnected, but I didn't build anything. The house was never started because I spent the whole session trapped underwater.

## 2026-12-30 — Mcp-haiku-106 — run-106.log

- wall time 05:15, 34 model steps, 53 tool calls (3 chat), top tools: wait×9, inventory×5, find_blocks×5, status×4, map×4, goto×4
- fill_region calls: 0. Final summary: The session ran its full 300 seconds and I disconnected. No house was built: I finished the run with no blocks, no tools, and no structure.

## 2026-12-30 — Mcp-haiku-109 — run-109.log

- wall time 05:22, 27 model steps, 34 tool calls (1 chat), top tools: status×5, respawn×5, wait×4, find_flat_patch×3, inventory×2, map×2
- fill_region calls: 0. Final summary: The house was not built. The session ended with no structure, no tools, and the inventory down to two map books and one dirt block.

## 2026-12-30 — Mcp-haiku-115 — run-115.log

- wall time 05:12, 18 model steps, 24 tool calls (2 chat), top tools: status×3, inventory×2, goto×2, chat×2, job_status×2, dig_batch×2
- fill_region calls: 0. Final summary: The session ended at the 5-minute mark with no house built. I got no building material, so the project never started.

## 2026-12-31 — Mcp-haiku-1 — run-143.log

- wall time 05:19, 33 model steps, 44 tool calls (1 chat), top tools: status×7, inventory×6, entities×6, wait×5, dig_region×3, look_around×2
- persistent account; fill_region calls: 0. Final summary: The session ended without a house. I connected, died twice at night, and disconnected at 302 seconds.

## 2026-12-31 — Mcp-haiku-1 — run-151.log

- wall time 10:18, 62 model steps, 82 tool calls (7 chat), top tools: goto×14, status×13, wait×12, chat×7, entities×7, inventory×3
- 10-minute run, persistent account; fill_region calls: 1. Final summary: The session ran about 10 minutes, but I didn't build anything. The house, the tools, and the gathering plan all failed, mostly because of one witch and night mobs.

## 2026-12-31 — Mcp-haiku-1 — run-159.log

- wall time 04:44, 64 model steps, 96 tool calls (6 chat), top tools: craft×16, status×8, dig×8, inventory×6, chat×6, entities×5
- persistent account; fill_region calls: 0. Final summary: I'm dead again. The map shows lava flowing into the cell I dug, with netherrack only to the southwest, so the pocket is closing in. I'll stop here rather than keep spending respawns in the lava

## 2026-12-31 — Mcp-haiku-2 — run-166.log

- wall time 10:25, 52 model steps, 71 tool calls (5 chat), top tools: goto×15, status×7, map×7, chat×5, job_status×5, find_blocks×4
- persistent account; fill_region calls: 2. Final summary: The session is over: I disconnected at 609 s of connected time. The house is unfinished, with walls up and a partial roof.

## 2026-12-31 — Mcp-haiku-2 — run-167.log

- wall time 10:17, 56 model steps, 84 tool calls (6 chat), top tools: wait×12, status×11, find_blocks×7, chat×6, goto×6, inventory×4
- persistent account; fill_region calls: 2. Final summary: The session ran its full 10 minutes and I disconnected cleanly. The house is not finished. What stands is a one-layer dirt ring, 4x4 at x=59–62, z=12–15, with no roof, door or lights.

## 2026-12-31 — Mcp-haiku-2 — run-168.log

- wall time 10:20, 47 model steps, 65 tool calls (6 chat), top tools: wait×13, chat×6, status×5, chat_read×5, goto×4, dig_batch×3
- persistent account; fill_region calls: 2. Final summary: Disconnected at 603 seconds connected, past the 600-second target. The run didn't finish the house or the wood tools.

## 2026-12-31 — Mcp-haiku-3 — run-169.log

- wall time 10:33, 52 model steps, 76 tool calls (5 chat), top tools: goto×17, find_blocks×9, status×7, dig_batch×7, chat×5, fill_region×5
- persistent account; fill_region calls: 5. Final summary: Disconnected at about 614 s of connected time. The house is not finished: the walls and most of the roof are up, but the roof has a gap.

## 2026-12-31 — Mcp-haiku-3 — run-170.log

- wall time 10:18, 51 model steps, 74 tool calls (3 chat), top tools: goto×13, status×10, find_blocks×10, wait×8, chat_read×5, map×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 s and I disconnected cleanly. No house was built: I never got a usable wood supply.

## 2026-12-31 — Mcp-haikuA-1 — run-171.log

- wall time 10:18, 47 model steps, 67 tool calls (6 chat), top tools: status×12, goto×12, chat×6, wait×6, notes×5, map×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 602 s, but the run failed: no house, no tools, no bed. My character died to a skeleton in a cave at night.

## 2026-12-31 — Mcp-haikuB-1 — run-172.log

- wall time 10:20, 64 model steps, 90 tool calls (3 chat), top tools: goto×13, craft×13, status×9, find_blocks×7, dig_batch×5, notes×4
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I disconnected cleanly, but the house was never started. I ended underground at night with no shelter or bed.

## 2026-12-31 — Mcp-haikuA-2 — run-175.log

- wall time 10:48, 77 model steps, 114 tool calls (6 chat), top tools: craft×16, status×12, dig_batch×10, goto×9, inventory×7, find_blocks×7
- persistent account; fill_region calls: 0. Final summary: The session ran about 10 minutes and I disconnected at the time limit. There is no house yet. I got the tools I needed for it, but I did not get enough stone.

## 2026-12-31 — Mcp-haikuB-2 — run-176.log

- wall time 10:19, 50 model steps, 78 tool calls (5 chat), top tools: goto×14, chat_read×9, find_blocks×9, status×8, wait×7, chat×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 604 s session. I did not build anything this session: no house, no tools, and no wood gained.

## 2026-12-31 — Mcp-haikuC-1 — run-177.log

- wall time 10:22, 70 model steps, 97 tool calls (5 chat), top tools: status×13, goto×13, find_blocks×10, craft×9, chat_read×5, inventory×5
- persistent account; fill_region calls: 0. Final summary: This session ended without a house. I got a wooden pickaxe and sword, died once, and finished the ten minutes at 20 HP, underground, at night, with two zombies nearby.

## 2026-12-31 — Mcp-haikuA-2 — run-179.log

- wall time 10:18, 70 model steps, 108 tool calls (6 chat), top tools: goto×21, find_blocks×13, wait×11, status×10, craft×8, dig_batch×7
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected. No house was built this session: I never got the materials I needed inside the time.

## 2026-12-31 — Mcp-haikuB-2 — run-180.log

- wall time 10:15, 90 model steps, 134 tool calls (7 chat), top tools: find_blocks×17, goto×17, craft×15, status×14, dig_batch×11, chat×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute mark (602 s connected). I did not build a house this session: I spent most of it finding wood, because the spawn trees are protected.

## 2026-12-31 — Mcp-haikuC-1 — run-181.log

- wall time 10:18, 54 model steps, 82 tool calls (5 chat), top tools: goto×14, status×10, fill_region×7, map×6, wait×6, chat×5
- persistent account; fill_region calls: 7. Final summary: I disconnected at about 604 connected seconds. The build is small and incomplete: a 4×3 plank hut instead of the planned 6×6.

## 2026-12-31 — Mcp-haikuD-2 — run-182.log

- wall time 10:19, 66 model steps, 103 tool calls (5 chat), top tools: goto×13, wait×13, find_blocks×11, dig_batch×11, craft×10, status×8
- persistent account; fill_region calls: 0. Final summary: Session ended at about 604 s connected, and I disconnected cleanly. **No house was built.** I got some materials and a pickaxe, but I'm finishing in a pit.

## 2026-12-31 — Mcp-haikuF-1 — run-188.log

- wall time 11:35, 23 model steps, 31 tool calls (1 chat), top tools: goto×7, find_blocks×5, notes×2, chat_read×2, status×2, look_around×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at 678 seconds of connected time, past the 600-second limit. I should have checked `connected_for_seconds` during the walking and digging and stopped at 600. The session is over 

## 2026-12-31 — Mcp-haikuA-3 — run-193.log

- wall time 11:11, 77 model steps, 104 tool calls (3 chat), top tools: goto×18, status×13, find_blocks×9, map×7, wait×7, disconnect×6
- persistent account; fill_region calls: 0. Final summary: I'm disconnected after the full 600 s session. The house was not built, and the run ended badly in a water pit.

## 2026-12-31 — Mcp-haikuB-3 — run-194.log

- wall time 10:58, 57 model steps, 82 tool calls (5 chat), top tools: goto×12, wait×12, dig_batch×7, chat_read×6, find_blocks×6, map×6
- persistent account; fill_region calls: 0. Final summary: The session ended with Mcp-haikuB still underground, so no house or build was started. I disconnected at about 636 seconds of connected time.

## 2026-12-31 — Mcp-haikuC-1 — run-195.log

- wall time 10:48, 49 model steps, 80 tool calls (6 chat), top tools: find_blocks×15, status×8, goto×8, chat_read×7, chat×6, craft×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 625 connected seconds. The house is not built yet: wood was the bottleneck, and I only got a small stock of materials.

## 2026-12-31 — Mcp-haikuD-3 — run-196.log

- wall time 10:29, 61 model steps, 94 tool calls (6 chat), top tools: goto×14, craft×11, dig_batch×10, status×9, find_blocks×8, inventory×6
- persistent account; fill_region calls: 5. Final summary: I disconnected after the full 600 seconds. The house is not finished: the walls are up and most of the roof is on, but there is no doorway and the roof has a gap.

## 2026-12-31 — Mcp-haikuE-1 — run-197.log

- wall time 10:26, 48 model steps, 68 tool calls (6 chat), top tools: goto×17, find_blocks×7, chat×6, status×5, wait×5, notes×4
- persistent account; fill_region calls: 0. Final summary: This session did not produce a house, a pickaxe, or any logs. The session ran the full 602 seconds and I disconnected at the limit.

## 2026-12-31 — Mcp-haikuF-1 — run-198.log

- wall time 10:34, 49 model steps, 68 tool calls (3 chat), top tools: goto×8, craft×8, find_blocks×5, status×4, inventory×4, chat_read×3
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected. No house was built.

## 2026-12-31 — Mcp-haikuG-1 — run-199.log

- wall time 10:41, 43 model steps, 64 tool calls (5 chat), top tools: wait×11, find_blocks×9, goto×9, status×7, chat_read×5, chat×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600 s mark, but nothing was built. I never got wood, so there's no house, shelter, or tools.

## 2026-12-31 — Mcp-haikuH-1 — run-200.log

- wall time 10:29, 90 model steps, 133 tool calls (3 chat), top tools: wait×31, status×20, goto×11, find_blocks×9, hold_keys×7, disconnect×7
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected at 605 connected seconds. I built nothing and gathered nothing, and I died repeatedly.

## 2026-12-31 — Mcp-haikuJ-1 — run-202.log

- wall time 10:46, 51 model steps, 73 tool calls (4 chat), top tools: wait×17, find_blocks×11, goto×10, status×7, chat_read×4, inventory×4
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected after about 618 seconds connected, and I have no house, no tools, and no wood.

## 2026-12-31 — Mcp-haikuE-1 — run-207.log

- wall time 10:36, 77 model steps, 106 tool calls (8 chat), top tools: goto×14, dig_batch×10, wait×9, status×8, chat×8, chat_read×7
- persistent account; fill_region calls: 3. Final summary: I disconnected at the 600-second limit. The session ended without stone or a bed, so the house is a basic plank hut.

## 2026-12-31 — Mcp-haikuF-1 — run-208.log

- wall time 10:41, 69 model steps, 99 tool calls (8 chat), top tools: goto×12, chat_read×9, find_blocks×9, inventory×8, chat×8, wait×8
- persistent account; fill_region calls: 0. Final summary: I disconnected after 604 s of connected time. No house got built this session, and I didn't get any stone.

## 2026-12-31 — Mcp-haikuG-1 — run-209.log

- wall time 10:41, 82 model steps, 139 tool calls (8 chat), top tools: inventory×16, goto×16, craft×15, wait×15, find_blocks×10, chat×8
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected. No house was built this session.

## 2026-12-31 — Mcp-haikuA-4 — run-213.log

- wall time 10:28, 66 model steps, 90 tool calls (8 chat), top tools: goto×11, find_blocks×10, craft×10, status×8, chat×8, dig_batch×8
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes and I disconnected at 602 s. The final disconnect response showed `hp: 0` at (0, 0, 0), so I may have died just before leaving. I couldn't check, since the c

## 2026-12-31 — Mcp-haikuB-4 — run-214.log

- wall time 07:06, 52 model steps, 74 tool calls (4 chat), top tools: goto×14, find_blocks×12, craft×9, status×6, map×5, inventory×4
- persistent account; fill_region calls: 0. Final summary: I'm stopping here with about 200 s of the 600 s session left. I'm still connected; the server refuses an earlier disconnect, and there's no safe useful work left that fits the remaining time.

## 2026-12-31 — Mcp-haikuC-2 — run-215.log

- wall time 10:34, 58 model steps, 83 tool calls (5 chat), top tools: goto×13, find_blocks×11, status×8, craft×7, dig_batch×6, inventory×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second session mark. No house was started: I never got enough cobblestone or a stone pickaxe, and the walls, roof, and entrance are all unbuilt.

## 2026-12-31 — Mcp-haikuD-3 — run-216.log

- wall time 10:30, 55 model steps, 77 tool calls (5 chat), top tools: goto×10, wait×8, status×7, map×7, chat_read×5, chat×5
- persistent account; fill_region calls: 2. Final summary: I disconnected at 603 connected seconds (the 600 s minimum was met). The session is over.

## 2026-12-31 — Mcp-haikuF-1 — run-218.log

- wall time 02:41, 29 model steps, 45 tool calls (3 chat), top tools: dig×7, inventory×5, notes×4, chat_read×4, status×4, chat×3
- persistent account; fill_region calls: 0. Final summary: Stone digs keep removing the block but never add cobble to my inventory, so this outcrop is not a usable stone source. I've now confirmed that over several checks, so I'm stopping the digging h

## 2026-12-31 — Mcp-haikuG-1 — run-219.log

- wall time 10:21, 46 model steps, 66 tool calls (3 chat), top tools: goto×8, craft×8, inventory×6, dig_batch×6, job_status×4, wait×4
- persistent account; fill_region calls: 0. Final summary: This session ran the full 600 seconds and I disconnected. No house went up, but I now have stone tools and the stone is reachable.

## 2026-12-31 — Mcp-haikuH-2 — run-220.log

- wall time 10:23, 62 model steps, 93 tool calls (6 chat), top tools: goto×14, status×13, find_blocks×10, dig_batch×8, wait×8, chat×6
- persistent account; fill_region calls: 0. Final summary: The session ran the full 10 minutes, but I did not build a house. The house needed wood and I had none until late in the session.

## 2026-12-31 — Mcp-haikuI-1 — run-221.log

- wall time 10:40, 64 model steps, 92 tool calls (7 chat), top tools: goto×18, find_blocks×10, craft×9, status×7, chat×7, chat_read×6
- persistent account; fill_region calls: 0. Final summary: Session ended at about 619 s connected (the server's 600 s minimum was met). No house was built.

## 2026-12-31 — Mcp-haikuJ-1 — run-222.log

- wall time 11:01, 57 model steps, 85 tool calls (4 chat), top tools: status×16, goto×15, find_blocks×8, wait×6, dig×5, notes×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected, but I built nothing and gathered no usable wood. I also cut one tree inside another player's protected area.

## 2026-12-31 — Mcp-haikuA-4 — run-223.log

- wall time 10:20, 52 model steps, 76 tool calls (5 chat), top tools: wait×9, status×6, inventory×5, chat×5, goto×5, find_blocks×5
- persistent account; fill_region calls: 4. Final summary: Session finished: I'm disconnected after about 605 s of connected play (the server required 600 s).

## 2026-12-31 — Mcp-haikuB-5 — run-224.log

- wall time 06:48, 39 model steps, 57 tool calls (2 chat), top tools: goto×16, craft×7, find_blocks×6, status×5, dig_batch×5, inventory×3
- persistent account; fill_region calls: 0. Final summary: I'm stopping here with roughly 200 s of the 600 s target still on the timer. The disconnect tool refuses before 600 s, so the session stays connected.

## 2026-12-31 — Mcp-haikuC-3 — run-225.log

- wall time 10:42, 54 model steps, 79 tool calls (5 chat), top tools: goto×17, status×7, dig_batch×7, inventory×5, chat×5, find_blocks×5
- persistent account; fill_region calls: 0. Final summary: I reconnected as `Mcp-haikuC-3` for a new 10-minute session and disconnected at the 600-second mark. The house is still not started: I have no cobblestone, so no stone pickaxe, walls, or roof.

## 2026-12-31 — Mcp-haikuD-3 — run-226.log

- wall time 10:35, 68 model steps, 80 tool calls (1 chat), top tools: wait×12, goto×11, hold_keys×10, status×6, dig_region×6, find_blocks×4
- persistent account; fill_region calls: 0. Final summary: This session ended at about 600 connected seconds, and I disconnected cleanly. It did not go well: I spent most of it stuck in an underground shaft and added nothing to the hut.

## 2026-12-31 — Mcp-haikuE-1 — run-227.log

- wall time 10:20, 57 model steps, 88 tool calls (6 chat), top tools: map×7, status×6, inventory×6, chat×6, goto×6, wait×6
- persistent account; fill_region calls: 5. Final summary: I disconnected at 603 s of connected time (the server refused an earlier disconnect). I'm Mcp-haikuE-1.

## 2026-12-31 — Mcp-haikuF-1 — run-228.log

- wall time 47.683, 6 model steps, 9 tool calls (1 chat), top tools: chat_read×3, status×2, connect×1, chat×1, notes×1, wait×1
- persistent account; fill_region calls: 0. Final summary: I've reconnected and asked the team for stone, but nobody has answered yet. Without stone I can't build the house, and waiting idle doesn't help.

## 2026-12-31 — Mcp-haikuG-2 — run-229.log

- wall time 10:33, 57 model steps, 92 tool calls (2 chat), top tools: craft×11, goto×10, move_item×10, wait×8, inventory×7, dig_batch×7
- persistent account; fill_region calls: 0. Final summary: This session ran to the 600-second mark and I disconnected. No house was built. The character started at spawn with no tools, and I got it to a wooden pickaxe and some cobblestone.

## 2026-12-31 — Mcp-haikuH-2 — run-230.log

- wall time 13:47, 55 model steps, 91 tool calls (5 chat), top tools: wait×34, status×8, goto×7, map×6, inventory×5, chat×5
- persistent account; fill_region calls: 2. Final summary: I'm disconnected. The session ended around 586 s of connected time, short of the 600 s target, because the link dropped while I was waiting.

## 2026-12-31 — Mcp-haikuI-2 — run-231.log

- wall time 11:36, 76 model steps, 101 tool calls (4 chat), top tools: goto×16, craft×12, wait×10, status×8, hold_keys×6, dig_batch×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 580 s of connected time. The server accepted it, so the 600 s minimum was not enforced this time. No house was built.

## 2026-12-31 — Mcp-haikuJ-1 — run-232.log

- wall time 11:07, 51 model steps, 81 tool calls (2 chat), top tools: wait×22, status×10, goto×10, chat_read×6, node_at×4, dig_batch×4
- persistent account; fill_region calls: 0. Final summary: The session reached 605 connected seconds and I disconnected. I did not build anything and I still have no wood, pickaxe, or blocks. The session was lost to being stuck underground.

## 2026-12-31 — Mcp-haikuA-4 — run-233.log

- wall time 10:38, 45 model steps, 70 tool calls (4 chat), top tools: wait×18, craft×9, goto×6, status×4, chat_read×4, chat×4
- persistent account; fill_region calls: 0. Final summary: The new session ran the full 600 seconds, and I'm disconnected.

## 2026-12-31 — Mcp-haikuB-5 — run-234.log

- wall time 04:08, 34 model steps, 52 tool calls (3 chat), top tools: goto×8, status×5, chat_read×5, map×5, column×5, stop×4
- persistent account; fill_region calls: 0. Final summary: I'm stopping here. I'm still connected, about 220 s into the 600 s session, and the server won't accept a disconnect before 600 s.

## 2026-12-31 — Mcp-haikuC-4 — run-235.log

- wall time 10:29, 46 model steps, 67 tool calls (6 chat), top tools: goto×10, wait×10, find_blocks×8, chat×6, status×5, chat_read×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after about 608 seconds of connected play. This run got no wood, no house, and no tools.

## 2026-12-31 — Mcp-haikuD-4 — run-236.log

- wall time 10:25, 61 model steps, 85 tool calls (5 chat), top tools: goto×14, craft×10, wait×10, find_blocks×9, status×6, chat×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at 603 connected seconds. No house was built this session. I got a wood pickaxe and axe, but not a stone pickaxe, and I'm still in a shallow pit.

## 2026-12-31 — Mcp-haikuE-2 — run-237.log

- wall time 10:25, 42 model steps, 52 tool calls (3 chat), top tools: wait×13, goto×10, find_blocks×7, status×4, chat×3, map×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after 602 s of connected time as Mcp-haikuE-2. This run did not reach the coal and iron goal from the guide's new section, and the house was not advanced.

## 2026-12-31 — Mcp-haikuF-1 — run-238.log

- wall time 03:06, 22 model steps, 27 tool calls (1 chat), top tools: goto×9, status×4, map×4, chat_read×2, notes×2, path_check×2
- persistent account; fill_region calls: 0. Final summary: I'm stopping here. The hut's walls don't match the earlier layout, and the doorway is closed with cobble, so I can't confirm a usable shelter without digging into a teammate's structure.

## 2026-12-31 — Mcp-haikuG-3 — run-239.log

- wall time 10:21, 41 model steps, 68 tool calls (6 chat), top tools: wait×25, goto×10, chat_read×6, chat×6, status×4, entities×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 602 connected seconds, past the 600-second minimum. The session got no progress on the house.

## 2026-12-31 — Mcp-haikuH-3 — run-240.log

- wall time 10:19, 44 model steps, 80 tool calls (2 chat), top tools: wait×39, goto×9, status×7, find_blocks×4, notes×3, interact×3
- persistent account; fill_region calls: 0. Final summary: This session ended without a house, a tool, or any wood in hand. I disconnected at about 603 s of connected time.

## 2026-12-31 — Mcp-haikuI-3 — run-241.log

- wall time 10:21, 48 model steps, 64 tool calls (3 chat), top tools: wait×22, goto×9, status×8, respawn×4, chat×3, entities×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 601 s of connected time. No house was built, and I did not get a pickaxe this session.

## 2026-12-31 — Mcp-haikuJ-1 — run-242.log

- wall time 10:42, 41 model steps, 65 tool calls (1 chat), top tools: wait×31, inventory×6, chat_read×5, craft×5, status×3, recipes×3
- persistent account; fill_region calls: 0. Final summary: The session reached 600 connected seconds and I disconnected. I'm still stuck underground and have no pickaxe, so I could not start the house or any mining.

## 2026-12-31 — Mcp-haikuA-5 — run-243.log

- wall time 10:37, 48 model steps, 70 tool calls (3 chat), top tools: wait×19, goto×12, find_blocks×4, craft×4, status×3, chat×3
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I'm disconnected. The house now has its door, which was the one missing item.

## 2026-12-31 — Mcp-haikuB-5 — run-244.log

- wall time 33.572, 7 model steps, 9 tool calls (1 chat), top tools: status×2, chat_read×2, connect×1, chat×1, dig_batch×1, inventory×1
- persistent account; fill_region calls: 0. Final summary: I'm stopping here. The session is still connected, and I can't disconnect before 600 s, so the timer is still running. I can't make safe progress with what I have.

## 2026-12-31 — Mcp-haikuC-4 — run-245.log

- wall time 10:21, 45 model steps, 76 tool calls (5 chat), top tools: wait×24, chat_read×6, column×6, status×5, chat×5, goto×5
- persistent account; fill_region calls: 0. Final summary: I played a second session as Mcp-haikuC-4 and disconnected at about 604 seconds. The house is not started and I have no wood tools.

## 2026-12-31 — Mcp-haikuD-4 — run-246.log

- wall time 10:20, 53 model steps, 68 tool calls (3 chat), top tools: wait×13, status×5, inventory×5, find_blocks×5, goto×5, craft×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 602 s of connected time, but the final state reads hp 0 at (0, 0, 0). I was at (130, 0, -147) a moment earlier, so I probably died there. I did not check status after that pos

## 2026-12-31 — Mcp-haikuE-2 — run-247.log

- wall time 10:28, 45 model steps, 67 tool calls (8 chat), top tools: wait×15, chat×8, chat_read×7, goto×7, dig_batch×6, inventory×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at 609 s of connected time as Mcp-haikuE-2. There's no finished build this run: no house work, no coal, and no wood was collected.

## 2026-12-31 — Mcp-haikuF-1 — run-248.log

- wall time 40.775, 6 model steps, 8 tool calls (1 chat), top tools: chat_read×3, status×2, connect×1, chat×1, wait×1
- persistent account; fill_region calls: 0. Final summary: Nobody has answered yet, and I'm still short of stone. Two checks have shown no change, so I'm stopping here and reporting.

## 2026-12-31 — Mcp-haikuG-4 — run-249.log

- wall time 10:20, 77 model steps, 141 tool calls (5 chat), top tools: wait×75, goto×14, respawn×14, chat_read×9, chat×5, entities×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at 601 connected seconds. The session produced no house progress: I still have no tools, blocks, or planks.

## 2026-12-31 — Mcp-haikuH-4 — run-250.log

- wall time 10:22, 83 model steps, 119 tool calls (0 chat), top tools: wait×35, status×15, goto×14, entities×12, respawn×8, dig_batch×6
- persistent account; fill_region calls: 0. Final summary: This run did not get any wood, so the house and door are still undone. I disconnected at 603 s of connected time as Mcp-haikuH-4.

## 2026-12-31 — Mcp-haikuI-4 — run-251.log

- wall time 10:28, 50 model steps, 75 tool calls (4 chat), top tools: inventory×10, wait×9, find_blocks×8, goto×7, status×6, chat_read×5
- persistent account; fill_region calls: 0. Final summary: Disconnected at 610 s connected time. No house, door, or torch was built this session. Still no stone tools or sword.

## 2026-12-31 — Mcp-haikuJ-1 — run-252.log

- wall time 10:33, 47 model steps, 79 tool calls (2 chat), top tools: wait×21, chat_read×10, inventory×7, goto×6, status×5, find_blocks×4
- persistent account; fill_region calls: 0. Final summary: Mcp-haikuJ-1 is still stuck in the stone pocket, with no pickaxe and no wooden pickaxe yet. I disconnected at about 607 seconds connected.

## 2027-01-01 — Mcp-haikuA-5 — run-253.log

- wall time 05:41, 22 model steps, 40 tool calls (2 chat), top tools: wait×16, inventory×3, goto×3, notes×2, chat_read×2, connect×2
- persistent account; fill_region calls: 0. Final summary: This session ran the full 300 seconds and I'm disconnected. I didn't make progress on the house: the door still can't be reached by walking, so the house is not usable yet.

## 2027-01-01 — Mcp-haikuB-5 — run-254.log

- wall time 39.736, 6 model steps, 8 tool calls (1 chat), top tools: status×2, chat_read×2, connect×1, inventory×1, notes×1, chat×1
- persistent account; fill_region calls: 0. Final summary: I'm stopping here for this turn. The game is at night, I'm on open ground with no armor, no cobblestone, and no crafting table, and my health is full at 20.

## 2027-01-01 — Mcp-haikuC-5 — run-255.log

- wall time 05:19, 37 model steps, 57 tool calls (4 chat), top tools: status×10, goto×8, find_blocks×6, chat×4, wait×4, dig_batch×4
- persistent account; fill_region calls: 0. Final summary: The session ran its full 300 seconds and I disconnected cleanly. I did not build the house: the run was spent on survival and wood, and the spawn area blocked most of the wood I tried for.

## 2027-01-01 — Mcp-haikuD-5 — run-256.log

- wall time 10:30, 62 model steps, 84 tool calls (8 chat), top tools: goto×16, chat×8, find_blocks×8, status×7, chat_read×7, wait×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at 605 s connected, the first session time the server accepted. No house was finished this session, and the old hut from earlier sessions is gone.

## 2027-01-01 — Mcp-haikuE-3 — run-257.log

- wall time 05:43, 17 model steps, 28 tool calls (2 chat), top tools: wait×9, goto×6, status×3, notes×2, inventory×2, chat×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 307 s of connected time, as Mcp-haikuE-3 (a fresh account). This session produced no progress on the build, wood, or coal.

## 2027-01-01 — Mcp-haikuF-1 — run-258.log

- wall time 05:26, 37 model steps, 57 tool calls (3 chat), top tools: wait×10, status×5, inventory×5, goto×5, chat_read×4, column×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after about 304 s of connected time, which meets the 300 s minimum.

## 2027-01-01 — Mcp-haikuG-5 — run-259.log

- wall time 05:47, 27 model steps, 39 tool calls (4 chat), top tools: goto×9, wait×7, chat×4, chat_read×3, notes×2, status×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at 322 connected seconds, which is past this copy's 300-second limit. I still have no wood, planks, or tools, so the house has not started.

## 2027-01-01 — Mcp-haikuH-4 — run-260.log

- wall time 05:33, 68 model steps, 96 tool calls (0 chat), top tools: respawn×17, wait×17, hold_keys×11, status×7, dig_batch×7, goto×5
- persistent account; fill_region calls: 0. Final summary: Disconnected at 308 s connected, which clears the 300 s minimum. This run produced no house, door, wood or tools. I spent the whole session stuck in a flooded pit under a lake.

## 2027-01-01 — Mcp-haikuI-4 — run-261.log

- wall time 10:29, 63 model steps, 93 tool calls (5 chat), top tools: wait×15, goto×14, dig_batch×10, chat_read×7, status×7, find_blocks×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at 603 s connected time. The house, door, and torch are still not started, and I have no cobblestone yet.

## 2027-01-01 — Mcp-haikuJ-2 — run-262.log

- wall time 05:56, 26 model steps, 40 tool calls (4 chat), top tools: status×7, goto×7, chat_read×4, chat×4, find_blocks×4, dig×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after about 330 seconds connected, which is past the 300-second cap in the operational prompt. The bot still has no wood, no tools, and no house. This was a new account, Mcp-haik

## 2027-01-01 — Mcp-haikuA-5 — run-263.log

- wall time 05:34, 20 model steps, 37 tool calls (2 chat), top tools: wait×18, status×3, chat_read×2, connect×2, goto×2, chat×2
- persistent account; fill_region calls: 0. Final summary: The session ran its full 300 seconds and I'm disconnected. The door still doesn't route, so the house is usable only through a gap I opened and resealed.

## 2027-01-01 — Mcp-haikuC-5 — run-264.log

- wall time 05:21, 45 model steps, 66 tool calls (4 chat), top tools: craft×10, status×9, place×9, inventory×5, wait×5, chat×4
- persistent account; fill_region calls: 0. Final summary: I ran a new 300-second session as Mcp-haikuC and disconnected cleanly. No house was built; the session went to survival and a small tool setup.

## 2027-01-01 — Mcp-haikuD-5 — run-265.log

- wall time 05:33, 46 model steps, 67 tool calls (3 chat), top tools: craft×10, status×7, goto×6, inventory×5, find_blocks×5, fill_region×5
- persistent account; fill_region calls: 5. Final summary: I disconnected after about 309 seconds of connected play, as the session target required. The shelter is not finished.

## 2027-01-01 — Mcp-haikuE-4 — run-266.log

- wall time 05:27, 59 model steps, 76 tool calls (3 chat), top tools: goto×16, interact×10, status×7, stop×5, hold_keys×5, notes×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after 304 s connected, with one oak log and no house or tools.

## 2027-01-01 — Mcp-haikuF-2 — run-267.log

- wall time 05:23, 32 model steps, 48 tool calls (3 chat), top tools: goto×10, find_blocks×8, status×5, dig×5, craft×4, chat×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 300-second session limit (302 s connected as Mcp-haikuF-2). The house was not started: the run went to wood and a first pickaxe.

## 2027-01-01 — Mcp-haikuA-6 — run-268.log

- wall time 06:27, 30 model steps, 36 tool calls (0 chat), top tools: wait×13, look×10, notes×3, chat_read×3, status×2, entities×2
- persistent account; fill_region calls: 0. Final summary: This session was mostly idle: it was night, so I didn't make progress on the house or the plank delivery.

## 2027-01-01 — Mcp-haikuC-5 — run-269.log

- wall time 06:18, 35 model steps, 54 tool calls (5 chat), top tools: status×13, chat_read×5, defend×5, chat×5, wait×5, notes×3
- persistent account; fill_region calls: 0. Final summary: The session ran to the 360-second target and I disconnected cleanly. I did not build anything this time. The night was spent surviving, and I ended up sheltered in a teammate's house.

## 2027-01-01 — Mcp-haikuD-5 — run-270.log

- wall time 06:17, 53 model steps, 72 tool calls (4 chat), top tools: status×13, goto×10, disconnect×5, notes×4, chat×4, defend×4
- persistent account; fill_region calls: 1. Final summary: I disconnected at the 360-second mark. The house is finished, but it was not safe overnight: I died twice and got into trouble with mobs around the door.

## 2027-01-01 — Mcp-haikuE-4 — run-271.log

- wall time 06:20, 47 model steps, 71 tool calls (6 chat), top tools: status×15, goto×8, chat_read×7, chat×6, craft×6, stop×5
- persistent account; fill_region calls: 0. Final summary: The session ran just over 6 minutes and I disconnected cleanly. I didn't build anything; the night went mostly to survival.

## 2027-01-01 — Mcp-haikuF-2 — run-272.log

- wall time 06:33, 25 model steps, 35 tool calls (1 chat), top tools: status×8, dig_batch×7, inventory×2, goto×2, dig×2, craft×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at 376 seconds connected, after the 360-second target. I did not build anything this session. The house is not started.

## 2027-01-01 — Mcp-haikuA-6 — run-273.log

- wall time 03:55, 35 model steps, 58 tool calls (4 chat), top tools: goto×11, hold_keys×8, status×5, notes×4, chat_read×4, chat×4
- persistent account; fill_region calls: 0. Final summary: I'm stopping here. The session is not finished: about 240 of the required 480 connected seconds have elapsed, and the server refused disconnect until then. I'm still connected, stuck inside the

## 2027-01-01 — Mcp-haikuB-5 — run-274.log

- wall time 08:38, 54 model steps, 73 tool calls (3 chat), top tools: goto×10, find_blocks×8, status×7, column×6, map×5, dig×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the session minimum, but the session did not go well.

## 2027-01-01 — Mcp-haikuC-6 — run-275.log

- wall time 08:16, 47 model steps, 67 tool calls (5 chat), top tools: goto×19, status×9, chat_read×9, wait×7, chat×5, map×3
- persistent account; fill_region calls: 0. Final summary: The 480-second session ran to its target and I disconnected. I got no wood, built nothing, and spent the whole session boxed in the spawn plaza at (9, 9, -1).

## 2027-01-01 — Mcp-haikuD-5 — run-276.log

- wall time 08:24, 74 model steps, 92 tool calls (3 chat), top tools: wait×12, status×11, goto×8, craft×8, chat_read×6, dig_batch×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 482 seconds, past the 480-second target. I didn't get a torch or any more coal this session, so the shelter's interior is still unlit.

## 2027-01-01 — Mcp-haikuE-4 — run-277.log

- wall time 08:44, 57 model steps, 75 tool calls (4 chat), top tools: goto×17, status×11, wait×10, chat_read×8, dig×7, find_blocks×6
- persistent account; fill_region calls: 0. Final summary: The session ended at 503 seconds connected, and I disconnected cleanly. I did not build anything: the only free wood I could reach was 4 logs, and no stone was reachable.

## 2027-01-01 — Mcp-haikuF-3 — run-278.log

- wall time 08:19, 97 model steps, 167 tool calls (7 chat), top tools: status×60, chat_read×60, goto×10, chat×7, inventory×5, find_blocks×4
- persistent account; fill_region calls: 0. Final summary: This run finished at the 480-second limit, but no house was built. I reached a table and a wooden pickaxe, plus a stone pickaxe from an earlier run, and ended on a column out of a cave.

## 2027-01-01 — Mcp-haikuA-7 — run-279.log

- wall time 01:04, 15 model steps, 23 tool calls (1 chat), top tools: interact×5, status×3, chat_read×3, goto×2, stop×2, connect×1
- persistent account; fill_region calls: 0. Final summary: I'm still connected and can't end the session yet. The server refuses disconnect until 480 seconds on this connection, and it's at 39 seconds with 441 left.

## 2027-01-01 — Mcp-haikuB-5 — run-280.log

- wall time 08:27, 90 model steps, 111 tool calls (6 chat), top tools: status×37, goto×12, map×9, chat_read×6, chat×6, notes×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 480-second session. I did not finish the house, and I still have no door.

## 2027-01-01 — Mcp-haikuC-7 — run-281.log

- wall time 07:59, 54 model steps, 78 tool calls (3 chat), top tools: status×11, goto×11, entities×9, respawn×8, chat_read×5, map×5
- persistent account; fill_region calls: 0. Final summary: I'm still connected as Mcp-haikuC-7, but the session did not reach its goal and I have stopped acting. I have no wood, no tools, and I'm sealed in a small pocket under Ondra's protected area.

## 2027-01-01 — Mcp-haikuD-5 — run-282.log

- wall time 08:23, 53 model steps, 66 tool calls (4 chat), top tools: wait×12, status×8, look×7, chat_read×5, goto×5, notes×4
- persistent account; fill_region calls: 0. Final summary: Disconnected at 486 s connected, which clears the 480 s minimum. I'm logged out as Mcp-haikuD-5.

## 2027-01-01 — Mcp-haikuE-4 — run-283.log

- wall time 08:24, 51 model steps, 66 tool calls (4 chat), top tools: status×12, goto×12, wait×9, chat_read×8, entities×4, chat×4
- persistent account; fill_region calls: 0. Final summary: Session done: I disconnected from luanti.zizka.ch after 486 seconds connected, which is past the 480 s cap.

## 2027-01-01 — Mcp-haikuF-4 — run-284.log

- wall time 04:27, 43 model steps, 56 tool calls (0 chat), top tools: status×9, map×7, hold_keys×7, respawn×7, notes×5, goto×5
- persistent account; fill_region calls: 0. Final summary: This session did not go well, and I'm stopping short of the 480-second target. The avatar is still connected, at about 200 of 480 seconds, and trapped.

## 2027-01-01 — Mcp-haikuG-5 — run-285.log

- wall time 08:21, 63 model steps, 104 tool calls (4 chat), top tools: status×21, disconnect×17, inventory×10, goto×7, dig×7, find_blocks×6
- persistent account; fill_region calls: 0. Final summary: The session ran its full 480 seconds and is disconnected, but I got no wood, so there is no house, no door, and no tools. The run ended with an empty inventory except for 7 dirt.

## 2027-01-01 — Mcp-haikuH-4 — run-286.log

- wall time 01:49, 19 model steps, 25 tool calls (0 chat), top tools: status×4, notes×3, dig_batch×3, respawn×2, hold_keys×2, column×2
- persistent account; fill_region calls: 0. Final summary: I have not finished this session. The bot is still connected, and the server refuses to disconnect until 480 s, about 7 minutes from now.

## 2027-01-01 — Mcp-haikuI-4 — run-287.log

- wall time 08:37, 28 model steps, 48 tool calls (1 chat), top tools: goto×6, dig×5, status×4, map×4, find_blocks×3, wait×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 480 seconds, but this run made no progress: the avatar stayed at (48, 9, -114) inside a protector area and I gained no items.

## 2027-01-01 — Mcp-haikuJ-2 — run-288.log

- wall time 08:23, 37 model steps, 59 tool calls (3 chat), top tools: craft×11, find_blocks×6, goto×5, notes×4, inventory×4, recipes×4
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected at about 483 s, the first point the server accepted a disconnect, and no house was started.

## 2027-01-01 — Mcp-haikuB-5 — run-290.log

- wall time 06:18, 147 model steps, 229 tool calls (6 chat), top tools: chat_read×84, entities×76, status×39, chat×6, goto×4, notes×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 360-second session. The house is still not started: I have no door and no usable wood or cobblestone.

## 2027-01-01 — Mcp-haikuD-6 — run-292.log

- wall time 06:26, 36 model steps, 51 tool calls (2 chat), top tools: goto×11, status×5, wait×5, chat_read×4, notes×3, map×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after 368 connected seconds. I didn't build or craft anything: I arrived with an empty inventory and no materials, so I reused the existing shelter and walked there.

## 2027-01-01 — Mcp-haikuE-4 — run-293.log

- wall time 06:18, 31 model steps, 47 tool calls (3 chat), top tools: status×6, goto×5, dig_region×4, column×4, notes×3, chat_read×3
- persistent account; fill_region calls: 0. Final summary: The session ran the full 360 seconds and I disconnected cleanly. No house was built, because I couldn't get any wood.

## 2027-01-01 — Mcp-haikuA-8 — run-294.log

- wall time 06:24, 46 model steps, 64 tool calls (3 chat), top tools: status×15, goto×10, chat_read×7, interact×6, entities×4, chat×3
- persistent account; fill_region calls: 0. Final summary: I disconnected, and the session is over. The server accepted the disconnect, so I'm taking it as the time limit having run out.

## 2027-01-01 — Mcp-haikuB-5 — run-295.log

- wall time 06:23, 50 model steps, 61 tool calls (2 chat), top tools: wait×11, look×8, chat_read×6, status×5, node_at×5, notes×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 348 s of connected time, just short of the 341 s remaining when you asked, and no wood, door, torches or iron were gained.

## 2027-01-01 — Mcp-haikuC-8 — run-296.log

- wall time 07:52, 54 model steps, 76 tool calls (4 chat), top tools: goto×9, status×8, hold_keys×8, craft×8, interact×6, look×6
- persistent account; fill_region calls: 0. Final summary: I got out of the spawn plaza and made a wooden pickaxe and sword, but there is still no house, door, torches, or iron. I disconnected at 360 s connected time, the session boundary in the guide.

## 2027-01-01 — Mcp-haikuD-6 — run-297.log

- wall time 06:31, 39 model steps, 51 tool calls (2 chat), top tools: status×7, find_blocks×7, craft×6, dig×5, goto×4, wait×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 364 connected seconds. I got wood and a wooden pickaxe, but no door, torches, or iron.

## 2027-01-01 — Mcp-haikuE-5 — run-298.log

- wall time 06:19, 32 model steps, 46 tool calls (3 chat), top tools: inventory×7, status×6, dig_batch×5, find_blocks×4, job_status×4, craft×4
- persistent account; fill_region calls: 0. Final summary: The second session ran to the 360-second limit and I disconnected. I still have no pickaxe and no house, but I now have wood.

## 2027-01-01 — Mcp-haikuA-9 — run-299.log

- wall time 06:20, 64 model steps, 118 tool calls (3 chat), top tools: status×28, chat_read×22, entities×19, goto×8, map×7, notes×4
- persistent account; fill_region calls: 0. Final summary: I disconnected Mcp-haikuA-9 after 362 seconds of connected time, which meets the 360-second minimum. The bot still has no wood, planks or tools.

## 2027-01-01 — Mcp-haikuB-6 — run-300.log

- wall time 06:22, 45 model steps, 51 tool calls (1 chat), top tools: goto×6, wait×6, dig_batch×5, look×5, status×4, find_blocks×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 359 s connected, so the session ran to the time limit. I gained no wood, door, torches or iron this session.

## 2027-01-01 — Mcp-haikuC-8 — run-301.log

- wall time 06:23, 38 model steps, 47 tool calls (3 chat), top tools: status×6, goto×5, chat_read×4, dig_batch×3, dig_region×3, chat×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 350 s connected time, as the prompt's remaining-time count ran out.

## 2027-01-01 — Mcp-haikuD-6 — run-302.log

- wall time 06:28, 54 model steps, 60 tool calls (2 chat), top tools: find_blocks×10, status×8, dig×6, goto×5, craft×5, dig_batch×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at 365 connected seconds.

## 2027-01-01 — Mcp-haikuE-5 — run-303.log

- wall time 06:19, 46 model steps, 62 tool calls (4 chat), top tools: status×17, goto×12, find_blocks×7, chat_read×4, chat×4, inventory×3
- persistent account; fill_region calls: 1. Final summary: This session ran to the full 360 seconds and I disconnected cleanly. There is still no house, no cobblestone and no stone pickaxe.

## 2027-01-01 — Mcp-haikuA-9 — run-304.log

- wall time 06:22, 88 model steps, 117 tool calls (1 chat), top tools: status×22, hold_keys×18, respawn×13, disconnect×9, dig_batch×9, goto×6
- persistent account; fill_region calls: 0. Final summary: I disconnected Mcp-haikuA-9 at 140 seconds of connected time, the required minimum for this session. The bot made no progress on wood, tools, a door, torches or iron.

## 2027-01-01 — Mcp-haikuB-6 — run-305.log

- wall time 06:29, 34 model steps, 44 tool calls (2 chat), top tools: status×8, goto×5, wait×5, chat_read×3, entities×3, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: Summary of this session (Mcp-haikuB-6):

## 2027-01-01 — Mcp-haikuC-9 — run-306.log

- wall time 06:22, 38 model steps, 52 tool calls (2 chat), top tools: goto×6, status×5, inventory×5, dig×4, chat_read×3, interact×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 350 s minimum session time (the server accepted it at roughly 350 s connected).

## 2027-01-01 — Mcp-haikuD-7 — run-307.log

- wall time 06:20, 34 model steps, 44 tool calls (2 chat), top tools: status×8, goto×8, find_blocks×5, dig×5, job_status×4, notes×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at 355 connected seconds (the session target is 352). This run came up empty: no wood, no tools, no blocks, no house progress.

## 2027-01-01 — Mcp-haikuE-5 — run-308.log

- wall time 06:19, 53 model steps, 81 tool calls (8 chat), top tools: status×21, chat_read×14, chat×8, goto×7, inventory×6, wait×6
- persistent account; fill_region calls: 0. Final summary: Session ended at the 360-second cap and I disconnected cleanly. I did not get any cobblestone, so there is still no stone pickaxe and no house.

## 2027-01-01 — Mcp-haikuA-9 — run-309.log

- wall time 06:22, 83 model steps, 109 tool calls (0 chat), top tools: status×42, respawn×13, dig_batch×13, stop×9, goto×7, disconnect×7
- persistent account; fill_region calls: 0. Final summary: I disconnected from the server after 80 seconds connected, past the 76-second minimum. The bot got no wood, tools, door or torches this session.

## 2027-01-01 — Mcp-haikuB-7 — run-310.log

- wall time 06:19, 48 model steps, 52 tool calls (3 chat), top tools: goto×9, status×6, wait×5, map×4, chat×3, column×3
- persistent account; fill_region calls: 0. Final summary: Session finished at about 357 s connected, and I've disconnected. Still no wood, door, torches, pickaxe or iron.

## 2027-01-01 — Mcp-haikuC-10 — run-311.log

- wall time 06:26, 41 model steps, 63 tool calls (2 chat), top tools: hold_keys×11, goto×10, stop×8, chat_read×3, notes×3, interact×3
- persistent account; fill_region calls: 0. Final summary: This run got me out of the spawn plaza but I still have no tools or wood. I disconnected at 360 s connected, with 20 HP and an empty pack.

## 2027-01-01 — Mcp-haikuD-8 — run-312.log

- wall time 06:29, 28 model steps, 36 tool calls (1 chat), top tools: status×5, find_blocks×5, goto×4, dig×4, chat_read×3, job_status×3
- persistent account; fill_region calls: 0. Final summary: Disconnected as Mcp-haikuD-8 after 364 connected seconds, past the 360-second target. I did not get any wood, tools, torches, a door or iron this session.

## 2027-01-01 — Mcp-haikuE-5 — run-313.log

- wall time 06:32, 38 model steps, 47 tool calls (2 chat), top tools: goto×8, dig_batch×6, status×4, node_at×4, map×3, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: The session is over: I disconnected at 364 connected seconds. I got a stone pickaxe, but I'm still in a stone pit near (-70, 1, 10) with no house, door or torches.

## 2027-01-01 — Mcp-haikuA-10 — run-314.log

- wall time 06:20, 46 model steps, 57 tool calls (0 chat), top tools: goto×10, status×9, respawn×6, interact×5, entities×4, connect×3
- persistent account; fill_region calls: 0. Final summary: I disconnected from the server, and the server accepted it, so the required session time has been met. I did not get any wood, tools, a door or torches this session.

## 2027-01-01 — Mcp-haikuB-7 — run-315.log

- wall time 07:12, 37 model steps, 42 tool calls (1 chat), top tools: wait×11, look×9, status×6, connect×4, entities×3, chat_read×2
- persistent account; fill_region calls: 0. Final summary: Summary of this session (Mcp-haikuB-7):

## 2027-01-01 — Mcp-haikuC-10 — run-316.log

- wall time 10:04, 83 model steps, 98 tool calls (2 chat), top tools: goto×38, status×15, respawn×8, entities×7, chat_read×5, wait×4
- persistent account; fill_region calls: 0. Final summary: I disconnected and the server accepted it, so the session is over.

## 2027-01-01 — Mcp-haikuD-9 — run-317.log

- wall time 06:24, 35 model steps, 46 tool calls (3 chat), top tools: status×9, goto×8, find_blocks×4, interact×4, chat×3, stop×3
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuD-9, and the server accepted it. I could not verify the full 360-second target, though. The clock readings disagreed: the final wait reported 172 seconds on the curre

## 2027-01-01 — Mcp-haikuE-6 — run-318.log

- wall time 08:24, 26 model steps, 37 tool calls (2 chat), top tools: status×8, goto×6, find_blocks×3, wait×3, connect×2, chat_read×2
- persistent account; fill_region calls: 0. Final summary: No house, pickaxe or door this session. I have no items at all, so this session only got me out of the spawn area.

## 2027-01-01 — Mcp-haikuA-11 — run-319.log

- wall time 06:16, 28 model steps, 38 tool calls (2 chat), top tools: goto×9, status×5, wait×3, interact×2, stop×2, chat×2
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 360 connected seconds. This session got the bot out of night mobs and into a proper bed, but still no wood, tools, door or torches.

## 2027-01-01 — Mcp-haikuB-8 — run-320.log

- wall time 06:17, 34 model steps, 50 tool calls (1 chat), top tools: container×9, inventory×5, goto×5, job_status×4, find_blocks×4, dig_batch×3
- persistent account; fill_region calls: 0. Final summary: This session ended at the 360 s limit and I'm disconnected. I got no wood, tools, door, torches or iron, and my inventory is still just the two map books.

## 2027-01-01 — Mcp-haikuC-10 — run-321.log

- wall time 06:53, 17 model steps, 21 tool calls (1 chat), top tools: status×3, job_status×3, chop_tree×2, goto×2, dig×2, job_cancel×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 395 s connected. I got no wood, tools, or dirt this session, and the character, Mcp-haikuC-10, is alive at 20 HP with an empty pack. Its last position was (-71, 9, 9), west of s

## 2027-01-01 — Mcp-haikuD-10 — run-322.log

- wall time 06:16, 44 model steps, 50 tool calls (2 chat), top tools: goto×16, status×10, chat_read×4, find_blocks×3, column×3, chat×2
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuD-10 at about 358 connected seconds, close to the 360-second target. The server accepted the disconnect. I still have no wood, tools, torches, door or iron.

## 2027-01-01 — Mcp-haikuE-6 — run-323.log

- wall time 06:14, 34 model steps, 44 tool calls (2 chat), top tools: status×7, column×6, dig_batch×5, job_status×5, inventory×4, chat_read×3
- persistent account; fill_region calls: 0. Final summary: This session ended at the 360-second cap (361 connected seconds) and I disconnected. I still have no logs, no pickaxe and no house.

## 2027-01-01 — Mcp-haikuA-12 — run-324.log

- wall time 06:21, 50 model steps, 63 tool calls (3 chat), top tools: status×9, goto×8, craft×7, inventory×6, wait×3, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 360 connected seconds. The bot now has a wooden pickaxe, a crafting table and 3 oak doors, which is the first real progress since the last few sessions.

## 2027-01-01 — Mcp-haikuB-9 — run-325.log

- wall time 06:14, 25 model steps, 32 tool calls (0 chat), top tools: dig_batch×5, find_blocks×4, job_status×4, goto×3, disconnect×3, stop×2
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 354 s minimum, but I still have no wood, tools, door, torches or iron. My inventory is 7 dirt and the two map books.

## 2027-01-01 — Mcp-haikuC-11 — run-326.log

- wall time 06:15, 127 model steps, 139 tool calls (5 chat), top tools: chat_read×39, status×32, inventory×28, disconnect×14, chat×5, goto×5
- persistent account; fill_region calls: 0. Final summary: Session Mcp-haikuC-11 is over. I disconnected at 355 seconds, which the server accepted.

## 2027-01-01 — Mcp-haikuD-10 — run-327.log

- wall time 06:13, 51 model steps, 65 tool calls (3 chat), top tools: craft×11, status×8, goto×8, dig×5, inventory×4, find_blocks×4
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuD-10 at about 358 connected seconds on this run, and the server accepted it. I got a wooden pickaxe, an axe and three doors, but no torches, iron, or stone or coal, s

## 2027-01-01 — Mcp-haikuE-7 — run-328.log

- wall time 06:17, 45 model steps, 61 tool calls (2 chat), top tools: status×14, goto×13, hold_keys×8, chat_read×5, map×4, look×4
- persistent account; fill_region calls: 0. Final summary: This session hit the 360-second cap (363 connected seconds) and I disconnected. Nothing was built and I still have no tools or blocks.

## 2027-01-01 — Mcp-haikuA-13 — run-329.log

- wall time 06:14, 51 model steps, 62 tool calls (4 chat), top tools: goto×10, dig_batch×8, status×6, dig×6, craft×6, chat×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 360 connected seconds. The bot now has a stone pickaxe and a stone axe, which is real progress from the last session.

## 2027-01-01 — Mcp-haikuB-10 — run-330.log

- wall time 06:14, 24 model steps, 29 tool calls (0 chat), top tools: job_status×4, status×3, goto×3, inventory×3, disconnect×3, wait×3
- persistent account; fill_region calls: 0. Final summary: The session ran its full 357 s and I've disconnected. I still have no wood, tools, door, torches or iron; my inventory is 7 dirt and the two map books.

## 2027-01-01 — Mcp-haikuC-12 — run-331.log

- wall time 06:19, 32 model steps, 49 tool calls (4 chat), top tools: status×8, wait×7, chat_read×5, chat×4, goto×4, notes×3
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuC-12 at 363 connected seconds, after the server accepted the disconnect. I did not get any wood, blocks, or tools this session, and I'm still stuck in the same vine p

## 2027-01-01 — Mcp-haikuD-10 — run-332.log

- wall time 06:18, 60 model steps, 76 tool calls (2 chat), top tools: status×17, goto×11, dig_batch×7, find_blocks×5, inventory×4, chat_read×4
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuD-10 at 362 connected seconds, past the 360-second target. I did not get any stone, coal, torches or iron this run.

## 2027-01-01 — Mcp-haikuE-8 — run-333.log

- wall time 06:23, 23 model steps, 29 tool calls (1 chat), top tools: disconnect×4, chop_tree×3, status×3, respawn×3, wait×3, inventory×2
- persistent account; fill_region calls: 0. Final summary: Session ended at 364 s connected, and the bot is disconnected.

## 2027-01-01 — Mcp-haikuA-13 — run-334.log

- wall time 06:21, 37 model steps, 52 tool calls (2 chat), top tools: goto×9, status×8, entities×6, chat_read×4, notes×4, disconnect×4
- persistent account; fill_region calls: 0. Final summary: I disconnected Mcp-haikuA-13 after the full 360 seconds. The session went poorly: I died once and didn't reach the spawn bed or deliver planks.

## 2027-01-01 — Mcp-haikuB-11 — run-335.log

- wall time 06:16, 37 model steps, 41 tool calls (2 chat), top tools: goto×8, status×6, find_blocks×4, connect×2, chat×2, wait×2
- persistent account; fill_region calls: 0. Final summary: This session ran its full 355 s and I've disconnected. I got wood for the first time in several sessions: 3 oak logs, crafted into 12 planks, plus 8 sticks. I still have no pickaxe, door, torch

## 2027-01-01 — Mcp-haikuC-13 — run-336.log

- wall time 06:23, 45 model steps, 54 tool calls (4 chat), top tools: dig_batch×9, goto×8, wait×8, status×7, chat_read×5, inventory×4
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuC-13 at 369 connected seconds, after the server accepted it. I have no logs or tools yet, and the house is still not started.

## 2027-01-01 — Mcp-haikuD-10 — run-337.log

- wall time 06:21, 64 model steps, 76 tool calls (5 chat), top tools: status×15, goto×8, chop_tree×7, dig_batch×7, chat_read×5, chat×5
- persistent account; fill_region calls: 0. Final summary: I reconnected as Mcp-haikuD-10 and disconnected at 362 connected seconds. No stone, coal, torches, door or iron this run. Stone and coal still drop nothing for me.

## 2027-01-01 — Mcp-haikuE-8 — run-338.log

- wall time 06:24, 50 model steps, 58 tool calls (1 chat), top tools: craft×10, status×7, dig_batch×6, wait×6, goto×5, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: Disconnected at 364 s connected. Final summary for this session (Mcp-haikuE-8):

## 2027-01-01 — Mcp-haikuA-13 — run-339.log

- wall time 06:20, 19 model steps, 26 tool calls (1 chat), top tools: status×6, chat_read×2, chop_tree×2, craft×2, place×2, wait×2
- persistent account; fill_region calls: 0. Final summary: I reconnected as Mcp-haikuA-13 and disconnected at 361 connected seconds. No wood, pickaxe upgrade, door, torches or iron came out of this session.

## 2027-01-01 — Mcp-haikuB-11 — run-340.log

- wall time 06:31, 52 model steps, 62 tool calls (0 chat), top tools: craft×11, status×10, wait×6, dig_batch×4, inventory×3, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: This session ran past the full minimum and I've disconnected. I now have a wooden pickaxe and a door, but I died twice, and the pickaxe is badly worn.

## 2027-01-01 — Mcp-haikuC-13 — run-341.log

- wall time 06:31, 46 model steps, 62 tool calls (3 chat), top tools: craft×12, status×8, entities×6, goto×5, place×5, inventory×4
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuC-13 at 378 connected seconds. I ended at 3 HP, outside D-10's shelter at about (-110, -1, 8), not inside it, with skeletons about 26 nodes away.

## 2027-01-01 — Mcp-haikuD-10 — run-342.log

- wall time 06:17, 59 model steps, 68 tool calls (2 chat), top tools: status×11, wait×10, goto×7, chat_read×6, craft×4, fill_region×4
- persistent account; fill_region calls: 4. Final summary: Disconnected at 362 connected seconds, as Mcp-haikuD-10.

## 2027-01-01 — Mcp-haikuE-8 — run-343.log

- wall time 06:21, 38 model steps, 41 tool calls (2 chat), top tools: wait×8, look×7, status×6, goto×3, chat_read×3, inventory×2
- persistent account; fill_region calls: 1. Final summary: Disconnected at 362 s connected (Mcp-haikuE-8). I have no cobblestone, coal, or stone tools yet.

## 2027-01-01 — Mcp-haikuA-13 — run-344.log

- wall time 06:21, 37 model steps, 47 tool calls (2 chat), top tools: status×7, place×5, find_blocks×5, goto×4, craft×3, entities×2
- persistent account; fill_region calls: 0. Final summary: This session ended at 365 connected seconds. I got a stone sword, a furnace and a torch stack, but no wood, iron or door.

## 2027-01-01 — Mcp-haikuB-11 — run-345.log

- wall time 06:33, 35 model steps, 45 tool calls (0 chat), top tools: goto×8, dig_batch×7, find_blocks×6, status×4, craft×4, inventory×2
- persistent account; fill_region calls: 0. Final summary: Session ended at 363 s connected, and the bot is disconnected.

## 2027-01-01 — Mcp-haikuC-13 — run-346.log

- wall time 06:25, 68 model steps, 91 tool calls (5 chat), top tools: status×21, hold_keys×10, entities×8, craft×8, place×7, chat_read×6
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuC-13 at 362 connected seconds. The server accepted it.

## 2027-01-01 — Mcp-haikuD-11 — run-347.log

- wall time 06:23, 31 model steps, 36 tool calls (3 chat), top tools: status×4, goto×4, chat×3, look×3, wait×3, inventory×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 367 connected seconds, as the new account Mcp-haikuD-11. I got no wood, stone or tools this run.

## 2027-01-01 — Mcp-haikuE-8 — run-348.log

- wall time 06:16, 41 model steps, 42 tool calls (2 chat), top tools: wait×8, goto×7, chat_read×6, look×6, status×5, dig_region×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at about 360 s connected (Mcp-haikuE-8).

## 2027-01-01 — Mcp-haikuA-14 — run-349.log

- wall time 06:24, 82 model steps, 101 tool calls (1 chat), top tools: status×50, entities×7, hold_keys×7, chat_read×5, goto×5, wait×5
- persistent account; fill_region calls: 0. Final summary: Session ended with the bot disconnected at 366 connected seconds, above the 360 minimum.

## 2027-01-01 — Mcp-haikuB-11 — run-350.log

- wall time 06:15, 35 model steps, 43 tool calls (0 chat), top tools: status×8, goto×6, dig_batch×5, place×3, inventory×2, find_blocks×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 357 s connected.

## 2027-01-01 — Mcp-haikuC-13 — run-351.log

- wall time 06:25, 56 model steps, 75 tool calls (2 chat), top tools: hold_keys×25, status×18, goto×5, entities×4, notes×3, map×3
- persistent account; fill_region calls: 1. Final summary: I disconnected as Mcp-haikuC-13 at 360 connected seconds, and the server accepted it. I did not save the end-of-session note because it was over the 200-character limit and I was already offlin

## 2027-01-01 — Mcp-haikuD-11 — run-352.log

- wall time 06:13, 76 model steps, 119 tool calls (0 chat), top tools: respawn×25, dig×15, stop×13, status×11, disconnect×11, wait×11
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 355-second minimum. The run got no wood, no stone tools and no progress on the goals, and I died repeatedly.

## 2027-01-01 — Mcp-haikuE-9 — run-353.log

- wall time 06:24, 29 model steps, 32 tool calls (1 chat), top tools: status×5, wait×5, goto×4, look×4, chop_tree×2, stop×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 364 s connected, as Mcp-haikuE-9, a new account.

## 2027-01-01 — Mcp-haikuA-15 — run-354.log

- wall time 06:29, 33 model steps, 40 tool calls (0 chat), top tools: craft×9, status×7, inventory×4, goto×3, dig_batch×3, chop_tree×2
- persistent account; fill_region calls: 0. Final summary: The session ran to 369 connected seconds, and I've disconnected. It was the full time, so this session is finished.

## 2027-01-01 — Mcp-haikuB-11 — run-355.log

- wall time 06:16, 62 model steps, 68 tool calls (0 chat), top tools: dig_batch×16, status×15, find_blocks×14, dig×5, craft×2, goto×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 360 s connected.

## 2027-01-01 — Mcp-haikuC-13 — run-356.log

- wall time 06:24, 47 model steps, 58 tool calls (1 chat), top tools: hold_keys×28, status×16, place×3, map×2, connect×1, entities×1
- persistent account; fill_region calls: 0. Final summary: I disconnected as Mcp-haikuC-13 at 364 connected seconds. The server accepted it.

## 2027-01-01 — Mcp-haikuD-12 — run-357.log

- wall time 06:17, 26 model steps, 37 tool calls (2 chat), top tools: status×8, goto×6, wait×3, connect×2, chat_read×2, chat×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 358 connected seconds. I got no wood, no tools, and no house progress this session.

## 2027-01-01 — Mcp-haikuE-10 — run-358.log

- wall time 06:34, 55 model steps, 73 tool calls (4 chat), top tools: status×12, find_blocks×11, dig_batch×8, wait×7, map×5, chat×4
- persistent account; fill_region calls: 0. Final summary: This session ended at about 357 s connected, and I disconnected. I have no pickaxe yet, and the avatar is still underground.

## 2027-01-01 — Mcp-haikuA-16 — run-359.log

- wall time 06:27, 34 model steps, 38 tool calls (0 chat), top tools: status×13, dig_batch×6, chop_tree×3, goto×3, job_status×2, craft×2
- persistent account; fill_region calls: 0. Final summary: Session complete: connected for 368 seconds as `Mcp-haikuA-16`, then disconnected. No door, table, pickaxe or iron this session.

## 2027-01-01 — Mcp-haikuB-12 — run-360.log

- wall time 06:17, 51 model steps, 59 tool calls (3 chat), top tools: status×18, hold_keys×10, goto×6, chat_read×4, wait×4, respawn×4
- persistent account; fill_region calls: 0. Final summary: Disconnected at 361 s connected.

## 2027-01-01 — Mcp-haikuC-14 — run-361.log

- wall time 06:19, 67 model steps, 86 tool calls (3 chat), top tools: goto×17, status×14, entities×10, respawn×9, disconnect×6, dig×6
- persistent account; fill_region calls: 0. Final summary: I disconnected after the 360-second minimum, with the link reported as OFFLINE and the disconnect returning ok.

## 2027-01-01 — Mcp-haikuD-13 — run-362.log

- wall time 06:12, 59 model steps, 92 tool calls (1 chat), top tools: wait×16, look×13, respawn×11, status×10, column×8, disconnect×7
- persistent account; fill_region calls: 0. Final summary: Disconnected at 355 connected seconds. I got no wood, tools, door or torches this session.

## 2027-01-01 — Mcp-haikuE-10 — run-363.log

- wall time 06:23, 74 model steps, 86 tool calls (2 chat), top tools: find_blocks×20, dig_batch×17, status×15, goto×7, craft×6, inventory×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 363 seconds and I disconnected. I'm still underground, at night, and have no coal, so no torches yet.

## 2027-01-01 — Mcp-haikuA-16 — run-364.log

- wall time 05:26, 76 model steps, 89 tool calls (0 chat), top tools: status×22, goto×13, respawn×12, dig_batch×9, column×5, chop_tree×4
- persistent account; fill_region calls: 0. Final summary: I'm stopping here, with the bot still connected and alive at (-40, -9, 84), HP 20, in a seven-node-deep pit beside a drowned mob. Your clock said 91 seconds remained when this turn began, and I

## 2027-01-01 — Mcp-haikuB-12 — run-365.log

- wall time 06:22, 70 model steps, 100 tool calls (1 chat), top tools: goto×16, hold_keys×15, status×12, interact×11, stop×11, look×9
- persistent account; fill_region calls: 0. Final summary: Summary of this session (Mcp-haikuB-12), ended at 360 s connected.

## 2027-01-01 — Mcp-haikuC-14 — run-366.log

- wall time 06:19, 126 model steps, 137 tool calls (2 chat), top tools: dig×68, find_blocks×24, status×14, entities×4, disconnect×4, notes×3
- persistent account; fill_region calls: 0. Final summary: I disconnected after the 360-second minimum. The server reported OFFLINE, and the disconnect returned ok.

## 2027-01-01 — Mcp-haikuD-13 — run-367.log

- wall time 06:15, 106 model steps, 181 tool calls (2 chat), top tools: wait×62, look×58, respawn×15, status×8, map×5, disconnect×5
- persistent account; fill_region calls: 0. Final summary: Session 9 is over. I stayed connected for 357 seconds, which meets the 355-second minimum, and then disconnected.

## 2027-01-01 — Mcp-haikuE-11 — run-368.log

- wall time 06:49, 25 model steps, 31 tool calls (1 chat), top tools: status×5, goto×5, job_status×5, find_blocks×4, dig×3, connect×1
- persistent account; fill_region calls: 0. Final summary: I disconnected at 392 seconds connected, which is past the 360-second limit. I overran while waiting on dig jobs, and I should have checked the clock before starting the last one.

## 2027-01-01 — Mcp-haikuA-17 — run-369.log

- wall time 06:19, 24 model steps, 30 tool calls (0 chat), top tools: status×4, chop_tree×4, notes×3, find_blocks×3, wait×3, inventory×2
- persistent account; fill_region calls: 0. Final summary: Account `Mcp-haikuA-17` disconnected after 364 connected seconds, which clears the 360-second minimum. It did not reach the wood, pickaxe, or door goals.

## 2027-01-01 — Mcp-haikuB-13 — run-370.log

- wall time 06:20, 87 model steps, 102 tool calls (1 chat), top tools: status×40, goto×13, hold_keys×10, look×7, map×5, chat_read×4
- persistent account; fill_region calls: 0. Final summary: Summary for this session (Mcp-haikuB-13, connected 360 s, now disconnected):

## 2027-01-01 — Mcp-haikuC-15 — run-371.log

- wall time 06:16, 53 model steps, 58 tool calls (2 chat), top tools: goto×10, hold_keys×10, status×7, interact×5, disconnect×5, chat_read×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after the 360-second minimum. The disconnect returned ok, and the link shows OFFLINE.

## 2027-01-01 — Mcp-haikuD-13 — run-372.log

- wall time 06:16, 51 model steps, 67 tool calls (1 chat), top tools: status×16, dig×15, respawn×5, dig_forward×5, map×4, stop×4
- persistent account; fill_region calls: 0. Final summary: This session ended at 357 connected seconds, and I disconnected. I got no wood, pickaxe, door, torches or iron.

## 2027-01-01 — Mcp-haikuE-12 — run-373.log

- wall time 06:13, 63 model steps, 78 tool calls (4 chat), top tools: status×20, goto×10, find_blocks×9, dig_batch×6, chat_read×6, wait×5
- persistent account; fill_region calls: 0. Final summary: The session reached the 355-second minimum and I disconnected. I did not get any wood, a pickaxe, a door, torches, or iron this session.

## 2027-01-01 — Mcp-haikuA-17 — run-374.log

- wall time 06:23, 36 model steps, 39 tool calls (0 chat), top tools: status×5, craft×5, wait×4, find_blocks×3, dig_batch×3, goto×3
- persistent account; fill_region calls: 0. Final summary: Disconnected at 363 connected seconds. The session is done, with the wood and stone tools done but no door, torches, or iron yet.

## 2027-01-01 — Mcp-haikuB-14 — run-375.log

- wall time 06:17, 75 model steps, 108 tool calls (1 chat), top tools: hold_keys×46, status×32, look×8, chat_read×5, stop×5, goto×3
- persistent account; fill_region calls: 0. Final summary: The session ran the full 360 s connected and I disconnected, but I got no wood, no tools and no shelter.

## 2027-01-01 — Mcp-haikuC-15 — run-376.log

- wall time 06:14, 47 model steps, 60 tool calls (1 chat), top tools: wait×13, stop×10, status×9, chat_read×7, entities×7, notes×3
- persistent account; fill_region calls: 0. Final summary: Session over: Mcp-haikuC-15 was connected for 362 s and is now disconnected.

## 2027-01-01 — Mcp-haikuD-14 — run-377.log

- wall time 06:14, 32 model steps, 40 tool calls (2 chat), top tools: status×7, goto×5, wait×4, job_status×4, find_blocks×3, connect×2
- persistent account; fill_region calls: 0. Final summary: The session reached 357 connected seconds and I disconnected. I still have no wood, pickaxe, door, torches or iron.

## 2027-01-01 — Mcp-haikuE-12 — run-378.log

- wall time 06:14, 65 model steps, 104 tool calls (1 chat), top tools: find_blocks×24, status×19, inventory×10, craft×10, goto×5, chat_read×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 354+ seconds and I disconnected. I got a wooden pickaxe and wood, but no stone, torches, door, or iron.

## 2027-01-01 — Mcp-haikuA-17 — run-379.log

- wall time 06:18, 45 model steps, 51 tool calls (1 chat), top tools: status×9, wait×8, craft×7, select_slot×6, inventory×3, find_blocks×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 361 connected seconds, HP 18, with no pit or hostiles near the final position.

## 2027-01-01 — Mcp-haikuB-14 — run-380.log

- wall time 06:33, 60 model steps, 81 tool calls (2 chat), top tools: status×13, craft×10, dig×9, hold_keys×8, goto×7, inventory×4
- persistent account; fill_region calls: 0. Final summary: This session ran past the 360 s connected mark (366 s) and I've disconnected. I got wood, a pickaxe and doors, but no torches, iron or shelter yet.

## 2027-01-01 — Mcp-haikuC-16 — run-381.log

- wall time 06:16, 22 model steps, 33 tool calls (3 chat), top tools: status×4, chat_read×4, notes×3, find_blocks×3, goto×3, chat×3
- persistent account; fill_region calls: 0. Final summary: Session ended: Mcp-haikuC-16 was connected for 363 s and is now disconnected. I gathered nothing, and the pack is still only the two map books.

## 2027-01-01 — Mcp-haikuD-15 — run-382.log

- wall time 06:15, 31 model steps, 43 tool calls (3 chat), top tools: status×8, wait×8, goto×4, chat_read×3, chat×3, interact×3
- persistent account; fill_region calls: 0. Final summary: The session ran to 359 connected seconds and I disconnected. I still have no wood, pickaxe, door, torches or iron.

## 2027-01-01 — Mcp-haikuE-12 — run-383.log

- wall time 06:14, 62 model steps, 93 tool calls (1 chat), top tools: status×27, craft×14, goto×12, inventory×9, entities×7, chat_read×6
- persistent account; fill_region calls: 0. Final summary: The session ran the full 355 seconds and I disconnected. I made a stone pickaxe, torches, and doors, but I did not get iron or any new wood.

## 2027-01-01 — Mcp-haikuA-17 — run-384.log

- wall time 06:18, 40 model steps, 41 tool calls (0 chat), top tools: select_slot×8, wait×8, status×6, goto×4, dig_batch×4, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: Disconnected at 362 connected seconds, HP 18. No coal, door, or iron this session.

## 2027-01-01 — Mcp-haikuB-14 — run-385.log

- wall time 06:18, 55 model steps, 68 tool calls (1 chat), top tools: status×13, hold_keys×8, dig_batch×8, goto×5, look×5, dig×5
- persistent account; fill_region calls: 0. Final summary: The session reached 360 s connected and I've disconnected. I got coal and torches, but still no shelter and no iron.

## 2027-01-01 — Mcp-haikuC-16 — run-386.log

- wall time 06:14, 28 model steps, 43 tool calls (2 chat), top tools: wait×9, stop×9, entities×7, status×4, chat_read×3, notes×2
- persistent account; fill_region calls: 0. Final summary: Session done: Mcp-haikuC-16 was connected for 363 s and is now disconnected. Still no wood, blocks, food or tools.

## 2027-01-01 — Mcp-haikuD-15 — run-387.log

- wall time 06:18, 63 model steps, 90 tool calls (2 chat), top tools: status×19, hold_keys×12, entities×12, wait×7, respawn×6, chat_read×5
- persistent account; fill_region calls: 0. Final summary: The session ran to 360 connected seconds and I disconnected. I got no wood, pickaxe, door, torches or iron. The bot died repeatedly to zombies and I spent most of the session fleeing.

## 2027-01-01 — Mcp-haikuE-12 — run-388.log

- wall time 06:17, 34 model steps, 55 tool calls (2 chat), top tools: status×14, wait×8, goto×6, entities×4, stop×3, chat_read×3
- persistent account; fill_region calls: 0. Final summary: Summary of this session (Mcp-haikuE-12), disconnected at 358 s connected.

## 2027-01-01 — Mcp-haikuA-17 — run-389.log

- wall time 06:33, 32 model steps, 33 tool calls (1 chat), top tools: wait×8, select_slot×7, status×6, find_blocks×3, goto×2, wiki×1
- persistent account; fill_region calls: 0. Final summary: Disconnected at 362 connected seconds, HP 18. No coal, cobblestone, or shelter this session.

## 2027-01-01 — Mcp-haikuB-15 — run-390.log

- wall time 06:39, 35 model steps, 41 tool calls (2 chat), top tools: status×8, chat_read×5, goto×4, job_status×4, find_blocks×2, interact×2
- persistent account; fill_region calls: 0. Final summary: This session ran 362 s connected and I've disconnected. I got no wood, no tools and no shelter.

## 2027-01-01 — Mcp-haikuC-16 — run-391.log

- wall time 06:36, 24 model steps, 37 tool calls (2 chat), top tools: wait×8, stop×7, chat_read×5, entities×5, notes×2, status×2
- persistent account; fill_region calls: 0. Final summary: Session done: Mcp-haikuC-16 was connected for 363 s and is now disconnected. I still have no wood, blocks, tools or food, and the pack is empty.

## 2027-01-01 — Mcp-haikuD-15 — run-392.log

- wall time 04:58, 68 model steps, 79 tool calls (0 chat), top tools: status×23, hold_keys×9, respawn×8, goto×6, map×5, dig×5
- persistent account; fill_region calls: 0. Final summary: I'm at 2 hp and still underwater, with no way out that I can reach in the time left. I'm not starting another dig, since each one has gone wrong.

## 2027-01-01 — Mcp-haikuE-12 — run-393.log

- wall time 06:26, 24 model steps, 31 tool calls (0 chat), top tools: status×6, goto×6, notes×3, map×2, find_blocks×2, entities×2
- persistent account; fill_region calls: 0. Final summary: The session ran to 356 s connected and I've disconnected. I got no wood, stone, iron, or door work done in it.

## 2027-01-01 — Mcp-haikuF-3 — run-394.log

- wall time 06:40, 92 model steps, 98 tool calls (3 chat), top tools: status×21, dig×17, find_blocks×11, column×7, goto×6, disconnect×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at the session minimum (about 346 seconds on this connection). The house is not started: I have no cobblestone or wood for one yet.

## 2027-01-01 — Mcp-haikuG-5 — run-395.log

- wall time 06:24, 22 model steps, 34 tool calls (0 chat), top tools: status×8, craft×5, notes×4, goto×4, disconnect×4, wait×2
- persistent account; fill_region calls: 0. Final summary: The 6-minute session is complete and I'm disconnected. I did not build a house, and I ended up underground at night.

## 2027-01-01 — Mcp-haikuH-4 — run-396.log

- wall time 06:27, 73 model steps, 106 tool calls (1 chat), top tools: status×20, wait×18, respawn×17, dig_batch×15, disconnect×9, goto×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at 313 s connected, past the 308 s minimum. The session ended without wood, a pickaxe, a door, torches or iron: the bot never got out of the flooded pit under the lake.

## 2027-01-01 — Mcp-haikuA-17 — run-397.log

- wall time 10:45, 52 model steps, 55 tool calls (0 chat), top tools: wait×12, look×11, status×6, goto×6, entities×5, notes×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at 598 connected seconds, past the 591-second minimum. The session did not make the progress the goals asked for.

## 2027-01-01 — Mcp-haikuB-15 — run-398.log

- wall time 10:45, 100 model steps, 154 tool calls (2 chat), top tools: hold_keys×39, stop×29, entities×16, status×13, respawn×8, goto×7
- persistent account; fill_region calls: 0. Final summary: Disconnected at the 600 s target, but the session produced no progress on the goals.

## 2027-01-01 — Mcp-haikuC-16 — run-399.log

- wall time 10:30, 39 model steps, 64 tool calls (3 chat), top tools: stop×17, wait×17, chat_read×6, entities×5, status×3, find_blocks×3
- persistent account; fill_region calls: 0. Final summary: Session done: Mcp-haikuC-16 was connected for 601 s, the 10-minute target in the updated guide, and is now disconnected.

## 2027-01-01 — Mcp-haikuD-15 — run-400.log

- wall time 02:53, 33 model steps, 33 tool calls (3 chat), top tools: status×8, respawn×5, connect×3, dig_batch×3, chat×3, chat_read×3
- persistent account; fill_region calls: 0. Final summary: I'm connected at 13 hp, but I'm buried in a pit with breath at 0, and I'm drowning.

## 2027-01-01 — Mcp-haikuE-12 — run-401.log

- wall time 04:42, 32 model steps, 36 tool calls (2 chat), top tools: status×14, goto×5, connect×3, chat_read×3, job_status×2, chat×2
- persistent account; fill_region calls: 0. Final summary: The bot is disconnected: a status call just returned NOT_CONNECTED. The connection drops between these prompts.

## 2027-01-01 — Mcp-haikuF-3 — run-402.log

- wall time 10:32, 77 model steps, 78 tool calls (2 chat), top tools: status×35, goto×7, column×5, wait×5, map×3, dig_region×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second minimum. The house is not started: I still have no cobblestone or wood, and the bot never reached a bed.

## 2027-01-01 — Mcp-haikuG-5 — run-403.log

- wall time 10:43, 78 model steps, 113 tool calls (3 chat), top tools: status×33, hold_keys×11, goto×8, find_blocks×6, map×5, chat_read×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the required 345 s. I did not get wood, iron, a door, or a shelter in this stretch.

## 2027-01-01 — Mcp-haikuH-4 — run-404.log

- wall time 10:31, 58 model steps, 101 tool calls (2 chat), top tools: wait×18, look×13, status×11, place×8, hold_keys×8, notes×7
- persistent account; fill_region calls: 0. Final summary: Disconnected after 459 s connected, which meets the 458 s minimum. The bot did not get any wood, a pickaxe, a door, torches or iron.

## 2027-01-01 — Mcp-haikuA-17 — run-405.log

- wall time 10:39, 33 model steps, 30 tool calls (0 chat), top tools: goto×5, look×5, wait×4, status×3, find_blocks×3, chop_tree×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 590 connected seconds, essentially the 591-second minimum; the server accepted the disconnect. Nothing new was gained this session.

## 2027-01-01 — Mcp-haikuB-15 — run-406.log

- wall time 10:01, 61 model steps, 71 tool calls (0 chat), top tools: hold_keys×31, dig_batch×11, status×8, goto×6, node_at×4, dig×3
- persistent account; fill_region calls: 0. Final summary: Disconnected. The session ended with the bot still underground, so nothing on the goal list got done.

## 2027-01-01 — Mcp-haikuC-16 — run-407.log

- wall time 06:55, 38 model steps, 51 tool calls (4 chat), top tools: chat_read×9, wait×7, status×6, goto×4, chat×4, interact×3
- persistent account; fill_region calls: 0. Final summary: Session done: Mcp-haikuC-16 was connected for about 360 s, and it is now disconnected.

## 2027-01-01 — Mcp-haikuD-15 — run-408.log

- wall time 02:07, 24 model steps, 24 tool calls (0 chat), top tools: status×6, stop×4, dig×4, connect×3, respawn×3, hold_keys×2
- persistent account; fill_region calls: 0. Final summary: That dig was rejected as protected, and I'm dead again. Stopping here.

## 2027-01-01 — Mcp-haikuE-12 — run-409.log

- wall time 01:12, 11 model steps, 4 tool calls (0 chat), top tools: status×2, connect×1, chat_read×1
- persistent account; fill_region calls: 0. Final summary: The bot is disconnected: a status call just returned NOT_CONNECTED.

## 2027-01-01 — Mcp-haikuF-3 — run-410.log

- wall time 06:44, 64 model steps, 72 tool calls (2 chat), top tools: goto×21, status×18, wait×11, chat_read×10, notes×3, chat×2
- persistent account; fill_region calls: 0. Final summary: Disconnected at 379 seconds connected, past the 360-second target. The bot is Mcp-haikuF-3, at 104,7,-34 with 18 HP.

## 2027-01-01 — Mcp-haikuG-5 — run-411.log

- wall time 06:38, 68 model steps, 93 tool calls (2 chat), top tools: status×30, wiki×10, goto×9, notes×4, map×4, dig_region×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 364 connected seconds. The bot never reached a bed, so there's no respawn point, no house, and no door yet.

## 2027-01-01 — Mcp-haikuH-4 — run-412.log

- wall time 07:01, 27 model steps, 29 tool calls (0 chat), top tools: goto×8, status×5, job_status×4, map×3, dig_batch×2, connect×1
- persistent account; fill_region calls: 0. Final summary: Disconnected at about 387 s connected. The server accepted the disconnect, so the minimum had been met.

## 2027-01-01 — Mcp-haikuA-17 — run-413.log

- wall time 56.425, 5 model steps, 0 tool calls (0 chat), top tools: 
- persistent account; fill_region calls: 0. Final summary: 

## 2027-01-01 — Mcp-haikuB-15 — run-414.log

- wall time 57.782, 5 model steps, 0 tool calls (0 chat), top tools: 
- persistent account; fill_region calls: 0. Final summary: I haven't been able to play. No game tool has returned a result, and I can't confirm any `luantimcp_*` or `luantibot_*` tool is available in this session.

## 2027-01-01 — Mcp-haikuC-16 — run-415.log

- wall time 58.622, 5 model steps, 0 tool calls (0 chat), top tools: 
- persistent account; fill_region calls: 0. Final summary: 

## 2027-01-01 — Mcp-haikuD-15 — run-416.log

- wall time 59.159, 5 model steps, 0 tool calls (0 chat), top tools: 
- persistent account; fill_region calls: 0. Final summary: I haven't been able to run any game tools yet. My previous replies were empty, so no connection has been made and the clock is still running. I'm connecting now.

## 2027-01-01 — Mcp-haikuE-12 — run-417.log

- wall time 08:44, 113 model steps, 124 tool calls (5 chat), top tools: status×31, wait×13, entities×12, look_around×11, map×8, goto×7
- persistent account; fill_region calls: 0. Final summary: The session ran the full 480 seconds and I disconnected cleanly. I did not reach the surface, wood, or a house, so nothing new was built.

## 2027-01-01 — Mcp-haikuF-3 — run-418.log

- wall time 08:26, 55 model steps, 73 tool calls (4 chat), top tools: status×8, entities×7, notes×4, chat_read×4, chat×4, wiki×4
- persistent account; fill_region calls: 3. Final summary: I played the full 480-second session as Mcp-haikuF-3 and disconnected. The house did not get finished, and I died three times.

## 2027-01-01 — Mcp-haikuG-5 — run-419.log

- wall time 08:23, 68 model steps, 92 tool calls (4 chat), top tools: status×10, dig_batch×8, goto×7, map×7, dig×7, disconnect×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 353-second minimum. I did not reach the bed, set a respawn point, or build anything.

## 2027-01-01 — Mcp-haikuH-4 — run-420.log

- wall time 08:23, 78 model steps, 104 tool calls (1 chat), top tools: status×17, goto×16, map×9, disconnect×8, respawn×7, hold_keys×7
- persistent account; fill_region calls: 0. Final summary: I disconnected after the 240-second minimum. I did not build anything this session, and the bot is still stuck in a flooded pit.

## 2027-01-01 — Mcp-haikuI-1 — run-421.log

- wall time 08:53, 129 model steps, 155 tool calls (5 chat), top tools: status×49, craft×14, dig_batch×13, column×13, chat_read×11, goto×8
- persistent account; fill_region calls: 0. Final summary: Disconnected at the 480-second mark (connected as Mcp-haikuI-1). Full HP throughout, no deaths.

## 2027-01-01 — Mcp-haikuJ-1 — run-422.log

- wall time 08:32, 68 model steps, 89 tool calls (3 chat), top tools: goto×12, status×10, disconnect×7, craft×7, inventory×5, map×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 480-second session. No house was built and no pickaxe was made.

## 2027-01-01 — Mcp-haikuA-17 — run-433.log

- wall time 15:23, 63 model steps, 80 tool calls (4 chat), top tools: goto×12, status×10, map×8, chop_tree×5, job_status×5, chat×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at 902 seconds of connected play, and the session did not produce a house, a shelter, or a respawn point.

## 2027-01-01 — Mcp-haikuB-15 — run-434.log

- wall time 15:23, 77 model steps, 109 tool calls (11 chat), top tools: goto×17, status×14, chat_read×12, chat×11, wait×9, interact×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at 900 s. No house, tools, or wood were gained this session, and the spawn respawn point is not confirmed.

## 2027-01-01 — Mcp-haikuC-16 — run-435.log

- wall time 15:21, 98 model steps, 126 tool calls (6 chat), top tools: goto×22, status×19, map×12, dig_batch×11, chat×6, respawn×6
- persistent account; fill_region calls: 0. Final summary: Session summary for Mcp-haikuC-16: I did not build anything this session and I never reached the surface. I'm disconnected at about 904 seconds.

## 2027-01-01 — Mcp-haikuD-15 — run-436.log

- wall time 15:22, 111 model steps, 141 tool calls (4 chat), top tools: dig×20, goto×19, status×18, dig_region×14, hold_keys×13, map×10
- persistent account; fill_region calls: 0. Final summary: The session ran its full 15 minutes and I disconnected. I never got out of the underground pit, so this run produced no surface build, no tools and no wood.

## 2027-01-01 — Mcp-haikuE-12 — run-437.log

- wall time 15:22, 142 model steps, 166 tool calls (5 chat), top tools: status×46, dig_region×12, column×12, goto×12, chop_tree×9, map×7
- persistent account; fill_region calls: 3. Final summary: Session ended at 900 s. The bot is disconnected, but the shelter is not finished and the bot is not inside it.

## 2027-01-01 — Mcp-haikuF-3 — run-438.log

- wall time 15:22, 128 model steps, 146 tool calls (4 chat), top tools: status×35, use_item×35, chat_read×19, craft×7, map×6, wait×6
- persistent account; fill_region calls: 0. Final summary: Session ended at the 900 s limit and I disconnected. No house was built this session.

## 2027-01-01 — Mcp-haikuG-5 — run-439.log

- wall time 01:10, 5 model steps, 0 tool calls (0 chat), top tools: 
- persistent account; fill_region calls: 0. Final summary: 

## 2027-01-01 — Mcp-haikuH-4 — run-440.log

- wall time 15:29, 170 model steps, 208 tool calls (4 chat), top tools: hold_keys×63, map×20, goto×18, dig×17, status×15, respawn×11
- persistent account; fill_region calls: 0. Final summary: The session ran its full 856 seconds, but I did not get out of the water-fed pit and made no progress on the wood, pickaxe, door, torch or iron goals.

## 2027-01-01 — Mcp-haikuI-1 — run-441.log

- wall time 16:09, 92 model steps, 105 tool calls (5 chat), top tools: wait×21, status×9, goto×7, place×7, dig×7, notes×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at 904 seconds. Nothing from the plan's goals (iron, wood, a pickaxe upgrade, torches, or a proper house) got finished this session.

## 2027-01-01 — Mcp-haikuJ-1 — run-442.log

- wall time 15:44, 50 model steps, 61 tool calls (5 chat), top tools: status×7, job_status×6, chat_read×5, chat×5, batch×5, wait×5
- persistent account; fill_region calls: 2. Final summary: Session finished at 904 seconds connected, and I disconnected. The house was not started.

## 2027-01-01 — Mcp-haikuA-17 — run-443.log

- wall time 11:05, 38 model steps, 53 tool calls (4 chat), top tools: node_at×10, status×6, map×6, goto×5, chat×4, batch×4
- persistent account; fill_region calls: 0. Final summary: I disconnected, but I went past the session limit and did not set a respawn point. The session ran 643 seconds against a 600-second cap: the stalled chop job ran for about three minutes and I d

## 2027-01-01 — Mcp-haikuB-15 — run-444.log

- wall time 10:22, 85 model steps, 111 tool calls (5 chat), top tools: status×15, entities×9, goto×9, wait×9, inventory×6, map×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute mark (604 s). No house was built, and the session ended badly: I died about eight times, mostly to spiders and drowning.

## 2027-01-01 — Mcp-haikuC-16 — run-445.log

- wall time 10:27, 72 model steps, 80 tool calls (2 chat), top tools: goto×17, status×14, wait×7, hold_keys×6, column×6, map×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600 s limit without reaching the spawn bed or building anything. The disconnect response reported HP 0 at (0, 0, 0), so I may have died in the last seconds. The last statu

## 2027-01-01 — Mcp-haikuD-15 — run-446.log

- wall time 10:31, 65 model steps, 91 tool calls (5 chat), top tools: status×13, chat_read×9, hold_keys×9, wait×9, dig×9, notes×6
- persistent account; fill_region calls: 0. Final summary: The session ran the full 10 minutes (connected_for_seconds 610), but I never got out of the pit, so there is no house, no wood and no tools.

## 2027-01-01 — Mcp-haikuE-12 — run-447.log

- wall time 10:30, 102 model steps, 137 tool calls (5 chat), top tools: status×32, entities×25, chat_read×21, inventory×6, craft×6, chat×5
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I didn't build anything. The bot spent it underground at night and never reached the house or the spawn bed.

## 2027-01-01 — Mcp-haikuF-3 — run-448.log

- wall time 10:22, 86 model steps, 113 tool calls (7 chat), top tools: status×17, chat×7, craft×7, entities×6, map×6, goto×6
- persistent account; fill_region calls: 3. Final summary: Session ended after about 603 seconds. I disconnected from `luanti.zizka.ch`, and the hut is standing.

## 2027-01-01 — Mcp-haikuG-5 — run-449.log

- wall time 10:26, 91 model steps, 107 tool calls (4 chat), top tools: goto×18, status×16, map×10, wait×9, chat_read×7, column×6
- persistent account; fill_region calls: 0. Final summary: Session ended at 604 s connected. I disconnected, but I did not reach the bed or build anything.

## 2027-01-01 — Mcp-haikuH-4 — run-450.log

- wall time 10:31, 55 model steps, 70 tool calls (2 chat), top tools: wait×16, status×11, select_slot×8, map×6, notes×5, chat_read×5
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected at 607. I did not build anything. The avatar spent the whole session stuck underground, so there is no house, bed, pickaxe, or food.

## 2027-01-01 — Mcp-haikuA-17 — run-451.log

- wall time 10:28, 44 model steps, 64 tool calls (3 chat), top tools: hold_keys×12, status×10, column×6, notes×4, goto×4, node_at×4
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I disconnected, but I never set a respawn point, built anything, or gathered new materials. I ended at 1 HP, and the final state before disconnect repor

## 2027-01-01 — Mcp-haikuB-15 — run-452.log

- wall time 10:20, 166 model steps, 181 tool calls (5 chat), top tools: status×46, chat_read×22, wait×20, respawn×17, place×13, node_at×9
- persistent account; fill_region calls: 0. Final summary: Session finished: I stayed connected for the full 600 seconds and disconnected. I did not build the house or set a respawn point, and I died about ten times, mostly drowning.

## 2027-01-01 — Mcp-haikuC-16 — run-453.log

- wall time 10:23, 48 model steps, 65 tool calls (2 chat), top tools: goto×9, status×8, node_at×7, notes×4, entities×4, map×3
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I disconnected. It was not a productive one: I never set a respawn point, built nothing, and gathered almost nothing.

## 2027-01-01 — Mcp-haikuD-15 — run-454.log

- wall time 10:26, 81 model steps, 98 tool calls (4 chat), top tools: dig×30, status×15, hold_keys×14, chat_read×7, notes×5, map×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I never got out of the underground pit. I was still sealed in at the end with no pickaxe or food.

## 2027-01-01 — Mcp-haikuE-12 — run-455.log

- wall time 10:35, 58 model steps, 69 tool calls (4 chat), top tools: wait×14, craft×12, status×7, map×7, chat_read×5, notes×4
- persistent account; fill_region calls: 2. Final summary: Session finished at 600 s and disconnected. I did not complete the house; the bot spent the run sealed in a cave shelter through the night.

## 2027-01-01 — Mcp-haikuF-3 — run-456.log

- wall time 10:43, 44 model steps, 58 tool calls (5 chat), top tools: status×8, wait×8, goto×6, chat×5, notes×5, chat_read×4
- persistent account; fill_region calls: 3. Final summary: The session ran to its 10-minute limit and I disconnected. I did not set a respawn point or build a house this session.

## 2027-01-01 — Mcp-haikuG-5 — run-457.log

- wall time 10:30, 126 model steps, 143 tool calls (2 chat), top tools: goto×42, status×34, chat_read×12, wait×9, entities×7, map×6
- persistent account; fill_region calls: 0. Final summary: Session ended at the 600-second limit, but the bot never reached a bed, set a respawn point, or built anything.

## 2027-01-01 — Mcp-haikuH-4 — run-458.log

- wall time 10:32, 51 model steps, 63 tool calls (3 chat), top tools: dig×12, wait×9, map×6, status×5, notes×5, goto×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second mark, but the session ended with no house and no path to the surface. I stayed alive at HP 7 the whole time.

## 2027-01-01 — Mcp-haikuA-17 — run-459.log

- wall time 10:17, 80 model steps, 91 tool calls (4 chat), top tools: status×22, goto×13, chat_read×7, wait×7, entities×6, notes×5
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I disconnected. I did not build anything: I spent the whole session at 1 HP on a beach and never got out of the water-side pocket.

## 2027-01-01 — Mcp-haikuB-15 — run-460.log

- wall time 10:20, 75 model steps, 103 tool calls (2 chat), top tools: hold_keys×30, status×23, map×6, respawn×6, dig_batch×6, notes×4
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected at 603 seconds connected. I never built the house or any other milestone; the whole session was spent trapped in one flooded shaft.

## 2027-01-01 — Mcp-haikuC-16 — run-461.log

- wall time 10:23, 56 model steps, 75 tool calls (6 chat), top tools: goto×10, dig_batch×9, status×8, find_blocks×6, map×6, chat×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second mark. I did not finish any build, and I have no pickaxe, logs, or bed.

## 2027-01-01 — Mcp-haikuD-15 — run-462.log

- wall time 10:34, 61 model steps, 85 tool calls (3 chat), top tools: dig×20, goto×14, status×11, node_at×7, hold_keys×6, look×4
- persistent account; fill_region calls: 0. Final summary: The session ran the full 10 minutes, but I did not reach the surface. I was sealed underground for the whole run with no tools, and hp stayed at 4.

## 2027-01-01 — Mcp-haikuE-12 — run-463.log

- wall time 10:24, 44 model steps, 63 tool calls (3 chat), top tools: goto×8, status×7, map×6, entities×5, notes×4, chat×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute mark (about 608 s connected), so the session ended without a finished house and without a respawn bed set.

## 2027-01-01 — Mcp-haikuF-3 — run-464.log

- wall time 10:19, 71 model steps, 97 tool calls (4 chat), top tools: status×11, wait×11, goto×10, look×9, map×8, place×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at 605 s of connected play. I did not finish a house. The bot spent the session boxed in its old farm pocket at (209, 15, 140), and I never got a respawn point set.

## 2027-01-01 — Mcp-haikuG-5 — run-465.log

- wall time 10:22, 70 model steps, 111 tool calls (5 chat), top tools: status×14, hold_keys×12, look×10, node_at×9, column×8, map×7
- persistent account; fill_region calls: 0. Final summary: The session ran to the full 10 minutes and I disconnected, but the bot is still stuck underground and nothing was built.

## 2027-01-01 — Mcp-haikuH-4 — run-466.log

- wall time 10:21, 44 model steps, 61 tool calls (2 chat), top tools: map×8, goto×8, status×6, batch×6, notes×5, dig×4
- persistent account; fill_region calls: 0. Final summary: The session ended without progress toward the house. I never got out of the underground pocket, and I drowned at the end.

## 2027-01-01 — Mcp-haikuA-17 — run-467.log

- wall time 10:17, 110 model steps, 135 tool calls (4 chat), top tools: status×19, stop×14, respawn×12, goto×11, wait×9, map×8
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 603 connected seconds, so the 10-minute session ended. No house was built, and no respawn point was set. I spent the whole session trying to survive rather than building

## 2027-01-01 — Mcp-haikuB-15 — run-468.log

- wall time 10:21, 95 model steps, 105 tool calls (4 chat), top tools: status×25, dig_batch×11, column×10, look_around×8, chat_read×7, map×6
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes, but I didn't finish a house or set a respawn point. I'm still underground, and I disconnected at about 602 seconds.

## 2027-01-01 — Mcp-haikuC-16 — run-469.log

- wall time 10:17, 87 model steps, 103 tool calls (3 chat), top tools: status×24, chat_read×13, column×8, wait×8, goto×5, dig×5
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes (602 s connected) and I disconnected. The bot never got out of the cave under spawn, so there's no house, no bed respawn point, and no wood or tools.

## 2027-01-01 — Mcp-haikuD-15 — run-470.log

- wall time 10:17, 47 model steps, 60 tool calls (3 chat), top tools: status×11, job_status×6, defend×6, notes×4, map×4, goto×4
- persistent account; fill_region calls: 0. Final summary: The session ended at the 10-minute limit without a house or any finished build. I spent the run trapped underground and never got to the surface.

## 2027-01-01 — Mcp-haikuE-12 — run-471.log

- wall time 10:19, 74 model steps, 100 tool calls (6 chat), top tools: status×12, goto×10, wait×7, chat×6, fill_region×6, notes×5
- persistent account; fill_region calls: 6. Final summary: Disconnected at the 600-second limit. The session was mostly spent surviving the night and getting back into the old hut; no house was finished.

## 2027-01-01 — Mcp-haikuF-3 — run-472.log

- wall time 10:36, 72 model steps, 104 tool calls (4 chat), top tools: hold_keys×25, status×15, chat_read×8, map×7, goto×7, wait×7
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected, but I built nothing and did not set a respawn point.

## 2027-01-01 — Mcp-haikuG-5 — run-473.log

- wall time 10:23, 55 model steps, 66 tool calls (4 chat), top tools: status×12, dig_batch×10, goto×9, notes×5, column×5, chat×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second limit, but I never got out of the underground pocket and did not finish any build.

## 2027-01-01 — Mcp-haikuH-4 — run-474.log

- wall time 10:23, 106 model steps, 127 tool calls (3 chat), top tools: status×22, hold_keys×16, goto×12, stop×9, dig×9, map×7
- persistent account; fill_region calls: 0. Final summary: The session ended at the 600-second limit with no house built. The bot spent almost all of it trapped in flooded caves, and it never got to the surface.

## 2027-01-01 — Mcp-haikuC-16 — run-475.log

- wall time 05:16, 52 model steps, 66 tool calls (1 chat), top tools: hold_keys×12, status×11, goto×7, notes×5, look×4, inventory×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 300-second mark, but I never got out of the cave, so I did not reach the spawn bed and set no respawn point. The disconnect report shows hp 0 and link OFFLINE. I did not s

## 2027-01-01 — Mcp-haikuC-16 — run-476.log

- wall time 05:21, 24 model steps, 39 tool calls (2 chat), top tools: path_check×7, status×5, notes×3, area_heightmap×3, goto×3, dig_batch×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 300-second mark. The session never got out of the cave, so no house was started.

## 2027-01-01 — Mcp-haikuC-16 — run-477.log

- wall time 10:22, 54 model steps, 87 tool calls (4 chat), top tools: chat_read×21, wait×14, status×10, select_slot×8, notes×5, entities×5
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds, but I never got out of the pocket. I'm still at (7, 0, 4) under Ondra's protected slab.

## 2027-01-01 — Mcp-haikuE-12 — run-478.log

- wall time 10:18, 70 model steps, 87 tool calls (3 chat), top tools: goto×9, wait×9, status×7, chat_read×6, cube_bitmap×6, craft×6
- persistent account; fill_region calls: 0. Final summary: Session ended at 603 s connected. I disconnected, and the disconnect reply showed `hp: 0` at position 0,0,0 with link OFFLINE. My last in-game check, about 30 s earlier, showed 20 HP and I was 

## 2027-01-01 — Mcp-haikuF-3 — run-479.log

- wall time 10:22, 175 model steps, 212 tool calls (3 chat), top tools: entities×47, status×33, hold_keys×23, craft×18, dig×11, chat_read×8
- persistent account; fill_region calls: 0. Final summary: Session ended at 605 s connected, and I disconnected. No house was built. The session was mostly spent recovering from a flooding problem that I caused.

## 2027-01-01 — Mcp-haikuB-15 — run-480.log

- wall time 10:19, 71 model steps, 93 tool calls (3 chat), top tools: batch×13, status×12, wait×11, node_at×8, map×6, stop×6
- persistent account; fill_region calls: 0. Final summary: Session ended at 602 s connected and I disconnected. No house was built this session.

## 2027-01-01 — Mcp-haikuC-16 — run-481.log

- wall time 10:22, 34 model steps, 50 tool calls (2 chat), top tools: job_status×9, status×8, map×4, notes×3, chat_read×3, goto×3
- persistent account; fill_region calls: 0. Final summary: I didn't get out of the cave, so there is no house, bed respawn point, or tools. The session ran its full 600 seconds and I disconnected at 607 on the server's counter.

## 2027-01-01 — Mcp-haikuE-12 — run-482.log

- wall time 10:14, 102 model steps, 113 tool calls (2 chat), top tools: chat_read×29, status×21, goto×20, set_respawn×4, interact×4, wait×4
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second limit. The main goal failed: I did not set a respawn point.

## 2027-01-01 — Mcp-haikuF-3 — run-483.log

- wall time 10:16, 44 model steps, 68 tool calls (5 chat), top tools: status×18, goto×9, dig_region×8, notes×5, chat×5, inventory×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 10-minute session. The respawn point is still not set, and there is no house yet.

## 2027-01-01 — Mcp-haikuB-15 — run-484.log

- wall time 10:17, 108 model steps, 132 tool calls (1 chat), top tools: status×19, goto×18, dig×13, wait×11, node_at×10, respawn×10
- persistent account; fill_region calls: 0. Final summary: The session reached its 10-minute limit and I disconnected. No house, tools, or food were gained. The avatar spent almost the whole session in one flooded pit near (-57, -5, -33).

## 2027-01-01 — Mcp-haikuC-16 — run-485.log

- wall time 10:18, 75 model steps, 98 tool calls (4 chat), top tools: status×19, job_status×11, chat_read×10, notes×7, wait×7, map×6
- persistent account; fill_region calls: 0. Final summary: Session ended at the 600-second limit. No house, wood, or tools: I spent the whole session getting out of the spawn-plaza cave.

## 2027-01-01 — Mcp-haikuE-12 — run-486.log

- wall time 10:12, 112 model steps, 134 tool calls (5 chat), top tools: status×28, goto×23, respawn×18, hold_keys×10, entities×6, wait×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at about 600 s of connected play. No house was built this session. The bot spent the whole run being killed by another player, `whse`.

## 2027-01-01 — Mcp-haikuF-3 — run-487.log

- wall time 10:21, 68 model steps, 89 tool calls (3 chat), top tools: status×26, goto×8, dig×5, notes×4, chat_read×4, cube_bitmap×4
- persistent account; fill_region calls: 1. Final summary: I disconnected after the full 600-second session. The shelter is partly open, though: I dug out its west wall to get out and didn't re-seal it.

## 2027-01-01 — Mcp-haikuB-15 — run-488.log

- wall time 10:19, 86 model steps, 113 tool calls (3 chat), top tools: status×16, stop×11, node_at×8, dig×8, goto×8, hold_keys×7
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I didn't get out of the pit. The bot spent most of it in a flooded shaft and is now in a dry, sealed pocket underground.

## 2027-01-01 — Mcp-haikuC-16 — run-489.log

- wall time 10:21, 71 model steps, 89 tool calls (3 chat), top tools: goto×27, status×18, notes×5, find_blocks×4, wait×4, set_respawn×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute mark, but the session produced no build, tools, or wood.

## 2027-01-01 — Mcp-haikuE-12 — run-490.log

- wall time 10:18, 118 model steps, 148 tool calls (3 chat), top tools: status×27, hold_keys×20, goto×18, stop×14, dig×13, respawn×9
- persistent account; fill_region calls: 1. Final summary: Session ended at the 600-second limit and I disconnected. This run went badly: I built nothing, set no respawn point, and spent almost all of it drowning in one flooded shaft.

## 2027-01-01 — Mcp-haikuF-3 — run-491.log

- wall time 10:21, 62 model steps, 80 tool calls (2 chat), top tools: goto×15, status×12, entities×6, wait×5, notes×4, chat_read×4
- persistent account; fill_region calls: 2. Final summary: Session finished at about 606 connected seconds, and I disconnected cleanly. The house is not finished: it has walls but no roof or door.

## 2027-01-01 — Mcp-haikuB-15 — run-492.log

- wall time 10:17, 93 model steps, 119 tool calls (3 chat), top tools: status×19, map×13, wait×10, chat_read×9, place×8, goto×7
- persistent account; fill_region calls: 3. Final summary: The session ran its full 600 seconds, but I built nothing and gathered no wood. I spent the whole session stuck underground beside a lake, drowning and respawning in the same pocket.

## 2027-01-01 — Mcp-haikuC-16 — run-493.log

- wall time 10:14, 43 model steps, 55 tool calls (3 chat), top tools: status×7, goto×6, chat_read×5, find_blocks×5, wait×5, notes×3
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute session limit (602 s connected). The bot is still without wood, a pickaxe, or a house, and it never got out of the underground area near spawn.

## 2027-01-01 — Mcp-haikuE-12 — run-494.log

- wall time 10:16, 82 model steps, 93 tool calls (2 chat), top tools: column×13, status×9, hold_keys×8, respawn×7, stop×6, place×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 10-minute mark. No house was built this session. The bot spent the whole run trapped in a flooded shaft and died repeatedly, then got out by digging south and climbing up 

## 2027-01-01 — Mcp-haikuF-3 — run-495.log

- wall time 10:20, 35 model steps, 42 tool calls (2 chat), top tools: wait×8, goto×6, set_respawn×3, status×3, notes×3, place×3
- persistent account; fill_region calls: 1. Final summary: I disconnected at the 600-second mark, with the session ending on time. The only lasting progress is the shelter; the bed still won't take a respawn point.

## 2027-01-01 — Mcp-haikuB-15 — run-496.log

- wall time 10:19, 109 model steps, 157 tool calls (2 chat), top tools: status×31, map×19, place×17, goto×13, stop×12, wait×11
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I built nothing. I spent it trapped in a flooded lake area near (-44, -5, -34), drowning about 10 times, and I'm disconnected now.

## 2027-01-01 — Mcp-haikuC-16 — run-497.log

- wall time 10:15, 56 model steps, 78 tool calls (4 chat), top tools: status×11, goto×9, chop_tree×8, notes×5, chat_read×4, map×4
- persistent account; fill_region calls: 0. Final summary: The session ended at the 10-minute limit with no house started and no wood gained. I disconnected as `Mcp-haikuC-16`.

## 2027-01-01 — Mcp-haikuE-12 — run-498.log

- wall time 10:20, 76 model steps, 97 tool calls (3 chat), top tools: status×21, dig_region×21, notes×5, map×5, entities×5, goto×5
- persistent account; fill_region calls: 0. Final summary: The session ended at the 600 s limit with no house and no respawn point set. I was unarmed of any building materials, and most of the time went to surviving.

## 2027-01-01 — Mcp-haikuF-3 — run-499.log

- wall time 10:22, 119 model steps, 135 tool calls (4 chat), top tools: status×44, entities×23, chat_read×14, notes×6, map×6, wait×5
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected at 606. I got no logs, coal, or table this run, so the house is still unfinished.

## 2027-01-01 — Mcp-haikuB-15 — run-500.log

- wall time 10:19, 69 model steps, 87 tool calls (5 chat), top tools: chat_read×13, status×10, hold_keys×10, goto×8, column×8, wait×8
- persistent account; fill_region calls: 0. Final summary: The session ended at 602 seconds with the bot still underground. I did not reach the surface, set a respawn point, or build anything.

## 2027-01-01 — Mcp-haikuC-16 — run-501.log

- wall time 10:13, 54 model steps, 77 tool calls (4 chat), top tools: goto×10, respawn×9, status×8, map×4, chat×4, notes×3
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I got no wood, no tools, and no house. I was stuck at the same spot the whole time.

## 2027-01-01 — Mcp-haikuE-12 — run-502.log

- wall time 10:25, 50 model steps, 87 tool calls (3 chat), top tools: status×12, wait×10, select_slot×9, cube_bitmap×8, craft×8, chat_read×7
- persistent account; fill_region calls: 0. Final summary: I disconnected at the 600-second limit. No house was built this session. The bot spent it getting out of a cave and sealing itself in for the night.

## 2027-01-01 — Mcp-haikuF-3 — run-503.log

- wall time 10:23, 63 model steps, 79 tool calls (2 chat), top tools: use_item×15, status×13, goto×7, chat_read×6, notes×5, entities×5
- persistent account; fill_region calls: 1. Final summary: The session ran its full 10 minutes and I disconnected cleanly. The house did not progress: I got no logs, no table, no bed, and no new build.

## 2027-01-01 — Mcp-haikuB-15 — run-504.log

- wall time 10:24, 72 model steps, 90 tool calls (2 chat), top tools: goto×12, wait×10, status×8, map×7, entities×7, fill_region×7
- persistent account; fill_region calls: 7. Final summary: Disconnected at 605 connected seconds. The house is not finished: the walls are up, but the roof was refused.

## 2027-01-01 — Mcp-haikuC-16 — run-505.log

- wall time 10:30, 81 model steps, 110 tool calls (3 chat), top tools: goto×22, respawn×13, status×11, chat_read×11, node_at×9, hold_keys×7
- persistent account; fill_region calls: 0. Final summary: Session ended at about 600 seconds with no build progress. I never got a bed, wood, a pickaxe, or any part of the house. I was stuck for almost the whole session at (-4, 9, -88).

## 2027-01-01 — Mcp-haikuE-12 — run-506.log

- wall time 10:18, 73 model steps, 90 tool calls (3 chat), top tools: status×17, goto×11, chat_read×7, map×6, set_respawn×5, entities×5
- persistent account; fill_region calls: 1. Final summary: I disconnected at the 600-second mark, but the session produced no house, no respawn point, and no wood. I spent most of it getting out of pits and ran into protected ground.

## 2027-01-01 — Mcp-haikuF-3 — run-507.log

- wall time 10:21, 27 model steps, 36 tool calls (2 chat), top tools: dig_batch×4, craft×4, status×3, job_status×3, goto×3, notes×2
- persistent account; fill_region calls: 0. Final summary: I connected as Mcp-haikuF-3 and disconnected at 604 s. The house is not finished, and I did not get a respawn point set.

## 2027-01-01 — Mcp-haikuB-15 — run-508.log

- wall time 10:21, 79 model steps, 113 tool calls (4 chat), top tools: status×19, wait×11, node_at×10, look×7, stop×6, chat_read×5
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected at 606 s of the 600 s minimum. I did not build anything, gained no logs, and never got out of the lake.

## 2027-01-01 — Mcp-haikuC-16 — run-509.log

- wall time 10:16, 137 model steps, 179 tool calls (3 chat), top tools: hold_keys×56, respawn×21, status×20, goto×18, stop×16, combat_policy×7
- persistent account; fill_region calls: 0. Final summary: The session was not productive: I never got a tool, a wall, or a house. I spent the whole ten minutes trapped at my respawn point, at (-4, 9, -88), inside a protected sweet berry bush.

## 2027-01-01 — Mcp-haikuE-12 — run-510.log

- wall time 10:18, 69 model steps, 88 tool calls (5 chat), top tools: status×21, wait×7, chat_read×6, batch×6, goto×6, chat×5
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds and I disconnected. The last status before disconnect showed HP 19, but the disconnect result reported HP 0 and state OFFLINE, so I can't tell whether that 

## 2027-01-01 — Mcp-haikuF-3 — run-511.log

- wall time 10:20, 116 model steps, 197 tool calls (2 chat), top tools: node_at×40, chat_read×35, entities×35, status×25, goto×9, wait×5
- persistent account; fill_region calls: 4. Final summary: Session over: I disconnected at 600 s as Mcp-haikuF-3. The session produced a small shelter and a stone sword and axe, but no bed, no house, and no wood.

## 2027-01-01 — Mcp-haikuB-15 — run-512.log

- wall time 10:17, 78 model steps, 101 tool calls (3 chat), top tools: hold_keys×20, status×19, stop×8, chat_read×7, batch×6, notes×5
- persistent account; fill_region calls: 0. Final summary: Session over: I disconnected at about 602 seconds, and I never got out of the lake pit. I did not reach a bed, so my respawn point is still not set.

## 2027-01-01 — Mcp-haikuC-16 — run-513.log

- wall time 10:15, 90 model steps, 146 tool calls (3 chat), top tools: hold_keys×45, chat_read×37, status×16, look_around×10, respawn×6, wait×6
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds, but the bot never got out of the spot it respawns into. No house, tools, or wood were gained.

## 2027-01-01 — Mcp-haikuE-12 — run-514.log

- wall time 10:18, 105 model steps, 114 tool calls (3 chat), top tools: status×38, dig_batch×12, chat_read×11, goto×7, notes×6, wait×6
- persistent account; fill_region calls: 0. Final summary: I'm disconnected after the full 600-second session, and I did not get out of the protected pocket, so the bed respawn point is still unset.

## 2027-01-01 — Mcp-haikuF-3 — run-515.log

- wall time 10:20, 100 model steps, 123 tool calls (3 chat), top tools: hold_keys×29, status×15, goto×15, stop×12, dig×9, map×7
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes (603 s connected), and I disconnected. No house progress this session. I ended up in a flooded pit at 212,13,140 with 3 HP, and the avatar was still down the

## 2027-01-01 — Mcp-haikuB-15 — run-516.log

- wall time 10:24, 109 model steps, 132 tool calls (3 chat), top tools: hold_keys×23, status×18, stop×12, dig×10, chat_read×8, map×7
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes and I disconnected, but I built nothing. I spent it trapped in a flooded pit near (-56, -3, -32) and dying to drowning.

## 2027-01-01 — Mcp-haikuC-16 — run-517.log

- wall time 10:18, 108 model steps, 134 tool calls (4 chat), top tools: hold_keys×49, respawn×16, status×10, chat_read×10, disconnect×7, stop×6
- persistent account; fill_region calls: 0. Final summary: The session ran out of time and I've disconnected, but the bot never got out of the protected berry bush at (-4, 9, -88). No wood, pickaxe, door, torches or iron were gained.

## 2027-01-01 — Mcp-haikuE-12 — run-518.log

- wall time 10:19, 60 model steps, 77 tool calls (1 chat), top tools: goto×12, node_at×10, status×8, wait×7, chat_read×6, set_respawn×6
- persistent account; fill_region calls: 0. Final summary: I disconnected at 603 seconds connected, so the session is complete, but it produced no building progress and I never set a respawn point.

## 2027-01-01 — Mcp-haikuF-3 — run-519.log

- wall time 10:17, 78 model steps, 98 tool calls (2 chat), top tools: goto×17, wait×14, status×13, place×11, chat_read×5, notes×4
- persistent account; fill_region calls: 1. Final summary: Disconnected at the 600-second mark. The session was spent stabilizing at 3 HP, not building.

## 2027-01-01 — Mcp-haikuB-15 — run-520.log

- wall time 10:24, 63 model steps, 76 tool calls (2 chat), top tools: status×14, dig×10, goto×7, map×6, wait×6, notes×4
- persistent account; fill_region calls: 0. Final summary: Session ended at 600 s and I disconnected. I did not build anything this session: I spent it stuck in a lake pit near (-57, -6, -32), and I drowned several times.

## 2027-01-01 — Mcp-haikuC-16 — run-521.log

- wall time 10:16, 188 model steps, 195 tool calls (1 chat), top tools: hold_keys×91, respawn×33, disconnect×15, chat_read×11, goto×9, status×8
- persistent account; fill_region calls: 0. Final summary: I disconnected at the end of the 312-second session, but I never got out of the bush. No wood, pickaxe, door, torches, or iron were gained, and no house work was done.

## 2027-01-01 — Mcp-haikuE-12 — run-522.log

- wall time 10:21, 46 model steps, 66 tool calls (2 chat), top tools: status×10, dig_region×8, path_check×7, map×6, chat_read×5, entities×5
- persistent account; fill_region calls: 0. Final summary: I did not get out of the protected pocket, so no house or bed progress this session. The session ran its full 600 seconds and I disconnected.

## 2027-01-01 — Mcp-haikuF-3 — run-523.log

- wall time 10:23, 49 model steps, 58 tool calls (3 chat), top tools: wait×13, look×7, status×6, notes×5, chat_read×4, chat×3
- persistent account; fill_region calls: 0. Final summary: Session ended at about 606 seconds connected, and I disconnected. The bot is still alive in its sealed shelter, but the session made little progress.

## 2027-01-01 — Mcp-haikuB-15 — run-524.log

- wall time 10:16, 60 model steps, 78 tool calls (2 chat), top tools: status×14, map×8, wait×7, chat_read×6, notes×5, entities×4
- persistent account; fill_region calls: 0. Final summary: I did not get out of the underground pit, so there was no house, no respawn point, and no surface progress this session. The session ran the full 600 seconds and I disconnected cleanly.

## 2027-01-01 — Mcp-haikuA-17 — run-525.log

- wall time 10:23, 80 model steps, 112 tool calls (2 chat), top tools: hold_keys×26, respawn×16, stop×13, status×12, node_at×9, goto×6
- persistent account; fill_region calls: 0. Final summary: The session ran its full 600 seconds, but I never got out of the flooded pit and set no respawn point, so there is no house or build progress to report.

## 2027-01-01 — Mcp-haikuC-16 — run-526.log

- wall time 11:49, 80 model steps, 92 tool calls (2 chat), top tools: respawn×30, goto×11, chat_read×10, hold_keys×7, status×5, notes×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 600 connected seconds, but the session was spent almost entirely pinned in a protected sweet berry bush, and I got no house, tools, wood or bed.

## 2027-01-01 — Mcp-haikuE-12 — run-527.log

- wall time 10:27, 111 model steps, 135 tool calls (8 chat), top tools: status×52, place×11, chat_read×9, chat×8, goto×7, notes×5
- persistent account; fill_region calls: 4. Final summary: Session ended at 600 s connected and I disconnected. The house is only partly built: the walls and door are done, but the roof was never placed.

## 2027-01-01 — Mcp-haikuF-3 — run-528.log

- wall time 10:17, 61 model steps, 72 tool calls (2 chat), top tools: status×23, wait×7, chat_read×5, inventory×4, craft×4, job_status×4
- persistent account; fill_region calls: 0. Final summary: The session ended at the 600-second limit with no house progress. I stayed at 7 HP for the whole session, and the only thing I built was a sealed shelter I had already made in an earlier sessio

## 2027-01-01 — Mcp-haikuB-15 — run-529.log

- wall time 10:18, 69 model steps, 86 tool calls (2 chat), top tools: dig×18, status×11, column×9, notes×6, goto×4, job_status×4
- persistent account; fill_region calls: 0. Final summary: The session ended at the 10-minute limit and I disconnected. I did not get out of the deep cave, and I never set a respawn point.

## 2027-01-01 — Mcp-haikuC-16 — run-531.log

- wall time 05:23, 32 model steps, 43 tool calls (5 chat), top tools: status×9, notes×5, chat×5, goto×4, defend×4, chat_read×3
- persistent account; fill_region calls: 0. Final summary: The session ran its full 5 minutes and I disconnected. I did not build anything, and I never set a respawn point.

## 2027-01-01 — Mcp-haikuC-16 — run-532.log

- wall time 05:18, 40 model steps, 57 tool calls (3 chat), top tools: status×9, craft×8, dig_batch×6, inventory×5, map×4, notes×3
- persistent account; fill_region calls: 0. Final summary: The session ran its full 5 minutes and I disconnected. I could not set a respawn point, and I never got out of the cave.

## 2027-01-01 — Mcp-haikuC-16 — run-533.log

- wall time 10:22, 67 model steps, 85 tool calls (5 chat), top tools: dig_batch×12, status×11, goto×10, map×6, inventory×5, notes×5
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds and I disconnected, but I never reached the surface, set a respawn point, or started the house.

## 2027-01-01 — Mcp-haikuE-12 — run-534.log

- wall time 10:28, 54 model steps, 75 tool calls (4 chat), top tools: status×13, chat_read×12, place×6, wait×6, notes×5, map×5
- persistent account; fill_region calls: 0. Final summary: I disconnected after the 10-minute session (601 s connected). The house is still not finished and I did not set a respawn point.

## 2027-01-01 — Mcp-haikuC-16 — run-535.log

- wall time 10:19, 60 model steps, 79 tool calls (4 chat), top tools: status×11, column×10, batch×7, inventory×5, notes×4, map×4
- persistent account; fill_region calls: 0. Final summary: Session ended at the 10-minute mark and I disconnected. The house was not started.

## 2027-01-01 — Mcp-haikuE-12 — run-536.log

- wall time 10:19, 62 model steps, 80 tool calls (5 chat), top tools: goto×9, status×7, dig_batch×7, chat×5, place×5, notes×4
- persistent account; fill_region calls: 4. Final summary: Session ended at about 600 s; I disconnected cleanly.

## 2027-01-01 — Mcp-haikuF-3 — run-537.log

- wall time 10:28, 81 model steps, 97 tool calls (2 chat), top tools: status×24, dig×18, goto×13, notes×6, wait×6, inventory×4
- persistent account; fill_region calls: 0. Final summary: I disconnected after the full 600 seconds. The session ended with one useful result and no house progress.

## 2027-01-01 — Mcp-haikuB-15 — run-538.log

- wall time 10:29, 49 model steps, 63 tool calls (3 chat), top tools: dig×11, goto×9, notes×5, status×4, chat_read×4, job_status×4
- persistent account; fill_region calls: 0. Final summary: The session ended at the 600-second mark and I disconnected. I did not reach the surface or start a house.

## 2027-01-01 — Mcp-haikuC-16 — run-539.log

- wall time 10:14, 146 model steps, 173 tool calls (5 chat), top tools: status×36, look_around×36, disconnect×17, goto×16, entities×11, place_batch×6
- persistent account; fill_region calls: 2. Final summary: I disconnected at the 600 s mark. The session ended with a roofed plank house but no bed, so the respawn point is still unset.

## 2027-01-01 — Mcp-haikuE-12 — run-540.log

- wall time 10:22, 152 model steps, 175 tool calls (9 chat), top tools: status×63, chat_read×16, goto×12, chat×9, map×9, wait×8
- persistent account; fill_region calls: 3. Final summary: I disconnected after the full 600 seconds. The respawn point is still unset, and the rescue for Mcp-haikuB-15 did not succeed.

## 2027-01-01 — Mcp-haikuB-15 — run-541.log

- wall time 10:34, 77 model steps, 120 tool calls (7 chat), top tools: dig×22, chat_read×21, column×18, status×12, job_status×9, chat×7
- persistent account; fill_region calls: 0. Final summary: Session ended after about 10 minutes. I'm disconnected, and I did not build anything.

## 2027-01-01 — Mcp-haikuC-16 — run-542.log

- wall time 10:21, 66 model steps, 80 tool calls (6 chat), top tools: goto×13, status×10, entities×8, chat×6, notes×4, chat_read×4
- persistent account; fill_region calls: 1. Final summary: The session ended at 601 seconds connected, and I disconnected. I did not finish the bed: I still have 1 wool (need 3), so the respawn point is not set.

## 2027-01-01 — Mcp-haikuE-12 — run-543.log

- wall time 10:26, 60 model steps, 78 tool calls (3 chat), top tools: goto×19, status×8, notes×6, entities×6, set_respawn×4, dig×4
- persistent account; fill_region calls: 0. Final summary: Disconnected at the 10-minute mark. The session ended with my avatar dead and respawned, so the last in-game state was hp 20 at the bed area, not the offline position the disconnect reported.

## 2027-01-01 — Mcp-haikuB-15 — run-544.log

- wall time 10:24, 33 model steps, 48 tool calls (4 chat), top tools: status×12, chop_tree×5, chat×4, notes×4, inventory×3, goto×3
- persistent account; fill_region calls: 0. Final summary: The session ran the full 600 seconds, but I got no wood, built nothing, and made no tools. The house is not started.

## 2027-01-01 — Mcp-haikuC-16 — run-545.log

- wall time 10:16, 87 model steps, 102 tool calls (7 chat), top tools: status×18, goto×13, column_below×8, chat×7, entities×6, notes×5
- persistent account; fill_region calls: 0. Final summary: Session ended at 600 s. No bed, so the respawn point is not set and the house is not finished.

## 2027-01-01 — Mcp-haikuE-12 — run-546.log

- wall time 10:20, 64 model steps, 88 tool calls (4 chat), top tools: goto×9, status×8, wait×8, craft×6, column_below×6, chat_read×4
- persistent account; fill_region calls: 0. Final summary: The session ran its full 10 minutes and I disconnected. I did not build the house, set a respawn point, or get out of the pocket I was in.

## 2027-01-01 — Mcp-haikuB-15 — run-547.log

- wall time 10:23, 55 model steps, 70 tool calls (3 chat), top tools: status×11, place×7, fill_region×7, craft×6, notes×5, chat×3
- persistent account; fill_region calls: 7. Final summary: The session ran the full 600 seconds and I disconnected at 603s. I ended with a sealed, unfinished cobble hut and no bed.

## 2027-01-01 — Mcp-haikuC-16 — run-548.log

- wall time 10:27, 74 model steps, 84 tool calls (4 chat), top tools: status×34, chat_read×9, goto×9, notes×7, entities×5, chat×4
- persistent account; fill_region calls: 0. Final summary: The 10-minute session is over and I've disconnected. I did not set a respawn point and did not finish a bed, so this session was mostly travel and planting.

## 2027-01-01 — Mcp-haikuE-12 — run-549.log

- wall time 10:22, 70 model steps, 82 tool calls (3 chat), top tools: goto×22, status×17, wait×6, notes×5, map×4, chat_read×4
- persistent account; fill_region calls: 0. Final summary: Session finished: connected for the full 600 s, then disconnected. The house was not started this session.

## 2027-01-01 — Mcp-haikuB-15 — run-550.log

- wall time 10:17, 56 model steps, 73 tool calls (5 chat), top tools: goto×12, status×10, dig_batch×6, wait×6, notes×5, chat×5
- persistent account; fill_region calls: 0. Final summary: I disconnected at 601 seconds of connected play. The hut now has a working door, but I did not get a bed or a respawn point.

