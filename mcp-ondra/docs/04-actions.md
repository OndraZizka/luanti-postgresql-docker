# 04 Actions

How each capability is carried out on the wire, what confirms it, and how it fails. Skills in `ondra-skills`
(`Pathfinder`, `Digger`, `Crafter`, `Fighter`, `Archer`, `Giver`, ...) compose the control primitives of
`ondra-control` into these procedures; the MCP tools of [05](05-mcp-surface.md) are thin wrappers over them.

Facts come from the Luanti 5.18.1 source ([02](02-protocol.md)) and from Mineclonia. The Mineclonia claims were
checked in the **0.125.0 release the server image installs** (ContentDB release 40325, unpacked for the check) and
agree with the newer development snapshot in `mineclonia-src/`. They are marked *(Mineclonia)* and belong in the
knowledge pack ([09](09-game-knowledge.md)), not in the engine layers. **(verify)** marks what the first live run
must confirm.

| Capability | Carried by | Confirmed by |
|------------|-----------|--------------|
| Walk, jump, swim, climb | `PLAYERPOS` stream from the kinematic model | our own state (we are the authority); `MOVE_PLAYER` means the server disagreed |
| Dig | `INTERACT` START_DIGGING, then DIGGING_COMPLETED after the dig time | node becomes air; drop entities appear |
| Place | `INTERACT` PLACE | the node appears (block resend or `ADDNODE`); item count drops |
| Door, lever, button, container | `INTERACT` PLACE with sneak clear | state change of the node, `NODEMETA_CHANGED`, or `SHOW_FORMSPEC` |
| Move items, equip, take from chest | `INVENTORY_ACTION` `Move` | the resent inventory list |
| Craft | `Move` into `craft`, `Craft`, `Move` out of `craftresult` | `craftpreview`, then the output in `main` |
| Punch | `INTERACT` START_DIGGING on an object | knockback, drops, the entity disappearing |
| Give, throw | `INVENTORY_ACTION` `Drop` | an item entity appears, later the target's inventory grows |
| Shoot a bow | wield, hold the zoom or place bit, release | an arrow entity, arrow count minus one |
| Eat | wield food, hold the place bit 1.61 s | food count minus one |
| Chat | `CHAT_MESSAGE` | the echo |
| Respawn | `INVENTORY_FIELDS` for `__builtin:death` | HP above 0, `MOVE_PLAYER` |

## Shared rules

**1. The pose rides along.** `INTERACT` ends with the full `PLAYERPOS` block, and the server applies it *before*
acting (`handleCommand_Interact` calls `process_PlayerPos`, `network/serverpackethandler.cpp:912`). Yaw, pitch and
key bits in that block are what `get_look_dir()` and `get_player_control()` return to the game's callbacks. So a
skill first sets the aim and keys on the controller, then sends the interaction; the packet is built from the
controller's current pose and no extra `PLAYERPOS` is needed. The control tick still sends the new pose, so other
players see where the avatar looks.

**2. The server does not answer errors.** A dead player, a missing `interact` privilege, a `wield_index` at or above
the hotbar size, an out-of-reach target, a protected node, a too-fast dig: all are *silently ignored* (the server
logs them and may call `on_cheat`). Every action therefore has an expected observation and a timeout, and it
reports `SERVER_REJECTED` only after the observation failed to appear. Typical timeouts: 1.5 s for a node change or
an inventory update, 3 s for entities appearing, longer where the physics takes time.

**3. Reach.** The server accepts a node or object interaction if the distance from our eye to the target is at most
the wielded item's `range` plus 2.6 nodes. The target point is the **centre of the node**, or the object's base
position (`Server::checkInteractDistance`, `network/serverpackethandler.cpp:848`). The avatar plans with `range`
read from the item definition (the hand is the item definition named `""`; Mineclonia's survival hand range is 4.5,
from the `mcl_hand_range` setting, `mcl_meshhand/init.lua:43`), measured from the eye to the aim point, with a
margin of 0.3 nodes, and walks closer when needed. The 5.18.1 server does **not** check line of sight, but the avatar does: it is fair play, and other servers
run anti-cheat mods that do.

