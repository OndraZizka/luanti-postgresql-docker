# use_item

Called as `luantibot_use_item`.

Use, activate, or hold an item, optionally aimed at a node or entity.

## Arguments

- `item` (string): Item name to use; optional when using the selected slot.
- `slot` (integer): Optional inventory slot to select before use.
- `mode` (string (use, activate, hold); required, default "use"): Use mode: use, activate, or hold.
- `seconds` (number; default 0.0): Duration to hold the item, in seconds.
- `x` (integer): Optional target node x coordinate.
- `y` (integer): Optional target node y coordinate.
- `z` (integer): Optional target node z coordinate.
- `entity` (integer): Optional target entity id.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
