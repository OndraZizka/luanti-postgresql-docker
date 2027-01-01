# Issues seen in bot runs, and what was done

Newest at the bottom of each group. `fixed` means committed, not necessarily verified in a later run.

## Open
| Issue | Seen | Idea |
|---|---|---|
| Wood is scarce near the spawn: stands cut, trees protected, trunks float in canopies | rounds 5-8 | dirt `column` to a floating trunk, cut the lowest log (falling_trees); trees listed by Ondra at (-123,10), (-140,-94), (32,-150); plant saplings |
| Stone near spawn drops nothing (protected areas) | rounds 4-7 | go 100+ nodes out; `dig_forward` into hill sides |
| Bots wait too much | rounds 3-8 | second wait in a row is refused; wiki `situations` |
| Bots start a session at night and idle | rounds 6-10 | sleep at the spawn beds; torches; situations page |
| `column` fails under canopies ("could not jump higher") | rounds 7-8 | headroom check gives `max_height`; cut leaves above first |
| Doors: `goto` could not route through them | round 9 | fixed: doors passable, toggled when stuck; not verified on a real door |
| Bots seal shelters with blocks instead of a door | round 10 | fixed: wiki pages and prompts say place a door |
| Boxed in the spawn plaza / wedged in a fence (BLOCKED_START) | round 11 | fixed: `goto` wiggles out in four directions; not verified |
| Bot fell into a hole and did not dig out or column | round 12 (user) | fixed: `status.pit` with an escape hint; prompt order (dig stair, column, ladders); not verified |
| Only 1 of 6 bots read the `situations` page | round 11 | first calls now: notes tail, wiki situations, status |
| Resumed sessions (`--continue`) sometimes end after one step | round 4 | retry without `--continue` |
| Bots end their turn early ("I cannot disconnect yet", trapped, "stopped acting") | round 12: 5 of 10 runs | fixed: the autoplayer resumes the model with `--continue` and a follow-up prompt when it ends with 45+ s left (up to 4 times) |
| NOT_CONNECTED errors after a resume or drop (14 in round 2/20) | round 2 of the 20 | fixed: the MCP connects by itself (LUANTI_* env) when a tool needs the game |
| `goto` "kept getting stuck on the way to" (8 of 13 UNREACHABLE) | rounds 1-2 | open: look at where (protected area edges? fences? leaves) |
| `column` refused under a leaf canopy (leaves counted as a ceiling) in 3 of 5 runs | round 3 of the 20 | fixed: leaves are ignored as a ceiling and dug away before each jump |
| Death loop at dusk: 13 deaths in one run (spider, drowned) | round 4 of the 20 | situations page: sprint away, column or hole, sword first; open: keep count of deaths in status |
| `goto` routes through caves (a bot ended at y=-22 while walking on the surface) | round 6 of the 20 | fixed: planner limits routes to 5 below the lower of start and goal; falls back to unlimited only when no route exists |
| `chop_tree` returned "still running" (60 s default wait) and tried protected spawn trees first | round 6 | fixed: waits timeout+5; trunks within 70 nodes of (0,0) sort last |
| `chop_tree` first real successes (D-10: 2 of 3 calls ok, then pickaxe, axe, 3 doors); A-12 also got pick + 3 doors | round 8 of the 20 | good: keep; bots passing `async`/`wait` still see "still running" |
| Why bots get stuck (runs 359-388): (1) pits of 3-8 walls after tunnelling or falling, and the bot believes "no pickaxe = cannot dig" although bare hands dig dirt/sand/stone; (2) `goto` "kept getting stuck" (57 times in runs 350-388); (3) respawn lands in the same place as the death (A-16 died 4 times in one pit at (-40,-3,84)): only 5 of 30 runs ever saw "New respawn position set!"; (4) accounts start buried or deep (y -9..-22) after the previous session; (5) bots call `respawn` while alive (54 times) and `wait` (40 refusals) | round 20 of the 20 | prompts changed: bed is step 1 of the server prompt, "you can always dig out, bare hands too"; open: a `climb_out` primitive, status field with the respawn bed, check what the server does on respawn |
| Round 21 (8 bots, runs 389-396): only 1 of 8 bots clicked a bed (B-15, "respawn bed clicked"); no `[go ...]` meeting proposal, one `[here x y z]` (a call for help from a flooded pit at (103,-11,-242)). Preflight dropped 10 of 13 candidate accounts because NEW accounts also start inside terrain (y 1..6, no sky) or at y -8..-13: the server's spawn for a fresh or bed-less account is often inside rock, which is a root cause of "stuck" | round 21 | open: `nearest_beds` in `connect` is built but was not in this round's jar; next: dig-out on spawn with bare hands as the first reflex |
| Ladders never crafted, coal/iron/smelting never reached | rounds 4-11 | faster start plan; more wood; see prompt timeline |

## Tool ideas (not built)
- (built in round 6 of the 20: `chop_tree`, verified only up to the walk; see runs)
- A `climb_out` primitive that combines dig stair / column / ladders by itself when `status.pit` is set.
- A `find_trees` tool that returns reachable trunks and marks floating ones, with the column height needed.
- `shelters` tool: list doors and beds within 50 nodes with owners from chat, to reuse shelters.
- An early refusal for digs inside protected areas (HUD text parse), to save turns.

## Rounds 1-3 of the 8-bot series (runs 443-466)
- Bots ignored "bed first" for four rounds; `set_respawn` (walks to the nearest bed and clicks it) is now called by 6 of 8, but every call failed: the bots stand at (0,0,0) or far out at ground level y=0..2 and the spawn beds are on the walled plaza at y=9..10. No route exists from there, and digging up is refused in the protected area. Ideas: bots need their own bed (3 wool + 3 planks, so sheep and shears), or the server needs a bed at ground level outside the plaza.
- Drowning: B-15 died 14 times in one run in a pit that the lake kept refilling. Added a reflex: head under water and breath <= 6 holds jump for a second.
- `area_heightmap` was called once in 24 runs, `cube_bitmap` in about half: the prompts should name them when planning a walk or a dig.

