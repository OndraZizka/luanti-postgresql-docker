# notes

Called as `luantibot_notes`.

Keep short notes between sessions. `append` saves one line (at most 200 characters) such as where your shelter, trees or ore are, what worked or failed. `tail` reads the last notes. Your notes are kept per player name without the account number, in the `agents/<name>/notes.md` file of the MCP's working directory.

## Arguments

- `action` (string (append, tail); required): append or tail.
- `text` (string): For append: the single-line note, at most 200 characters.
- `count` (integer; default 15): For tail: how many of the last notes, 1 to 200.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