**4. Slots.** `INTERACT` carries a `wield_index`, which the server also stores as the selected slot
(`player->setWieldIndex`). It must be below the hotbar size (`HUD_SET_PARAM`; Mineclonia sets 9). An item stored
outside the hotbar is first moved into a hotbar slot with `Move`; the skill picks the slot whose current content
matters least and puts it back afterwards. Selecting a slot without interacting uses `PLAYERITEM`.

**5. Prediction.** The real client predicts dig and place and the server only repairs wrong predictions, by
**resending the whole block** (`RemoteClient::fixupNodePrediction`, `server/clientiface.cpp:463`). The avatar predicts
the same way (air after a dig, `node_placement_prediction` after a place) and treats a `BLOCKDATA` for that block as
the authoritative answer. The server assumes a placement prediction is always wrong when the item has one, so a
block arrives after almost every placement; that is how the real `param2` is learned.

**6. Cleanup.** Every action releases the keys it pressed in a `finally` block, restores the previous wielded slot
when it changed it, and closes any container it opened.

## Walking

The controller turns the heading to the next waypoint into `yaw`, presses forward, and sends `movement_speed` 1.0
with `movement_direction` 0 (the real client faces where it walks). Strafing uses a non-zero `movement_direction`,
and the four direction bits in the key word are derived from it ([02 §8](02-protocol.md#81-key-bits)). Jumping sets
bit 16 when the next waypoint is one node higher; a one-node step is the planner's limit, a drop of three nodes or
fewer is allowed (more costs fall damage and the planner prices it). Sneak (bit 64) is the crouch speed and, in the
real client's physics, keeps the avatar from walking off an edge; our model copies that **(verify in
`LocalPlayer::move`)**. Sprint needs aux1 and the `fast` privilege, which the
default privileges (`interact, shout`) do not include, so the avatar walks at about 4 nodes/s **(verify in
`LocalPlayer::applyControl`)**.

- **Planning**: A* over the world model's `neighbours` ([03](03-world-model.md#queries-the-world-api-skills-use)) with
  costs for liquids, harmful nodes, drops and unknown space; the frontier rule from
  [03 Streaming](03-world-model.md#streaming) when the goal is beyond the known map; replanning when a block arrives,
  a node changes on the path, or the avatar is teleported.
- **Arrival**: within 0.3 nodes horizontally of the waypoint and standing. The final goal can be a node, a position,
  "within r of an entity", or "within reach of this node".
- **Stuck**: no progress in 2 s → jump once, then replan with the blocking node marked, then fail with `UNREACHABLE`.
- **Hazards** (reflex-level, always on during movement): standing in a harmful node, breath falling (`BREATH` below
  4 → swim up), falling more than the planned drop, lava adjacent in the next step.
- **Failures**: `UNREACHABLE` (no path and no frontier), `TIMEOUT`, `DEAD`, and `CANCELLED` when a higher-priority
  reflex takes the control lease (the detail names the reflex, for example "preempted by flee").

## Aiming

Eye position = feet position + `eye_height` (from our own object's `ObjectProperties`) + `EYE_OFFSET`. For a target
point `P`, with `d = P - eye`: `yaw = atan2(-d.x, d.z)` (degrees), `pitch = -atan2(d.y, hypot(d.x, d.z))`, positive
looking down ([03](03-world-model.md#coordinates-and-units) has the inverse). Aim points:

| Target | Aim point |
|--------|-----------|
| Node to dig or click | centre of the visible face the ray enters through (so `under` and `above` match the ray) |
| Node to place against | centre of the supporting face; `above` is the neighbour on that face |
| Entity | centre of its selection box (feet + box centre), led by `velocity * flight_time` for projectiles |
| Direction (fighting, shooting) | explicit yaw and pitch |

The avatar traces its own ray with the same pointing rules as the engine: liquids are not pointable unless the
wielded item has `liquids_pointable` (buckets), `pointable = false` nodes are skipped, and `pointable = "blocking"`
nodes stop the ray. Turning is instant; the server places no limit on turn rate.

## Digging

**Tool choice.** For each candidate (every hotbar and `main` stack that has tool capabilities, plus the hand) compute
`DigParams` exactly like `getDigParams` (`tool.cpp:367`):

```
caps = stack metadata "tool_capabilities" if present, else the item definition, else the hand's
if caps has no group "dig_immediate":
    node group dig_immediate = 2 → (time 0.5 s, no wear);   = 3 → (time 0, no wear)
level = node group "level" (0 if absent)
for (group, cap) in caps.groupcaps:
    leveldiff = cap.maxlevel - level;  skip if leveldiff < 0
    time = cap.times[ node group rating of `group` ] ;  skip if absent
    if leveldiff > 1: time /= leveldiff
    keep the smallest time;   wear per dig ≈ 65536 / min(cap.uses * 3^leveldiff, 65535)
```

Choose the smallest time, then lower wear, and refuse a tool with fewer than a few uses left (wear is in the item
string; 65535 is broken). Metadata overrides matter: Mineclonia's enchanting and potion effects change tool
capabilities through the stack metadata (`mcl_enchanting/groupcaps.lua`, `mcl_potions/functions.lua`), so
`ItemStack.toolCapabilities()` must prefer it *(Mineclonia)*. If no candidate is diggable the action fails with
`NOT_ALLOWED` and a detail naming the group and level the node needs (for example "needs a pickaxe of level 3").

**Sequence** for dig time `T`:

```
select the tool slot; walk until the aim point is within reach; aim
t0          INTERACT START_DIGGING  (under = node, above = the face's neighbour)
t0 + T + m  INTERACT DIGGING_COMPLETED  (same pointed thing)            m = max(0.15 s, one server step + RTT/2)
            apply the prediction (air); expect the node's drops as item entities
```

For `T = 0` both packets go back to back. There is no repeat of `START_DIGGING`, and `STOP_DIGGING` is a server no-op.

**What the server checks** (`handleCommand_Interact`, `network/serverpackethandler.cpp:1042`; anti-cheat flag
`digging`, on by default): the completed node must be the one that was started (`noCheatDigStart`); the node must
be diggable with the wielded tool, or with the hand; and the time must be plausible: a dig with `T > 2 s` is accepted
when `elapsed * 1.2 > T`; otherwise the dig time is drawn from a *lag pool* (`LagPool`, `server/player_sao.h:20`)
that may hold at most `max(5 s, 2 x lag estimate)` of "dig debt", which drains in real time. The practical rules:

- never send `DIGGING_COMPLETED` earlier than `T` after `START_DIGGING`; waiting the real time satisfies the pool;
- do not start short digs in the first seconds after login (the pool starts full, so they would be refused);
- never claim a node you did not start (so never batch `COMPLETED` packets without their `START`).

**Afterwards.** The node's drops spawn as item entities (`mcl_item_entity` *(Mineclonia)*): they fly out with a random
velocity and are collected by the avatar's *magnet*: any item within 2 nodes of the player's collection point, once
it is older than the collection delay. A `Digger` waits 1 to 1.5 s near the node (or steps onto the cell) and
confirms with the inventory update; leftover drops are picked up by walking within 2 nodes. Gravity nodes (sand,
gravel) fall and liquids flow into the hole, so the next step re-reads the map before assuming.

**Failures.** `OUT_OF_RANGE` (cannot get within reach), `NOT_ALLOWED` (no tool can dig it, no `interact` privilege,
a protected area *where the server restores the node by resending the block*), `SERVER_REJECTED` (block resent with
the node still there), `NO_SUCH_ITEM` (the tool the caller named is not carried), `TIMEOUT`.

## Placing

`INTERACT` PLACE with `under` = the node we point at and `above` = the empty cell where the new node should go,
`wield_index` = the slot holding the item. The server runs the item's `on_place`, normally `core.item_place`, which
checks `buildable_to`, protection and the item's own rules. The avatar:

- aims at the supporting face, with a yaw that gives the orientation the caller wants (facedir nodes face from the
  placer's look direction; wallmounted nodes use `above - under`; stairs and slabs also read the pitch);
- clears the sneak bit unless it wants to place *against* a node that has an `on_rightclick` (a chest, a crafting
  table, a door): with sneak clear the click would operate that node instead (`core.item_place`,
  `builtin/game/item.lua:337`), with sneak held it places the item;
- keeps the new node out of its own collision box unless asked to (building a pillar to climb is a skill, not
  an accident);
- uses `liquids_pointable` items (buckets) on liquid nodes, which the normal ray would skip.

Confirmation: the block resend that follows (shared rule 5) shows the node and its `param2`; the item count drops by
one. Failures: `OUT_OF_RANGE`, `NOT_ALLOWED` (not `buildable_to`, protected, no privilege), `NO_SUCH_ITEM`,
`SERVER_REJECTED` (nothing appeared).

Doors place a two-node object: `above` and the cell over it must both be free. Torches and levers need a solid
supporting face; the knowledge pack lists such constraints per item.

## Interacting with a node

Doors, trapdoors, gates, levers, buttons, signs, beds, chests, furnaces, crafting tables: all use the node's
`on_rightclick`, reached by `INTERACT` PLACE on the node with **sneak clear**. Hold an empty hand or a harmless item,
so that a node without `on_rightclick` does not trigger a placement. The skill:

1. walks within reach and aims at the node, keeping the key word free of sneak;
2. sends PLACE and waits for any of: the node's name or `param2` changing (doors, levers, `ADDNODE` or a block
   resend), `NODEMETA_CHANGED`, `SHOW_FORMSPEC` (containers, tables), or a nearby node changing (redstone effects);
3. reports what it saw; nothing within the timeout is `NO_EFFECT` (the click reached the server, nothing visible
   happened: the door may be locked, the lever stuck, or iron needs power).

Mineclonia doors toggle by right-click; **iron doors do not react to a click** (`on_rightclick` is only set when
`only_redstone_can_open` is false, `mcl_doors/api_doors.lua:193`) and need redstone, which the knowledge pack marks. A pressed button returns by itself; a lever stays.

**Containers.** Clicking a chest, barrel, furnace or similar answers with `SHOW_FORMSPEC`. The inventory to use is
`nodemeta:x,y,z` of the clicked position (the avatar never parses the formspec layout), with the lists the node
declares (`main` for chests; `src`, `fuel`, `dst` for furnaces). It then moves items with `INVENTORY_ACTION`
exactly as for the player's own inventory; the server validates the distance (`network/serverpackethandler.cpp:640`)
and the node's `allow_metadata_inventory_*` callbacks. When done, the avatar closes the container by sending
`INVENTORY_FIELDS` for the shown form name with the field `quit = "true"`, which lets Mineclonia animate the lid.

## Moving items

`INVENTORY_ACTION` text lines ([02 §7](02-protocol.md#7-inventories)): `Move`, `MoveSomewhere`, `Drop`, `Craft`.
Rules measured in `inventorymanager.cpp`:

- A count of 0, or one larger than the source stack, moves the whole stack.
- Moving onto a slot holding a different item swaps the two stacks.
- Moving onto the same item merges up to the stack maximum; the rest stays.
- `MoveSomewhere` lets the server pick a slot in the target list, which is what shift-click does.
- Moves out of `craftpreview` and into `craftpreview` or `craftresult` are refused.
- Mineclonia refuses all moves into and out of the `hand` list.

The model is updated only from the server's inventory update, never optimistically; the action waits for the list
it changed. Nothing arrives if the server refused the move, so a missing update after 1.5 s is `SERVER_REJECTED`
with the rules above as the detail. The helper `InventoryModel.reserve(slot)` stops two concurrent skills from
using the same stack.

## Crafting

*(Mineclonia 0.125.0)* The `craft` list is **always 3x3: size 9, width 3**. The 2x2 grid in the player's inventory
only draws slots 0, 1, 3 and 4 (`mcl_inventory/survival.lua:126`), so a 2x2 recipe goes into those four wire indexes
and a 3x3 recipe into all nine. A recipe that needs more than 2x2 additionally needs a **crafting table within
reach** (`mcl_crafting_table.has_crafting_table` searches `group:crafting_table` within the wielded item's `range`,
default 4.5); otherwise Mineclonia empties the grid. The avatar does not need to open the table: standing near it
is enough. (The Python client's comment says the server resizes `craft` from 2x2 to 3x3 when a table is opened; that
does not happen in 0.125.0, but the avatar never assumes: it reads the size and width of `craft` from the server's
inventory update, clicks the table first when a 3x3 recipe meets a smaller grid, and re-reads.)

Procedure for crafting `n` batches of recipe `R` (from the knowledge pack, [09](09-game-knowledge.md)):

1. Resolve `group:` ingredients to concrete items the avatar carries; fail with `NO_SUCH_ITEM` and a shopping list if
   it cannot.
2. If `R` needs the 3x3 grid, walk to within reach of a crafting table (or place one and walk to it).
3. Return stray items from `craft` to `main` (`Move` each, or `MoveSomewhere` to `main`).
4. For each ingredient stack, `Move n current_player main <i> current_player craft <slot>` with `slot = row * 3 +
   column`; shaped recipes keep their shape and can sit anywhere in the grid, shapeless ones in any slots. `n` per
   slot, up to the stack maximum, so `Craft n` produces `n` results in one action.
5. Wait for the `craftpreview` update and compare it with the expected output. A different result means the
   knowledge pack is wrong or an ingredient is the wrong variant: undo (step 3) and report `NO_SUCH_ITEM` with what
   the preview showed.
6. `Craft n current_player`. The server crafts up to `n` times while the output fits in `craftresult`, consuming the
   grid (`ICraftAction::apply`, `inventorymanager.cpp`) and putting returned items (empty buckets, bottles) into
   `main` or dropping them.
7. `Move` all of `craftresult` into `main` (`MoveSomewhere`). Craft results never go anywhere by themselves.
8. Clear any leftovers from the grid and confirm that `main` gained the output.

Without a knowledge pack the avatar *probes*: it places a candidate arrangement and reads `craftpreview` (no item
is consumed until `Craft`). Smelting is container work: put the input into the furnace's `src` and fuel into `fuel`
through `nodemeta:` moves, wait (the cooking time is in the knowledge pack), then take from `dst`.

## Armor

*(Mineclonia)* The `armor` list has 5 slots. On the wire (0-based): `0` quick-equip, `1` head, `2` torso, `3` legs,
`4` feet. The rules in `mcl_armor/player.lua`: a move into `armor` is accepted only for an item with
`_mcl_armor_element`, only into slot 0 or the slot of its element, only 1 item at a time, and only if that slot is
empty (or, for the specific slot, if the old piece has a different name, which swaps it). Moves between two armor
slots are refused; taking armor off is allowed unless it has Curse of Binding.

Two ways, both supported by `Equipper`:

- **Inventory move** (preferred, deterministic): `Move 1 current_player main <i> current_player armor <slot>`.
  Confirmed by the `armor` list update. To replace a worn piece, move it out first.
- **Use**: with the piece in the hand, `INTERACT` PLACE on a node or ACTIVATE on nothing runs
  `mcl_armor.equip_on_use`, which equips when the slot is empty and swaps otherwise (only for a stack of one).

Armor identity and strength are on the wire, in the item definition's groups: `armor_head`, `armor_torso`,
`armor_legs` or `armor_feet` give the element, `mcl_armor_points` and `mcl_armor_toughness` the protection,
`mcl_armor_uses` the durability (`mcl_armor/api.lua`, `register_set`). The element-to-slot table (head 1, torso 2,
legs 3, feet 4 on the wire) is game knowledge ([09](09-game-knowledge.md)).

## Punching mobs and players

`INTERACT` START_DIGGING with `PointedThing` type 2 (`id`) is a punch. There is no completion packet. The server
(`network/serverpackethandler.cpp:1015`):

1. checks reach (the object's base position within `range + 2.6`) and `interact`;
2. computes `time_from_last_punch` and calls `punch()` with the wielded tool's capabilities (the hand's if the
   item has none);
3. the damage is `sum(damage_group * armor_rating / 100) * min(1, time_from_last_punch / full_punch_interval)`
   (`getHitParams`, `tool.cpp:423`), so **hitting faster than `full_punch_interval` wastes damage**.

The `Fighter` skill therefore:

- picks the best weapon by `damage_groups` and `full_punch_interval` (sword over axe over hand for most mobs);
- approaches to melee distance (default 3.0 nodes, never beyond `range - 0.3`), faces the target's selection-box
  centre every tick, and sends one punch per `full_punch_interval + 0.05 s`;
- circle-strafes, retreats to heal, and follows the target through knockback (the target's position comes from
  `UPDATE_POSITION`, so aim leads by one server step);
- stops when the entity disappears (killed, or out of range), HP falls below a configured floor (then the reflex
  layer takes over, [06](06-realtime-channel.md)), or time runs out.

Observations: **Mineclonia keeps mob health in Lua**, not in the engine's `hp`, so `PUNCHED` with a new HP is rare
for mobs; the avatar infers success from knockback (velocity change in `UPDATE_POSITION`), the damage texture
flash (`SET_TEXTURE_MOD`), the hit sounds, and finally the entity vanishing with drops where it stood **(verify)**.
Hostility, health and damage per mob come from the knowledge pack. Attacking a player is allowed by the engine
when PvP is on; the skill refuses it unless the caller names the player explicitly.

## Giving and throwing items

`Drop <count> current_player main <i>` spawns the item entity (`core.item_drop`). *(Mineclonia)*
(`mcl_item_entity/init.lua:255`): at the avatar's position plus 1.2 nodes up, with velocity `look_dir * 4` plus 2
upward; a whole stack is dropped unless **sneak is held, which drops one item**. The item is not collectable for its
first second (the collection age), and then **any** player within 2 nodes of the item (the closest one wins)
collects it, including the dropper.

`Giver` therefore:

1. walks to about 3 nodes from the recipient and aims at their chest height, so the item flies about 3 nodes, lands
   near their feet and the dropper stays outside the 2-node magnet radius;
2. clears sneak (to drop the whole count) or sets it (to drop a single item) and sends `Drop`;
3. waits at least 1.5 s while stepping back if needed, and reports `Given(item, count, to)` when the item entity
   disappears while the recipient is the nearest player; if the entity is still there after 6 s it picks it back up
   and reports `TIMEOUT`.

Throwing at a *target position* (not a player) uses the same procedure with a chosen pitch; thrown items such as
snowballs use `USE` or ACTIVATE instead (see below). There is no server-side "trade": a recipient confirming
receipt is a chat convention the caller arranges.

## Shooting a bow

*(Mineclonia, `mcl_bows/bow.lua`)* A bow shoots when the **zoom bit (512) or the place bit (256)** is held for the
charge time and then released, with an arrow anywhere in `main`. Charge of 0.2 s gives half power, 0.5 s full power
(`BOW_CHARGE_TIME_*`). Arrow speed is `charge_ratio * 60` nodes/s, with gravity 9.81, and damage 1 to 9 plus a 20 %
critical at full charge. While charging the avatar's speed is cut to the crouch ratio. The shot direction is the
last look direction the server received.

The simplest sequence is the zoom route, because it needs no `INTERACT`:

```
wield the bow (PLAYERITEM / wield index); make sure an arrow is in main
aim: solve the ballistic angle (below); set yaw and pitch
set the zoom bit in the key word, send PLAYERPOS immediately
keep sending PLAYERPOS with updated yaw/pitch (the target moves) for 0.5 s or more
clear the zoom bit and send PLAYERPOS immediately → the server fires on release
observe: an arrow entity appears near us within 0.3 s, one arrow leaves main, the bow gains wear
```

The place-bit route needs `INTERACT` ACTIVATE (or PLACE) first, which sets the bow's `active` metadata, then the
place bit held; use it if the zoom bit turns out to be ignored **(verify)**.

**Ballistics.** With launch speed `v`, gravity `g`, horizontal distance `d` and height difference `h`, the low
angle satisfies `tan θ = (v² - sqrt(v⁴ - g(g d² + 2 h v²))) / (g d)`; if the discriminant is negative the target is
out of range and the skill reports `OUT_OF_RANGE`. For a moving target the skill iterates: estimate the flight time
from the current solution, advance the target by `velocity * time` (its `UPDATE_POSITION` velocity), and solve
again, three times. The arrow starts at the eye, not the feet. Crossbows (`mcl_bows/crossbow.lua`) load first and
fire with a click; other projectiles (snowball, egg, ender pearl, fishing rod) are `USE` (left click) or ACTIVATE
(right click on nothing) items, which `use_item` exposes.

## Eating and using items

*(Mineclonia, `mcl_hunger/holdeat.lua`)* Eating is hold-to-eat on the server: with food wielded, the `place` bit must
stay set for `EAT_DELAY` = 1.61 s while the pointed node has no `on_rightclick` (otherwise that node is operated
instead), and movement is slowed to the crouch ratio meanwhile. Releasing early cancels. The `Eater` aims at
empty air, holds the bit for 1.7 s and confirms that the food count dropped.

Other items use `INTERACT` USE (left-click action `on_use`) or ACTIVATE (right-click on nothing,
`on_secondary_use`); the tool `use_item` takes a mode. Hunger itself is a HUD bar in Mineclonia (`hudbars`), not a
packet field; v1 decides by the food count and by `damage` events, and later versions can read the statbar
`HUD_CHANGE` values.

## Chat

`CHAT_MESSAGE` carries a `wstring`; slash commands share the path. The session keeps a token bucket of **6
messages per 10 s** (the server allows 8 and warns the sender when exceeded, and kicks far beyond that), splits text
at 500 characters on word boundaries, and returns the server's reply (a `SYSTEM` chat message) as the command's
result when the message started with `/`. Incoming chat goes to the log with the sender and kind ([03
Events](03-world-model.md#events)).

## Death and respawn

HP reaches 0, the server shows `__builtin:death` (`SHOW_FORMSPEC`), and our `PLAYERPOS` and `INTERACT` are ignored
until we respawn. The session enters `DEAD`, running skills fail with `DEAD`, and `AvatarApi.respawn()` sends
`INVENTORY_FIELDS` for `__builtin:death` with `btn_respawn` and `quit` set (`builtin/game/death_screen.lua:41`). The
server answers with `MOVE_PLAYER` (the spawn point, normally the world spawn or the avatar's bed *(Mineclonia,
`mcl_spawn`)*) and HP above 0, and the state goes back to `IN_GAME`.

Mineclonia drops `main`, `craft`, `armor` and `offhand` on death (`mcl_death_drop/init.lua`, unless
`mcl_vars.keep_inventory`; nothing drops in the void), scattered within 3 nodes of the death position. The item
entities live **300 s** (`item_entity_ttl`, `mcl_item_entity/init.lua:306`), so `recover` must reach them within five
minutes. It records the death position from the last `PLAYERPOS` and walks back to collect the items, with the
usual care about whatever killed the avatar. A reflex can also respawn automatically (`auto_respawn`, off by
default).

## Failure taxonomy

`ActionResult.Failed(reason, detail)` is always written for the model that has to decide the next step: it names
the cause and the cheapest fix.

| Reason | Meaning | Example detail |
|--------|---------|----------------|
| `NOT_CONNECTED`, `DEAD` | link state does not allow it | "dead: call respawn first" |
| `UNREACHABLE` | no path, even to a frontier | "no route to (10, 64, -3); blocked by water at (8, 63, -3)" |
| `OUT_OF_RANGE` | cannot get within reach, or ballistic range | "target 41 m away, bow range at full charge is 38 m" |
| `NO_SUCH_ITEM` | an item or tool is missing | "need 2 more mcl_core:stick; have 0" |
| `NO_SUCH_TARGET` | the node or entity does not exist (any more) | "no entity with id 42; last seen 5 s ago" |
| `NOT_ALLOWED` | rules forbid it | "stone needs a pickaxe; you hold none" |
| `SERVER_REJECTED` | sent, but no effect appeared | "dig completed, node still stone after 1.5 s (protected area?)" |
| `TIMEOUT` | took longer than the budget | "walked 35 s, 6 nodes to go" |
| `NOT_IMPLEMENTED` | not built yet | "equip via right-click arrives in M5" |
| `BUSY` (planned) | another action holds the control lease | "walking since 12 s; cancel it or pass preempt" |
| `CANCELLED` (planned) | the caller cancelled the job | "cancelled after 4 s" |
| `NO_EFFECT` (planned) | the click was valid but nothing changed | "iron doors need a redstone signal" |

`INVALID_ARGUMENT` and `INTERNAL` exist only at the MCP layer ([05](05-mcp-surface.md#errors)); skills never return them.