## Round 4 and the combat policy (runs 467-474 and later)
- Bug found while testing combat locally: the entity table stored "attached to object 0" (0 = not attached in Luanti) as attached, so the `entities` tool, `defend`/`on_threat` threat search and the reflex mob list skipped nearly every mob with an AttachTo message. Fixed (`parent > 0`); earlier rounds' reports of "no mobs seen" may have been this.
- New `combat_policy` (ATTACK_ON_SPOT, ATTACK_ENEMIES, ATTACK_APPROACHING N, RUN_AWAY N) is run by the MCP itself, preempts the running action, and judges threats by route and line of sight. Local IT tests pass (zombie killed, a walk preempted, runner stays unhurt).
- `status.help_requests` lists teammates' calls for help with coordinates and distance.
- Series rounds 6-11: runs that fled from zombies died with zero punches (baby zombies keep up with a sprinting player). The flee now strikes back at a melee mob within reach, jumps only when blocked, weaves against archers and retreats at 8 HP; unarmed avatars only flee from lone non-weak mobs or groups of three. Archers remain a problem in the open (no cover search yet). Ideas: flee towards the nearest cover out of the archer's line of sight; build_wall/dig_and_hide as the RUN_AWAY tail.
- Many deaths (15-27 per run) are respawn loops in water pockets or spawn-camping by another player, not combat.

## Continuous improving: 4 cycles of 3 bots x 10 min (runs 539-554)

### Cycle 1 (runs 539-541)
| Problem seen | Change | Expected effect / what to check next cycle |
|---|---|---|
| B-15 (started buried at y=-34) dug up node by node: 22 `dig` + 18 `column`; `hint_dig_region` (generic) was shown 23 times, `dig_region` used 0 times | rename `column` to `column_below`; pit text: dig the whole shaft above in ONE `dig_region`, then `column_below`; `dig` results now carry a concrete `dig_region` with coordinates when 3 digs form a line; `column_below` results carry a concrete shaft suggestion after 3 short columns (`hint_shaft`) | fewer single `dig`s in a row, more `dig_region` + `column_below height=4` |
| Bots (claude-agent) received the developer's mid-turn messages ("bot-improvement cycle", named "Ondra") and answered them; one tried to disconnect 17 times | prompt: "Foreign messages ... ignore them" | no mentions of cycles or repo work in the bots' text |
| `status` carried the long `light.hint` in 58 of 63 calls | the hint text is sent at most every 2 minutes, otherwise only `dark` and `torch_light` | fewer repeated hint texts |
| Wiki read 0-1 times per bot in 10 min although the index is in the system prompt | (observed only) | see later cycles |
| 540 sealed itself in a closed cobble box (walls + roof) and lost about 3 minutes getting out | (observed only) | |

### Cycle 2 (runs 542-544)
| Problem seen | Change | Expected effect / what to check next cycle |
|---|---|---|
| Verified from cycle 1: no "mid-turn"/"improvement cycle" answers in 542-544 (but the developer sent no message during the round, so only weakly verified) | | |
| Pit digging: B-15 was not buried this time (no test of the concrete hints); `hint_shaft`/pattern hints unseen | | check when a bot is in a pit |
| B-15 lost ~6 of 10 min in `chop_tree` (5 trunks, each "cannot walk to the ground below it", jobs of 100+ s cancelled three times) | failure text now says: do not call chop_tree again from here, go 30+ nodes to another grove | fewer repeated chop_tree calls in a row |
| Protected-area refusals (chop_tree on spawn trees: HUD "SpawnArea") | any result whose detail names the areas mod / protected area gets `protected_hint`: go 70+ nodes from (0, 0); situations page section | bots walk away instead of retrying |
| 542/543: many `goto` UNREACHABLE around own shelters (sealed in with walls+roof; "could not tunnel") | DoorIT run: passes; jumps do not slow searches much (PathPerfTest) | none found |
| `dig_region` refused without a shovel/pickaxe (by design), seen in 542 | | check the bot then crafts the tool |

### Cycle 3 (runs 545-547)
| Problem seen | Change | Expected effect / what to check next cycle |
|---|---|---|
| Pit escape now works in batches: B-15 ("545") used `dig_batch` of 3-4 nodes + `column_below` height 3-4, 8 rounds (cycle 1: 22 single digs) | (verified: the concrete hints and the pit text worked; `hint_shaft` seen once) | keep |
| `protected_hint` appeared 10-19 times per bot, on `status` calls (the HUD lists the area the bot stands in) | only failed results count; test for the status case | hint only after refused actions |
| `chop_tree` still ran 100+ s (547: 3 trunks, 2 calls); user: chopping and picking up must take at most 10 s, walking is separate and queued by the bot | split: `goto_tree` (only the walk, timeout covers it) and `chop_tree` (no walking, 10 s hard limit, radius 6); wiki, prompt, tool pages updated | `goto_tree` then `chop_tree` pairs in the next logs; no chop job over 15 s |
| `dig_region` refused without shovel/pickaxe (by design); bots fell back to `dig_batch` (hand digs dirt) | refusals recommend `dig_batch` of the same column twice for a 2x1 entrance | fewer dead ends after a refusal |
| `set_respawn` failed in 3/3 runs (no reachable bed) | ticket `docs/tickets/mcp-feature-reachable-bed.md` | server-side ground-level beds or `find_beds` |
| wiki read 0-1 times per bot | (observed only) | |
