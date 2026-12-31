# container

Called as `luantibot_container`.

Looks into chests and other containers, one or several at a time, tidies them, and moves items between them and your inventory. The avatar walks up to each container and opens it.

## One container (give x, y, z)

- `list`: what is inside, per inventory list (a chest has `main`).
- `take`: take `item` (up to `count`, or all of it) into your inventory.
- `put`: put `item` (up to `count`, or all you carry) into the container.
- `close`: close the container form.
- `sort`: merge partial stacks of the same item and pack the stacks to the front of the container.

## Several containers (omit x, y, z)

Only `list`, `sort` and `organize` work here. Give `positions` (up to 12 `[x, y, z]` triples) or leave them out to use every chest-like container within `radius` nodes of you (default 8, at most 16; furnaces are not included), nearest first, at most 12. Each is opened in turn. The result holds the content of all of them at once:

- `containers`: one entry per opened container with `position`, `name`, its lists (slot, item name, count), `stacks` and `free_slots` of `main`.
- `totals`: how many of each item are in all the opened containers together, most first.
- `failed`: containers that could not be opened (out of reach, not loaded, blocked), with the reason.
- `skipped`: how many more were found beyond the 12.

## Organizing (several chests)

`organize` gathers each item type into one chest. The home of an item is the chest that already holds most of it; items with the most stock choose first. Stacks in other chests are merged into a partial stack at home or put in a free slot there; when the home chest is full they stay where they are. Then every chest is sorted as below. The result is the same as for `list`, plus `organized` with the number of `chests` read and `moves` between chests. Use `positions` to pick which chests take part. Chests must be within reach.

## Sorting

`sort` merges stacks of the same item up to the item's stack size (earliest slot filled from the latest), then packs the stacks to the front so no gap is left. Tools and items with wear or metadata are never merged, only packed. Each entry reports `sorted`, `moves` and `stacks_before`; the listing that follows is read after the moves. Only the `main` list is sorted; containers without one are left alone. Items never leave the container and nothing goes into your inventory.

## Arguments

- `x` (integer): One container: node coordinate, east-west. Omit x, y, z to cover several containers.
- `y` (integer): One container: node coordinate, vertical.
- `z` (integer): One container: node coordinate, north-south.
- `action` (string (list, sort, organize, take, put, close); required): list, sort (merge partial stacks and pack to the front), organize (several chests: gather each item type into one chest, then sort), take, put or close. Without x, y, z only list, sort and organize.
- `item` (string): Item name for take or put.
- `count` (integer): Optional item count for take or put.
- `positions` (array of [x, y, z]): Several containers by position; omit to use every chest within radius.
- `radius` (number; default 8): Without x, y, z or positions: containers within this many nodes of you, nearest first, at most 12.

## Result

Returns `{ ok, reason, detail, state }` plus the listing described above. `ok=false` is normal game feedback: read `reason` and `detail`, adapt, and do not repeat the same call unchanged. `isError=true` means the call was refused (not connected, dead, bad arguments).
