# Luanti Autoplayer

A Kotlin/Maven launcher for the [`elliott-wen/luanti-bot`](https://github.com/elliott-wen/luanti-bot)
stdio MCP server. OpenCode starts and connects to the MCP server; the custom
`autoplayer` agent gets only the `luantibot_*` tools. Choose an OpenCode model
with `--model=PROVIDER/MODEL[#VARIANT]` or use the default model from your
OpenCode configuration.

The MCP server is the `mcp-server/` Git submodule of
[`elliott-wen/luanti-bot`](https://github.com/elliott-wen/luanti-bot), based on
upstream commit `2da1797` with local chat-reading and connection-greeting
support. The upstream checkout has no `LICENSE` file, so check its licensing
before redistributing it.

## MCP backends

The agent sees the MCP server as `luantibot` (`luantibot_*` tools) with `--mcp=python` and as `luantimcp` (`luantimcp_*` tools)
with `--mcp=ondra`; the prompts are written with the `luantibot_` prefix and rewritten per backend when rendered. `--mcp=`
chooses the implementation (or set `AUTOPLAYER_MCP`):

| `--mcp=` | Server | Notes |
|----------|--------|-------|
| `python` (default) | upstream `mcp-server/` (Python luantibot) | 21 tools |
| `ondra` | `mcp-ondra/` (Kotlin, native protocol client) | 46 tools: adds `build_shelter`, `equip_armor`, `eat`, `recipes`, `map`, jobs, reflexes; needs `cd mcp-ondra && mvn -q -pl ondra-app -am package -DskipTests` |

The layer between them is in `src/main/resources/backends/`: `python.md` and `ondra.md` map Luanti/Mineclonia
actions (build a shelter, gather, fight, craft, observe) to the tool calls of that backend and are inserted into the
prompt; `ondra.json` is the config overlay that swaps the server entry of `opencode.json`. Prompt files may contain
`{{#ondra}}...{{/ondra}}` and `{{#python}}...{{/python}}` blocks that apply to one backend only.
`prompts/luanti-zizka-ch.md` is the server-specific prompt of the Mineclonia demo server (`--prompt-file=`).

```shell
LUANTI_PASSWORD=... luanti-autoplayer/sc/run.sh 'McpTest@luanti.zizka.ch' --mcp=ondra --prompt-file=prompts/luanti-zizka-ch.md
```

## Requirements

- Java 17 or newer and Maven
- Python 3.8+ and the system `libzstd` library
- OpenCode CLI (`opencode`) configured with a usable model/provider
- Access to a Luanti server where you are authorized to connect

## Run

From the repository root or this directory, provide the Luanti username and
host. The port defaults to `30000`; turns default to `1000`.

```shell
luanti-autoplayer/sc/run.sh 'OndraBot@127.0.0.1' --turns=1000 --model=opencode/gpt-6-luna#high
```

Use `--model=CHOOSE` to select from the favorites interactively:

1. `opencode/gpt-6-luna#high`
2. `ollama/gemma4:e4b`
3. `opencode/claude-haiku-5-5` (latest Haiku ID in the installed catalog)
4. `opencode/deepseek-v4.1-flash-free`

The chooser needs an interactive terminal. You can still pass any other
available OpenCode model directly with `--model=PROVIDER/MODEL[#VARIANT]`.

The password can be included as `USER:PASSWORD@HOST[:PORT]`. If omitted (or
empty, as in `USER:@HOST`), the script asks for it without echoing:

```shell
luanti-autoplayer/sc/run.sh 'OndraBot@luanti.example:30000' --turns=1000
luanti-autoplayer/sc/run.sh 'OndraBot:YOUR_PASSWORD@luanti.example'
```

Putting a password in a command-line argument can expose it in shell history or
process listings; prefer the interactive prompt. `LUANTI_PASSWORD` can also be
used instead of the prompt.

Options use `--name=value` syntax:

- `--turns=N`: decision rounds, 1–1000 (default 1000)
- `--duration=N[s|m|h]`: connected play duration, 1s–180m (default `5m`)
- `--timeout-minutes=N`: whole-run timeout, 1–180 (default 180)
- `--model=PROVIDER/MODEL[#VARIANT]`: OpenCode model; otherwise use its configured default
- `--opencode=PATH`: OpenCode executable (default `OPENCODE_BIN` or `opencode`)
- `--prompt-file=PATH`: append custom instructions to the default prompt; relative paths resolve from this module's root

For example, add the bundled Ondra/chat-riddle rules with
`--prompt-file=src/test/prompts/custom-AdasEasyServer.md`; use
`--duration=10m` for a ten-minute session.

The launcher starts OpenCode with a private server so the Luanti host, username,
port, and password are available to that run's MCP process (rather than relying
on environment values captured by a shared OpenCode service). OpenCode's startup
logs show MCP connection status; that only confirms tool-server readiness, not
game login. The project config disables the globally configured Context7 and
Thunderbird servers; the global OpenCode Console server may remain connected.
The agent itself is still permitted to use only `luantibot_*` tools.
OpenCode CLI output is streamed with elapsed-time prefixes (debug logging is
enabled); while it is quiet, the launcher prints a heartbeat every 15 seconds.
Password text is redacted from streamed output.

The default AI instructions are in `src/main/resources/default-prompt.md`;
`default-prompt.md` in this module's root is a symlink to that resource. On
successful connection, the Luanti MCP server posts one greeting to game chat
with the bot's username and current coordinates. The prompt tells the bot not to
duplicate it; it also asks the bot to read new chat and reply politely without
repeating itself or flooding chat. The server buffers up to 100 incoming
messages for `luantibot_chat_read`, exposes connected elapsed time, and provides
a wait tool so the prompt can keep the session active for the requested
duration (default five minutes). The
default routine explores, gathers wood, crafts basic stone tools, builds a
simple shelter, mines resources, and greets new arrivals. A standalone
`src/main/resources/luanti-survival-tutorial.md` field guide is prepended to
the prompt. The routine first builds a 6-by-6, two-block-high shelter, then
uses the MCP's reported approximate day/night phase to mine from a staircase
overnight and search for wood by day. Movement and action failures are prompts
to reassess rather than stop. Status includes Luanti's time-of-day clock and an
approximate `day_phase` (`night`, `dawn`, `day`, `dusk`, or `unknown`). Outgoing
chat messages are logged as `CHAT >>> <message>`. The runner also logs the
assembled initial prompt as `AI <<<`, assistant text and tool calls as
`AI >>>`, and tool results returned to the model as `AI <<<`. These are
OpenCode's exposed run events, not hidden provider-internal reasoning or a
byte-for-byte dump of every serialized model request. The MCP provides batch
digging and placement so short plans, including the shelter's 40 wall blocks,
can complete before the next AI turn. The MCP can turn toward nearby players
and open a crafting table, but does not currently have a reliable door-toggle
action. The optional custom prompt aims for `(0, 9, -100)` after the first
shelter and narrowly authorizes one-item `/give` commands for its eligible
players.

The direct Maven launcher is also available from this directory:

```shell
LUANTI_PASSWORD='YOUR_PASSWORD' mvn compile exec:java \
  -Dexec.args="--host=127.0.0.1 --user=OndraBot --turns=1000 --duration=10m --model=opencode/gpt-6-luna#high --prompt-file=src/test/prompts/custom-AdasEasyServer.md"
```

Use a test world: the bot can move, dig, place, craft, fight, and chat, and
some of those actions persist in the world. The agent is restricted to the game
MCP tools and is instructed not to attack players, grief, or spam chat. The
custom prompt permits only narrowly scoped `/give` commands; server-side
privileges still control whether they work. AI instructions are not a
substitute for server-side permissions. The upstream README notes that the bot
does not send fall-damage packets and may be rejected by strict anti-cheat
configurations.
