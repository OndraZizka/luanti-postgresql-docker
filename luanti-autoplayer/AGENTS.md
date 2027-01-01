## Continuous improving

Use this skill when asked to "cycle N times" (or to keep improving). The user may also state how many bots for how long; otherwise use the defaults below.

1) **Run** several bots for several minutes; by default 5 bots for 8 minutes (`--duration=8m`), fresh sessions, reusing the `Mcp-` accounts.
   Print the banner (bold table of players and log paths) before each run, and never rebuild the MCP jar while a round is running.
2) **Observe** the logs (`/tmp/opencode/run-N.log`, `sc/run-summary.py`, `docs/runs/`) and the other reports from the game: chat, deaths, `status` fields
   (`reflex_log`, `help_requests`, `combat_policy`, `light`), notes in `agents/*/notes.md`, and MCP failures (`ok=false`, `reason`, `detail`).
3) **Deduce** what problems the agents might have, and how to push them towards solving them better.
   - You may adjust the default prompt (`src/main/resources/default-prompt.md`) when sure it helps. Keep it short; the details belong in the wiki.
   - You may add or edit a wiki page (`mcp-ondra/ondra-mcp/src/main/resources/META-INF/wiki/`, with an `index.txt` line): about actions, how to use the MCP,
     strategies, items, blocks, recipes, interactions with other players, architectural blueprints.
   - You may add a short line to `rule-reminders.md` or a hint in a tool result, when a rule is known but not followed.
   - You may propose new MCP tools as tickets in `docs/tickets/mcp-feature-<name>.md` (problem seen in the logs, proposed arguments and result, what it replaces).
   - **Verify** that the change helps: in the next round's logs check whether the bots used the changed input, read the new wiki page, used the MCP tool
     more (or less), or stopped hitting the failure. Write down the result (what changed, expected effect, observed effect) in `docs/issues.md`.
   - Commit each change (never `git add` `reference-codebases/` or `.codex/`).
   - For each problem discovered and a solution applied, append an entry to `docs/ADVANCEMENTS_DIARY.md` (date, problem seen, solution, result when known).
     The diary only documents the progress; the development bot should not depend on it (the facts worth keeping belong in the prompt, the wiki, the tool
     pages or `docs/issues.md`).
4) **Repeat** this cycle several times; by default 5 times. After the last one, summarize per cycle: the problems found, the changes, and whether they worked.

Rules of thumb: prefer fixing the tool or the feedback over adding prompt text; explain negatives instead of saying "never"; do not kill other people's bot
loops; destructive or fight tests belong on the local docker server (`mcp-ondra/scripts/it-server.sh`).
