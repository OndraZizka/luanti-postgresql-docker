# AI players registered on luanti.zizka.ch

One account per model, so that each model's behaviour can be told apart in game and in the logs. The accounts were created
on 2026-12-30 by logging in with a new name: the Luanti server offers `FIRST_SRP` for unknown names and the login itself
creates the account (the `mcp-ondra` `connect` tool reports `registered_new_account`). They all use the shared test
password; it is not stored here. None of them has extra privileges.

Luanti limits names to 20 characters, so `McpTest-deepseek-v41-flash` is not possible. The name is `Mcp-` plus the model id
without provider, variant, a leading `claude-` or `gpt-`, and all dots and dashes, cut to 20 characters. The autoplayer
derives it itself: `sc/run.sh auto@luanti.zizka.ch --model=opencode-go/glm-5.3-fast` plays as `Mcp-glm53fast`
(`PlayerNames.kt`).

| Player | Model |
|--------|-------|
| `McpTest` | any (the original test account, used for the prompt-tuning runs; has `give`) |
| `Mcp-deepseekv41flash` | `opencode-go/deepseek-v4.1-flash` |
| `Mcp-glm53fast` | `opencode-go/glm-5.3-fast` |
| `Mcp-kimik32flash` | `opencode-go/kimi-k3.2-flash` |
| `Mcp-hy4flash` | `opencode-go/hy4-flash` |
| `Mcp-haiku55` | `opencode/claude-haiku-5-5` |
| `Mcp-haiku` | `claude-agent/haiku` (Claude subscription); retired on 2026-12-30: it kept respawning inside solid stone at y=-23 |
| `Mcp-haiku-b` | `claude-agent/haiku` (replacement account) |
| `Mcp-6luna` | `opencode/gpt-6-luna` |
| `Mcp-mimov26flashfree` | `opencode/mimo-v2.6-flash-free` |

To register more accounts without playing:

```shell
cd mcp-ondra
ONDRA_IT_HOST=luanti.zizka.ch ONDRA_IT_PASSWORD=... ONDRA_IT_USERS=Mcp-name1,Mcp-name2 \
  mvn -q -pl ondra-skills -am test -Dtest=RegisterAccountsIT -Dsurefire.failIfNoSpecifiedTests=false
```

## Accounts per model, dropped when buried (from run 123)

Fresh accounts per run (runs 105 to 122) never get beyond the first five minutes, so since run 123 each model keeps one
persistent account `Mcp-<model>-<index>` (model id without provider, dots and dashes, cut to 12 characters). Before every
run, a preflight (`PreflightIT`) logs the account in and checks that it stands on open ground: not buried, and nothing
solid within 10 nodes above. An account that fails (buried or stuck in a cave) is dropped and the next index is used, so
a model's account is re-used until it is no longer usable. The index of each model is kept by the test driver.

| Player | Model | Notes |
|--------|-------|-------|
| `Mcp-glm53flash-1` | `opencode-go/glm-5.3-flash` | dropped: underground at y=-1 |
| `Mcp-glm53flash-2` | `opencode-go/glm-5.3-flash` | in use |
| `Mcp-kimik31pro-1` | `opencode-go/kimi-k3.1-pro` | dropped: underground at y=-11 |
| `Mcp-kimik31pro-2` | `opencode-go/kimi-k3.1-pro` | in use |
| `Mcp-hy4flash-1` | `opencode-go/hy4-flash` | in use |
| `Mcp-kimik32flash-1` | `opencode-go/kimi-k3.2-flash` | in use |
| `Mcp-minimaxm4-1` | `opencode-go/minimax-m4` | in use |
| `Mcp-glm53fast-1`, `Mcp-kimik31profa-1` | `glm-5.3-fast`, `kimi-k3.1-pro-fast` | models deprecated on 2026-12-31 |

Runs 105 to 122 used throw-away accounts `Mcp-<model>-<run number>` (for example `Mcp-6luna-105`); they are not listed one
by one, the run logs in `docs/models/*/progress.md` name the player of each run.
