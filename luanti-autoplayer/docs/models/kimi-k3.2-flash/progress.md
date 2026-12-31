# Progress: opencode-go/kimi-k3.2-flash

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-kimik32flash — model-kimi.log

- wall time 05:11, 16 model steps, 37 tool calls (1 chat), top tools: node_at×8, map×4, find_blocks×4, status×3, inventory×2, job_status×2
- 16 steps, 1 chat line, no house; got rubber-banded and ran out of time; used find_blocks/node_at heavily. (played as McpTest at the time)

## 2026-12-30 — Mcp-kimik32flash — par-kimi2.log

- wall time 05:35, 16 model steps, 30 tool calls (2 chat), top tools: status×6, find_flat_patch×3, inventory×2, look_around×2, map×2, chat×2
- Round 3: only 16 steps, never used fill_region; mobs camped the respawn point and it disconnected at 314 s without a build; 2 chat lines.

## 2026-12-30 — Mcp-kimik32flash — run-47.log

- wall time 05:14, 21 model steps, 45 tool calls (4 chat), top tools: status×9, inventory×4, chat×4, goto×4, map×3, find_flat_patch×2
- fill_region calls: 1. Final summary: Session finished and disconnected near the 300-second target.

## 2026-12-30 — Mcp-kimik32flash — run-56.log

- wall time 05:31, 21 model steps, 59 tool calls (4 chat), top tools: node_at×21, status×5, map×5, chat×4, find_blocks×4, disconnect×3
- fill_region calls: 1. Final summary: Disconnected cleanly at the 300-second session limit.

## 2026-12-30 — Mcp-kimik32flash — run-64.log

- wall time 05:39, 25 model steps, 42 tool calls (3 chat), top tools: status×8, dig×4, disconnect×4, map×3, chat×3, respawn×3
- fill_region calls: 0. Final summary: Run finished and disconnected at the 300s original-elapsed boundary (299–300s from first connect). No house was built — the entire run was spent trapped in an underground respawn/suffocation lo

## 2026-12-30 — Mcp-kimik32flash — run-73.log

- wall time 05:51, 19 model steps, 35 tool calls (2 chat), top tools: status×6, map×3, chat_read×3, find_blocks×3, node_at×3, respawn×2
- fill_region calls: 0. Final summary: Disconnected cleanly at `connected_for_seconds: 322` (just over the 300s hard cap; the final batch ran past 300 before returning).

## 2026-12-30 — Mcp-kimik32flash — run-83.log

- wall time 05:29, 19 model steps, 53 tool calls (4 chat), top tools: node_at×12, map×9, status×6, chat×4, chat_read×3, entities×3
- fill_region calls: 0. Final summary: ## Run summary

## 2026-12-30 — Mcp-kimik32flash-1 — run-125.log

- wall time 05:47, 31 model steps, 62 tool calls (4 chat), top tools: status×13, goto×7, inventory×5, find_flat_patch×5, look_around×4, chat×4
- persistent account; fill_region calls: 0. Final summary: Disconnected cleanly (`link: OFFLINE`). The 300s boundary was overshot to 319s of connected time because a running batch job outlasted its deadline and the following status poll; I disconnected

## 2026-12-31 — Mcp-kimik32flash-1 — run-130.log

- wall time 05:21, 19 model steps, 41 tool calls (4 chat), top tools: status×7, inventory×4, chat×4, batch×3, dig_region×2, find_blocks×2
- persistent account; fill_region calls: 1. Final summary: ## Run summary (disconnected at `connected_for_seconds` = 304 of 300s)

## 2026-12-31 — Mcp-kimik32flash-1 — run-141.log

- wall time 05:15, 16 model steps, 30 tool calls (4 chat), top tools: status×4, chat×4, inventory×3, job_cancel×3, find_flat_patch×2, look_around×2
- persistent account; fill_region calls: 2. Final summary: Disconnected at the 300s session limit (`connected_for_seconds: 302`).

## 2026-12-31 — Mcp-kimik32flash-1 — run-146.log

- wall time 05:24, 24 model steps, 54 tool calls (6 chat), top tools: status×10, chat×6, inventory×4, fill_region×4, find_flat_patch×3, chat_read×3
- persistent account; fill_region calls: 4. Final summary: Session ended cleanly at the 300-second target (`connected_for_seconds: 301`, `disconnect` confirmed `OFFLINE`).

## 2026-12-31 — Mcp-kimik32flash-1 — run-154.log

- wall time 10:51, 23 model steps, 59 tool calls (3 chat), top tools: node_at×13, inventory×5, map×5, batch×5, status×4, goto×4
- persistent account; fill_region calls: 0. Final summary: Disconnected cleanly at the 10-minute session boundary.

