# Running an agent

Whenever you launch an agent run, print a banner for the user right after starting it, with:

1. When it was launched (date and time).
2. For how long it runs (the `--duration`, and the timeout if one is set).
3. Which server (`user@host`, and the port if it is not the default).
4. On a new line, a Linux command to follow the log, for example `less +F /tmp/opencode/<log file>` (`+F` follows the file like `tail -f`; Ctrl-C stops following, `q` quits).

Example:

```
🤖 Agent launched 2026-12-31 18:28:42 | runs 5m (timeout 20m) | server McpTest@luanti.zizka.ch
   less +F /tmp/opencode/autoplayer-run3.log
```
