# Progress: opencode-go/deepseek-v4.1-flash

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-deepseekv41flash — model-deepseek.log

- wall time 06:12, 22 model steps, 40 tool calls (4 chat), top tools: map×10, node_at×7, status×4, chat×4, inventory×3, build_shelter×2
- Built a 4x4 two-high ring with roof and torch via build_shelter (old tool); 4 chat lines; overran the 5 min timer by about a minute. (played as McpTest at the time)

## 2026-12-30 — Mcp-deepseekv41flash — par-deepseek2.log

- wall time 05:18, 28 model steps, 48 tool calls (1 chat), top tools: node_at×7, status×5, map×4, inventory×3, find_flat_patch×3, goto×3
- Round 2 (region tools + stay-until-timer): 2 fill_region + 1 dig_region calls, 3 failed place calls, 1 chat line; stayed to the timer (5:18). House not completed.

## 2026-12-30 — Mcp-deepseekv41flash — run-44.log

- wall time 05:15, 20 model steps, 32 tool calls (1 chat), top tools: dig×8, status×4, fill_region×3, entities×2, job_status×2, disconnect×2
- fill_region calls: 3. Final summary: Session complete at the 300 s target.

## 2026-12-30 — Mcp-deepseekv41flash — run-50.log

- wall time 05:17, 28 model steps, 48 tool calls (3 chat), top tools: node_at×9, goto×5, dig×4, status×3, inventory×3, map×3
- fill_region calls: 2. Final summary: Session ended at the 300-second mark.

## 2026-12-30 — Mcp-deepseekv41flash — run-57.log

- wall time 05:16, 25 model steps, 43 tool calls (7 chat), top tools: chat×7, status×4, inventory×4, wait×3, find_blocks×3, goto×2
- fill_region calls: 2. Final summary: Session ended at the 300-second limit and disconnected cleanly.

## 2026-12-30 — Mcp-deepseekv41flash — run-62.log

- wall time 05:17, 23 model steps, 31 tool calls (3 chat), top tools: inventory×5, status×3, chat×3, wait×3, fill_region×2, dig×2
- fill_region calls: 2. Final summary: Session summary (5m target reached, disconnected at 303s):

## 2026-12-30 — Mcp-deepseekv41flash — run-68.log

- wall time 05:16, 23 model steps, 30 tool calls (4 chat), top tools: chat×4, status×3, wait×3, inventory×2, batch×2, job_status×2
- fill_region calls: 2. Final summary: Session complete — disconnected right at the 300s target.

## 2026-12-30 — Mcp-deepseekv41flash — run-71.log

- wall time 05:20, 37 model steps, 59 tool calls (8 chat), top tools: status×12, chat×8, dig_region×7, hold_keys×5, find_flat_patch×4, goto×4
- fill_region calls: 0. Final summary: Session ended at the 300-second target and disconnected cleanly. Here's the honest debrief:

## 2026-12-30 — Mcp-deepseekv41flash — run-80.log

- wall time 05:17, 21 model steps, 27 tool calls (3 chat), top tools: status×4, chat×3, goto×3, dig_region×3, inventory×2, fill_region×2
- fill_region calls: 2. Final summary: Session complete — disconnected at 303 s connected (300 s target), HP 9, no deaths, no hostiles encountered.

## 2026-12-30 — Mcp-deepseekv41flash — run-84.log

- wall time 05:17, 29 model steps, 41 tool calls (2 chat), top tools: status×7, hold_keys×6, look_at×5, find_flat_patch×4, goto×4, respawn×4
- fill_region calls: 0. Final summary: Session summary (5:01 connected, disconnected at the 300 s target):

## 2026-12-30 — Mcp-deepseekv41flash — run-90.log

- wall time 05:15, 30 model steps, 47 tool calls (2 chat), top tools: node_at×9, status×6, map×6, hold_keys×4, disconnect×4, path_check×3
- fill_region calls: 0. Final summary: Disconnected at the 300-second session limit. Here's the honest rundown:

## 2026-12-30 — Mcp-deepseekv41flash — run-98.log

- wall time 05:16, 29 model steps, 36 tool calls (2 chat), top tools: goto×8, status×4, dig_batch×3, node_at×3, hold_keys×3, chat×2
- fill_region calls: 0. Final summary: Session over — disconnected cleanly at the 300-second target.

## 2026-12-30 — Mcp-deepseekv41flash — run-104.log

- wall time 05:17, 27 model steps, 49 tool calls (4 chat), top tools: node_at×10, map×9, status×6, chat×4, inventory×3, path_check×2
- fill_region calls: 0. Final summary: Session summary:

## 2026-12-30 — Mcp-deepseekv41-107 — run-107.log

- wall time 05:16, 24 model steps, 34 tool calls (4 chat), top tools: chat×4, status×3, inventory×3, find_flat_patch×3, map×3, goto×3
- fill_region calls: 1. Final summary: Session complete at the 300-second limit.

## 2026-12-30 — Mcp-deepseekv41-111 — run-111.log

- wall time 05:18, 28 model steps, 39 tool calls (5 chat), top tools: status×6, chat×5, wait×5, goto×4, inventory×3, map×3
- fill_region calls: 0. Final summary: Session over (disconnected at 303 s). Here's the honest summary:

## 2026-12-30 — Mcp-deepseekv41-116 — run-116.log

- wall time 05:33, 22 model steps, 29 tool calls (3 chat), top tools: dig_batch×4, status×3, chat×3, fill_region×3, inventory×2, find_flat_patch×2
- fill_region calls: 3. Final summary: Session ended at the 314 s mark (past the 300 s target), disconnected cleanly.

## 2026-12-30 — Mcp-deepseekv41-119 — run-119.log

- wall time 05:24, 19 model steps, 26 tool calls (3 chat), top tools: map×4, goto×4, chat×3, status×2, find_flat_patch×2, job_status×2
- fill_region calls: 0. Final summary: Session ended at the 300s limit (307s connected). Summary:

## 2026-12-30 — Mcp-deepseekv41-122 — run-122.log

- wall time 05:18, 38 model steps, 51 tool calls (4 chat), top tools: status×12, goto×5, inventory×4, find_flat_patch×4, chat×4, respawn×4
- fill_region calls: 0. Final summary: Session ended at 301 s connected. Final summary:

## 2026-12-31 — Mcp-deepseekv41f-1 — run-144.log

- wall time 05:16, 32 model steps, 52 tool calls (4 chat), top tools: status×10, map×6, chat×4, inventory×3, find_flat_patch×3, node_at×3
- persistent account; fill_region calls: 3. Final summary: Session complete at 302 s connected. Final summary:

## 2026-12-31 — Mcp-deepseekv41f-1 — run-152.log

- wall time 10:26, 76 model steps, 126 tool calls (3 chat), top tools: hold_keys×22, stop×14, status×13, map×10, goto×10, find_blocks×7
- 10-minute run, persistent account; fill_region calls: 0. Final summary: Disconnected at the 600-second limit. Here's my honest session report.

