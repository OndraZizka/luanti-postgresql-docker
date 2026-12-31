# Progress: opencode-go/hy4-flash

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-hy4flash — par-hy4.log

- wall time 06:27, 31 model steps, 53 tool calls (1 chat), top tools: status×7, find_flat_patch×6, map×5, inventory×4, look_around×4, find_blocks×4
- 31 steps, only 1 chat line, no finished house; overran the timer (6:27 wall, 363 s connected); used find_flat_patch 6 times but never fill_region to completion.

## 2026-12-30 — Mcp-hy4flash — par-hy42.log

- wall time 05:22, 32 model steps, 51 tool calls (2 chat), top tools: node_at×11, status×5, map×5, goto×5, inventory×3, path_check×3
- Round 3: 32 steps, 1 fill_region and 2 dig_region calls, started a ring but a spider killed it inside the unfinished ring; 2 chat lines; stayed to the timer (5:22).

## 2026-12-30 — Mcp-hy4flash — run-46.log

- wall time 05:17, 17 model steps, 31 tool calls (3 chat), top tools: status×5, inventory×3, map×3, chat×3, goto×3, chat_read×2
- fill_region calls: 0. Final summary: Disconnected at the 300-second target.

## 2026-12-30 — Mcp-hy4flash — run-53.log

- wall time 06:27, 24 model steps, 56 tool calls (1 chat), top tools: node_at×27, goto×6, map×4, inventory×3, status×2, chat_read×2
- fill_region calls: 0. Final summary: Session ended at the 300-second hard limit (status showed 368s). No house was built.

## 2026-12-30 — Mcp-hy4flash — run-65.log

- wall time 05:23, 31 model steps, 41 tool calls (3 chat), top tools: status×6, inventory×3, map×3, path_check×3, chat×3, place_batch×3
- fill_region calls: 0. Final summary: Session ended at the 5-minute target. Factual summary:

## 2026-12-30 — Mcp-hy4flash — run-77.log

- wall time 05:27, 30 model steps, 46 tool calls (2 chat), top tools: map×7, inventory×4, goto×4, node_at×4, status×3, place×3
- fill_region calls: 0. Final summary: Session ended at the 300-second target and disconnected.

## 2026-12-30 — Mcp-hy4flash — run-95.log

- wall time 05:24, 34 model steps, 51 tool calls (3 chat), top tools: entities×8, status×7, map×5, inventory×4, dig×4, find_flat_patch×3
- fill_region calls: 0. Final summary: Session ended at the 300-second target without a finished house.

## 2026-12-30 — Mcp-hy4flash-1 — run-124.log

- wall time 05:27, 26 model steps, 45 tool calls (3 chat), top tools: goto×6, status×5, map×5, find_flat_patch×4, inventory×3, chat_read×3
- persistent account; fill_region calls: 0. Final summary: Disconnected at the 300-second target.

## 2026-12-31 — Mcp-hy4flash-1 — run-129.log

- wall time 05:23, 28 model steps, 38 tool calls (2 chat), top tools: map×8, status×4, goto×4, hold_keys×3, wait×3, respawn×2
- persistent account; fill_region calls: 0. Final summary: ## Summary

## 2026-12-31 — Mcp-hy4flash-1 — run-140.log

- wall time 06:14, 29 model steps, 43 tool calls (3 chat), top tools: goto×8, map×7, status×6, inventory×3, chat×3, dig_region×3
- persistent account; fill_region calls: 0. Final summary: Session ended at the 300s target. Summary of what happened:

## 2026-12-31 — Mcp-hy4flash-2 — run-145.log

- wall time 05:18, 22 model steps, 32 tool calls (2 chat), top tools: goto×6, status×5, map×4, inventory×2, find_flat_patch×2, find_blocks×2
- persistent account; fill_region calls: 0. Final summary: Session complete at the 300-second target.

## 2026-12-31 — Mcp-hy4flash-3 — run-153.log

- wall time 10:26, 61 model steps, 78 tool calls (2 chat), top tools: status×11, goto×7, inventory×5, map×4, find_blocks×4, recipes×4
- 10-minute run, persistent account; fill_region calls: 0. Final summary: Session ended at the 600-second limit as `Mcp-hy4flash-3`.

