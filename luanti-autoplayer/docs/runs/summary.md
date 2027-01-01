# Run statistics

335 valid runs (at least 3 model steps and 200 s). Source: `stats.csv`, one row per run, built by `sc/run-stats.py` from the gzipped logs in this folder.

| model | runs | wall s | steps | s/step | tokens (total) | tool calls | failed | chat sent | teammates seen | waits | fill_region | done reports |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| claude-agent/haiku | 235 | 459.6 | 51.6 | 8.9 | 7575682.8 | 70.7 | 13.2 | 2.9 | 2.6 | 7.4 | 0.3 | 0.1 |
| opencode/gpt-6-luna | 29 | 327.2 | 39.4 | - | 1649713.0 | 61.3 | 5.1 | 6.3 | 1.1 | 2.0 | 1.1 | 0.0 |
| opencode-go/deepseek-v4.1-flash | 18 | 335.2 | 29.5 | - | 1413573.6 | 44.4 | 6.9 | 3.6 | 0.3 | 2.2 | 1.1 | 0.0 |
| opencode-go/hy4-flash | 10 | 364.6 | 30.2 | - | 1261889.3 | 46.1 | 6.7 | 2.4 | 0.6 | 1.5 | 0.0 | 0.0 |
| opencode-go/kimi-k3.2-flash | 10 | 362.2 | 21.8 | - | 1010982.2 | 48.0 | 6.1 | 3.8 | 0.9 | 0.7 | 0.9 | 0.0 |
| claude-agent/haiku#xhigh | 9 | 930.6 | 103.4 | 9.5 | 12756318.0 | 126.9 | 21.1 | 5.3 | 10.0 | 6.6 | 0.6 | 0.3 |
| opencode-go/minimax-m4 | 8 | 411.9 | 17.1 | - | 697447.1 | 29.5 | 3.8 | 3.4 | 0.2 | 0.2 | 0.9 | 0.0 |
| opencode-go/glm-5.3-flash | 5 | 603.0 | 26.6 | - | 914926.2 | 32.6 | 7.6 | 2.4 | 0.0 | 1.0 | 0.2 | 0.0 |
| opencode-go/kimi-k3.1-pro-fast | 4 | 317.0 | 23.2 | - | 845525.0 | 36.5 | 4.0 | 4.8 | 0.8 | 1.0 | 1.0 | 0.0 |
| opencode-go/kimi-k3.1-pro | 4 | 401.8 | 33.0 | - | 1512635.8 | 50.0 | 6.5 | 5.5 | 1.2 | 3.2 | 0.8 | 0.0 |
| opencode-go/glm-5.3-fast | 3 | 495.0 | 24.0 | - | 1504029.7 | 39.3 | 4.7 | 5.0 | 1.3 | 0.0 | 0.7 | 0.0 |

Columns in `stats.csv`: run, player, model, planned duration, wall seconds, model steps, token counts (in, out, reasoning, cache read/write, total), model time and seconds per step (only in logs from run 175 on), tool calls and failures with the top failure reasons, per-tool counts, chat sent/read/seen, teammates seen, goals seen from Ondra, goal acknowledgements, done reports, respawns, the last thing the bot said. Token counts are only in runs from about 142 on; `-` means not recorded.
