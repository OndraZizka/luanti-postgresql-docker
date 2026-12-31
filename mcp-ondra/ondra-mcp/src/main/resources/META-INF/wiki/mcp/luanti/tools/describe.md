# describe

Called as `luantibot_describe`.

Describe the item or node's groups, tool use, hardness, and food value. It needs either item or node.

## Arguments

- `item` (string): Item or node name.
- `node` (string): Node name; use instead of item.

## Result

Returns `{ ok, reason, detail, state }`. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
