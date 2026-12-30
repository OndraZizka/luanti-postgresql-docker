# 03 World model

What the avatar knows, how it learns it, and how it is exposed. Everything here lives in `ondra-world` as
immutable values or concurrent maps of immutable values; only the session thread writes
([01](01-architecture.md#concurrency-model)). Wire details are in [02](02-protocol.md).

## Coordinates and units

| Thing | Unit | Notes |
|-------|------|-------|
| Node position (`NodePos`) | integer nodes | A node's centre is at the integer coordinate, its cube spans -0.5 .. +0.5 |
| Continuous position (`Vec3d`) | nodes | Wire `v3f` values are divided by `BS` = 10 on decode and multiplied on encode |
| Block (`BlockPos`) | blocks of 16 nodes | `floorDiv(node, 16)`; negative coordinates floor downwards, so node -1 is in block -1 |
| Index in a block | `z*256 + y*16 + x` | each coordinate modulo 16 (`floorMod`) |
| Yaw, pitch | degrees | yaw 0 faces +Z and 90 faces -X; positive pitch looks down. Look direction is `(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))` |

Rounding a continuous position to a node uses half away from zero, like the engine's `floatToInt(f, BS)`
(`Vec3d.toNodePos`). The avatar's *feet* position is the player position; the eye is `eye_height` above it
(from our own object's properties, plus the `EYE_OFFSET` command).

## Definitions

Loaded once per connection from NODEDEF and ITEMDEF ([02 §3](02-protocol.md#3-definitions)), cached by content
hash so a reconnect to an unchanged server is free.

**Node definitions** (`id`, `name`, groups, drawtype, walkable, pointable, diggable, climbable, buildable_to,
rightclickable, liquid type, damage per second, drowning, collision box, selection box, `node_dig_prediction`,
`move_resistance`) are indexed both ways: by content id (a dense array, since ids are `u16` and mostly small) and
by name. Three nodes are not sent and are pre-registered: unknown (125), air (126), ignore (127).

From them the world derives, once, a compact per-id trait word that all queries use:

| Trait | Derived from | Used by |
|-------|--------------|---------|
| `solid` | walkable and (drawtype not airlike) | collision, standability |
| `climbable` | climbable | physics, path planning |
| `liquid` (none, source, flowing) | liquid type | swimming, drowning, avoiding lava |
| `harmful` | `damage_per_second > 0` (lava, fire, cactus) | path costs, reflexes |
| `breathable` | not drowning | path costs |
| `passable` | not walkable and not liquid and not harmful | headroom checks |
| `diggable`, `groups` | definition | dig planning |
| `interactive` | `rightclickable` or groups such as door, button | `find_blocks` filters |
| collision shape | drawtype plus `collision_box` or `node_box` | physics |

**Item definitions** (`name`, type, groups, stack max, tool capabilities, `range`, `short_description`) plus the
alias table. `DigParams` for a node and a tool follows the engine's `getDigParams`: the best matching group among
the tool's group caps decides time and wear ([04 Digging](04-actions.md#digging)).

## Map

`MapStore` is a concurrent map from `BlockPos` to an immutable `MapBlock` (three planar arrays: param0 as `u16`
content ids, param1, param2). Reads: `node(pos)`, `block(pos)`, plus the query layer below. **A missing block
means unknown, never air.**

Writers:

- `BLOCKDATA`: decode off-thread, then `put(block)` on the session thread; send `GOTBLOCKS`.
- `ADDNODE`/`REMOVENODE`: replace one node (`setNode` copies the block; 8 KB per change is fine at these rates).
  If the block is not loaded the update is dropped and a later BLOCKDATA will carry it.
- **Local prediction**: after our own dig or place the avatar applies the same prediction the real client
  would (air for a dig, `node_placement_prediction` for a place) so planning sees the change immediately. The
  server's own ADDNODE or REMOVENODE overrides it when it arrives. A *wrong* prediction is corrected by the server
  resending the **whole block** (`RemoteClient::fixupNodePrediction`, `server/clientiface.cpp:463`), so a BLOCKDATA
  for a block discards every local prediction in it, and the action reports `SERVER_REJECTED` if the node is still
  there afterwards.
- Eviction: a block is 16 KB of arrays (4096 nodes x 4 bytes) plus metadata, so a few thousand blocks are tens of
  MB. Blocks farther than `keep_radius` (default 20 blocks) from the avatar, and the farthest ones beyond a cap of
  8192 blocks (about 128 MB), are dropped and announced with `DELETEDBLOCKS`.

**Node metadata** (`nodemeta` strings and inventories) is stored per block next to the arrays, replaced
wholesale by `BLOCKDATA` and patched by `NODEMETA_CHANGED`. Chest and furnace contents are visible from here
without opening anything; the text inventory parser is shared with the player inventory.

### Queries (the "world API" skills use)

| Query | Notes |
|-------|-------|
| `node(pos)`, `nodeName(pos)` | null when unloaded |
| `isStandable(pos)` | solid below, two passable above (head clearance 2 nodes; the collision box decides the exact need) |
| `neighbours(pos)` | walk, step up one, drop up to N (default 3), climb ladder, swim |
| `findNodes(match, centre, radius)` | match by name, group, or predicate; scans only loaded blocks, uses a per-block "contains any of these ids" cache |
| `raycast(from, dir, maxDist)` | first pointable node or entity, honouring `pointable` blocking and selection boxes, same rule as the engine's pointing ray (`Environment::continueRaycast`) |
| `lineOfSight(a, b)` | no solid node between; used for aiming and for choosing a dig face |
| `knownFraction(box)` | share of blocks loaded in a box, so a skill can wait for the map before planning |

### Streaming

The server decides which blocks to send, not the client ([02 §4](02-protocol.md#which-blocks-arrive)): only blocks
within range, inside the **view cone** implied by yaw, pitch and the fov byte, and not occluded. Consequences and
policy:

- A standing avatar that looks one way sees one cone. While exploring and before planning a long route, the control
  layer sends **fov = 255** (a cone of about 183 degrees at the camera, close to omnidirectional for block
  selection) and `wanted_range` = 13 blocks. The fov byte is a hint to the server, not a physical field of view, so
  it costs nothing.
- Holes appear behind occluders (caves, behind walls). **Path planning treats unknown as non-walkable but
  explorable.** If the goal is unreachable through known nodes the planner walks to the known standable node closest
  to the goal that borders unknown space (a *frontier*), waits for blocks, and replans. Python treats unloaded blocks
  as impassable and stalls on long routes; the frontier rule is what fixes that.
- `knownFraction` lets a skill pause until enough of the map has arrived instead of failing early.
- Blocks the server considers "already sent" are only resent when they change. After `DELETEDBLOCKS` the server may
  resend them when they next come into range.

## Physics

The server never simulates our walking: it only checks the speed of the positions we report, so the avatar owns a
kinematic model ([01 tick loop](01-architecture.md#tick-loop)). It needs to be right enough that (a) the avatar does
not walk through walls or hover, (b) reported speeds stay inside the anti-cheat budget, and (c) fall damage is
computed and reported like the real client does. It does not need to be bit-exact.

**Inputs.** The 12 constants of `MOVEMENT` (acceleration default, air, fast; speed walk, crouch, fast, climb, jump;
liquid fluidity, fluidity smooth, liquid sink; gravity), each times `BS`; per-player overrides arriving as
`SET_PHYSICS_OVERRIDE` on our own object (speed, jump, gravity multipliers and flags); our collision box, step
height and eye height from our own object's `ObjectProperties`; `PLAYER_SPEED` impulses (knockback).

**State per tick.** Position (feet), velocity, `onGround`, `inLiquid`, `climbing`, `sneaking`. Step: apply
acceleration towards the target speed (ground or air acceleration), gravity, liquid drag and sink, jump impulse on
`onGround` and the jump key, then move the collision box through the node boxes axis by axis with step-up to
`stepheight`. The reference for the algorithm is `LocalPlayer::move` (`client/localplayer.cpp`, from line 211) and
`collisionMoveSimple` (`collision.cpp`); read them when implementing and write the model from them, then calibrate
with a recorded walk from the real client.

**Fall damage.** The client computes it and reports `TOSERVER_DAMAGE`; the rule is in
`ClientEnvironment::step` (`client/clientenvironment.cpp`, around lines 183 to 250), including the
`fall_damage_add_percent` group on the player and on the node landed on. Mineclonia adds its own server-side fall
rules on top, so the avatar reports what the engine would and lets the game adjust.

**Anti-cheat budget.** Walking is 4 nodes/s, crouch 1.35, sprint (aux1 plus the `fast` privilege) 20, climb 2,
jump impulse 6.5, all from `MOVEMENT`; the server allows a lag-pool tolerance, but the avatar must not exceed the
nominal speed for long. If a `MOVE_PLAYER` arrives right after our packet, treat it as a reset: emit
`Teleported`, cancel the current path, and lower the target speed for a while. Downward speed during a fall is not
limited by the walking speed **(verify in `PlayerSAO::checkMovementCheat`)**.

**Obeying the server.** `MOVE_PLAYER` and `MOVE_PLAYER_REL` overwrite position (and yaw and pitch). Attachment
(`ATTACH_TO` on our own object: boats, minecarts, beds) suspends our physics and the position stream's authority
until detached.

## Entities

`EntityTable` maps `u16` id to an `Entity` snapshot: kind (player or Lua entity), `name` (registered entity name or
player name), position, velocity, acceleration, yaw, last update time, `ObjectProperties` (hp_max, collision and
selection boxes, nametag, infotext, `wield_item`, `pointable`, `physical`), armor groups, attachment, last known
`hp` (from the init data and from every `PUNCHED` message), and a `firstSeen` time.

- Positions arrive in `UPDATE_POSITION` (not for our own object); between updates the table extrapolates with
  velocity and acceleration for queries, capped at the update interval.
- Players have `kind = PLAYER`; our own object is tracked separately and never listed in `entities` results.
- **Dropped items** are `__builtin:item` entities whose `wield_item` property is the item string; a
  `PickupCandidates` query returns them by distance. They are collected by proximity (Mineclonia's
  `mcl_item_entity`), so picking up means walking onto them.
- **Hostility, damage, reach** are not on the wire. A mob's class comes from the knowledge pack
  ([09](09-game-knowledge.md)) keyed by `name`; without a pack the entity is `UNKNOWN` and treated as neutral unless
  it hurt us.
- An id disappears with `ACTIVE_OBJECT_REMOVE_ADD`; the table keeps a short tombstone so a reflex can tell "died"
  (last `hp` 0, or removed within reach right after our hit) from "left range".

Entities are streamed within `active_object_send_range_blocks` (8 blocks, 128 nodes).

## Inventories

`InventoryModel` holds named lists for `current_player`, `nodemeta:x,y,z` and `detached:<name>`. Each list has a
size, a width, and slots of `ItemStack(name, count, wear, meta)`. The server sends full lists, or `KeepList`
placeholders, so an update **merges** into the model; lists missing from an update are removed.

- `main`'s first `hotbar_itemcount` slots (from `HUD_SET_PARAM`) are the hotbar; **any wield index at or above that is
  invalid** and the server ignores the whole INTERACT.
- Mineclonia's player lists: `main`, `craft` (always 3x3: size 9, width 3; a 2x2 recipe goes into slots 0, 1, 3, 4),
  `craftpreview`, `craftresult`, `armor` (5), `offhand`, `hand` (the hand's tool capabilities live here).
- Helpers: `count(item)`, `find(item)`, `findByGroup(group)`, `emptySlot(list)`, and a *reservation* mechanism so two
  concurrent skills do not move the same stack.
- An inventory action is confirmed when the resulting list update arrives; the model never applies a move
  optimistically, because the server may refuse (armor slot rules, full stack, privileges) without any error packet.

## Avatar state

`AvatarState` (today: link, name, position, yaw, pitch, hp, breath, selected slot, time of day) is the immutable
snapshot front-ends read. It will grow velocity, `onGround`, privileges, hotbar size, collision box, eye height, the
active physics override, and "what formspec is open". Death is `link = DEAD`.

Time of day (`u16`, 0 to 23999, with a speed factor) is kept so skills and reflexes can reason about night
(Mineclonia spawns hostile mobs in darkness; the avatar can also read light from `param1` of nearby nodes).

## Events

`AvatarEvent` is the single change feed ([01](01-architecture.md#concurrency-model)). Reducers emit them as a side
effect of applying a packet. Present today: `LinkChanged`, `Chat`, `Damaged`, `Died`, `Teleported`,
`EntityAppeared`, `EntityGone`. Planned: `NodeChanged(pos, old, new)` (filtered by subscription, because every
liquid flow is one), `InventoryChanged(list)`, `ItemDropped(entity)`, `ItemPickedUp`, `Punched(by)`,
`FormspecShown(name)`, `SoundHeard(name, pos)`, `TimeChanged(phase)`, `EventsDropped(count)`.

Each event carries the avatar's tick number and a monotonic timestamp (milliseconds since connect) so that a
consumer can order events from different sources and measure reaction latency. The wire has no server step counter.

## What the model deliberately does not hold

Textures, meshes, sounds, particles, HUD elements, sky, minimap, and the formspec layouts: the avatar knows that a
formspec is open and which container it concerns, and operates on the inventory directly.
