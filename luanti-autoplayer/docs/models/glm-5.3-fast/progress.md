# Progress: opencode-go/glm-5.3-fast

One entry per 5-minute play-test on luanti.zizka.ch with the ondra MCP backend. Newest last.

## 2026-12-30 — Mcp-glm53fast — model-glm.log

- wall time 04:48, 14 model steps, 21 tool calls (2 chat), top tools: status×4, map×3, chat×2, build_shelter×2, find_blocks×2, goto×2
- Fast, 14 steps, but only 2 chat lines; ended stuck in a dirt pocket (BLOCKED_START, since fixed) and wrapped up early with nothing built. (played as McpTest at the time)

## 2026-12-30 — Mcp-glm53fast — par-glm2.log

- wall time 05:29, 16 model steps, 28 tool calls (1 chat), top tools: node_at×6, goto×5, status×2, map×2, entities×2, chat_read×2
- Round 2: only 16 steps, never called fill_region, 1 chat line; stayed to the 300 s limit but built nothing; goto failed once.

