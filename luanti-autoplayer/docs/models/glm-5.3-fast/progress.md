# Progress: opencode-go/glm-5.3-fast

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-glm53fast — model-glm.log

- wall time 04:48, 14 model steps, 21 tool calls (2 chat), top tools: status×4, map×3, chat×2, build_shelter×2, find_blocks×2, goto×2
- Fast, 14 steps, but only 2 chat lines; ended stuck in a dirt pocket (BLOCKED_START, since fixed) and wrapped up early with nothing built. (played as McpTest at the time)

## 2026-12-30 — Mcp-glm53fast — par-glm2.log

- wall time 05:29, 16 model steps, 28 tool calls (1 chat), top tools: node_at×6, goto×5, status×2, map×2, entities×2, chat_read×2
- Round 2: only 16 steps, never called fill_region, 1 chat line; stayed to the 300 s limit but built nothing; goto failed once.

## 2026-12-30 — Mcp-glm53fast — run-51.log

- wall time 07:19, 13 model steps, 27 tool calls (4 chat), top tools: node_at×7, chat×4, dig_region×3, status×2, inventory×2, connect×1
- fill_region calls: 0. Final summary: Disconnected at 416 s connected (past the 300 s hard cap). Here's the honest end-of-run report:

## 2026-12-30 — Mcp-glm53fast — run-59.log

- wall time 07:36, 25 model steps, 37 tool calls (4 chat), top tools: map×6, goto×5, node_at×4, chat×4, status×2, dig_region×2
- fill_region calls: 1. Final summary: Disconnected cleanly at ~407s connected time. Session summary:

## 2026-12-30 — Mcp-glm53fast — run-74.log

- wall time 09:50, 34 model steps, 54 tool calls (7 chat), top tools: goto×9, chat×7, dig_region×4, place×4, status×3, map×3
- fill_region calls: 1. Final summary: Disconnected. Here's the session summary:

