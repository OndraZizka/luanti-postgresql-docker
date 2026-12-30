# 00 Overview

## What this is

`mcp-ondra` connects to a Luanti server as an ordinary player and exposes that player as a controllable avatar.
Everything an LLM agent needs to *live* in the world goes through it: perception (map, entities, inventory, chat),
movement, and every kind of interaction a human player has with the mouse and keyboard.

It exists next to the Python `luantibot` (`luanti-autoplayer/mcp-server/`), which already works and drives the
current autoplayer. The reasons for a second implementation are structural, not a verdict on the Python one:

| Concern | Python `luantibot` | `mcp-ondra` |
|---------|--------------------|-------------|
| Protocol source of truth | Reverse-engineered from a 5.16.1 client binary and live traffic; targets protocol 48 | Written from the Luanti 5.18.1 source; protocol 54, serialization 29 |
| Execution model | One blocking thread pumped between tool calls; no events while an action runs, no reconnect | Coroutines; a tick loop runs continuously, events are pushed, the session reconnects |
| Movement | Interpolation: no momentum, straight-line jumps, no fall damage reported | Kinematic physics driven by the server's `MOVEMENT` constants, reports fall damage |
| Key state | `keyPressed` always 0 | Real key stream, so held-button mechanics work (bows, eating) |
| Not reachable through its MCP tools | Door/lever/button interaction, armor equipping, handing items over, ranged combat | All of these are first-class |
| Recipes | A small bootstrap book | Per-game knowledge packs generated from the running server ([09](09-game-knowledge.md)) |
| Stack | Python plus ctypes `libzstd` | Kotlin/Maven like the rest of this repository |
| Licence | Upstream repository has none, so nothing can be reused | Clean-room ([ADR 0002](adr/0002-clean-room-protocol-implementation.md)) |

The Python implementation stays as a behavioural reference (what a dig attempt looks like on the wire, which
quirks bit it) and as the fallback until M6 in the [roadmap](08-roadmap.md).

## Why a protocol client and not a mod

Luanti's client-side mod API can see and plan but cannot act: `LocalPlayer` has only getters, and dig/place/punch
exist only in the server environment. A server-side mod could act, but it would have to be installed on every
server and would not be "a player" with a player's limits. Speaking the network protocol needs nothing on the
server and keeps the server's own rules (reach, dig times, anti-cheat) in force, which is what makes the avatar's
behaviour realistic. See [ADR 0001](adr/0001-native-protocol-client.md).

## Goals (v1)

1. **Perceive.** Nodes around the avatar, entities with their kind and health, own inventory and open containers,
   chat, time of day, vitals, privileges.
2. **Move like a player.** Walk, jump, swim, climb, fall, with A* routes over the known map, obeying server
   teleports and surviving knockback, without tripping the server's movement anti-cheat.
3. **Act like a player.** Dig with the right tool and timing, place nodes, right-click anything (doors, levers,
   buttons, chests, furnaces, crafting tables), select hotbar slots, use and eat items, hold buttons.
4. **Manage items.** Move stacks between any inventory lists, craft in the 2x2 and 3x3 grids, equip armor, drop
   items, hand items to a player by throwing them at them.
5. **Fight.** Punch mobs at the weapon's cooldown, shoot a bow with aim compensation, retreat, respawn.
6. **Be driven two ways.** MCP for deliberate LLM use; a fast event stream plus in-process reflexes for reactions
   where a model round trip is too slow ([06](06-realtime-channel.md)).
7. **Stay connected.** Reconnect after drops, survive server restarts, never block the host process.

## Non-goals (v1)

- Rendering, sound, particles, HUD, shaders, or media (textures, sounds, models) beyond acknowledging that the
  server announced them.
- Client-side mods (CSM) or running any Lua.
- Several avatars in one process. The design keeps an avatar id in the seams so it can be added, but nothing
  depends on it.
- Servers other than Luanti 5.18.1 (protocol 54), and games other than Mineclonia 0.125.0 for game-specific
  knowledge. Generic mechanics (dig, place, move) are written against the engine, not the game.
- Cheating. The avatar plays within the server's anti-cheat; it does not spoof positions or speeds.

## Constraints that shaped the design

These are facts about the server, each established from the 5.18.1 source (details in [02](02-protocol.md)).

1. **Movement is client-authoritative.** The server does not simulate walking; it receives `PLAYERPOS` and checks
   the distance moved against a lag-budgeted speed limit, resetting the player when it is exceeded. The avatar must
   therefore simulate its own physics well enough to stay within plausible bounds, and must obey `MOVE_PLAYER`
   when the server relocates it.
2. **Fall damage is also client-authoritative.** The client computes it and reports it with `TOSERVER_DAMAGE`.
   The Python client never does, so it is immune to falls, which a strict server may notice.
3. **The server streams the map only inside the camera's view cone**, within `max_block_send_distance`, and with
   occlusion culling. Unknown is not air. The control layer must steer the "camera" (yaw, pitch, the advertised
   field of view) to pull in the blocks a plan needs.
4. **Interaction is rule-checked on the server**: reach (tool range plus a tolerance), hotbar bounds for the
   wielded index, dig timing against a lag pool, `interact` privilege. Doing it "wrong" fails silently, so every
   action in [04](04-actions.md) states how success is *observed*.
5. **Recipes, mob hostility and food values are never sent.** They come from per-game knowledge packs plus
   probing ([09](09-game-knowledge.md)).
6. **Held buttons are real input.** Mineclonia derives bow charging and eating from `get_player_control()`, which
   the server fills from the `keyPressed` bits of every `PLAYERPOS`. A button that is not repeated is released.
7. **The server step is 0.09 s** (`dedicated_server_step`). Whatever the transport, the world changes at about
   11 Hz, which sets the useful floor for reaction latency ([06](06-realtime-channel.md)).
8. **stdout is the MCP stream.** Any library that prints a banner to stdout corrupts it; the app reserves the real
   stdout for the transport and redirects `System.out` ([ADR 0006](adr/0006-mcp-sdk-behind-a-port.md)).

## Acceptance scenarios

v1 is done when each of these runs unattended against the docker server (`luanti-postgresql-docker`, Luanti
5.18.1 with Mineclonia 0.125.0) and is covered by an integration test ([07](07-testing.md)).

| # | Scenario | Exercises |
|---|----------|-----------|
| A1 | Walk 100 nodes across mixed terrain and jump a 1-node ledge, with no `moved_too_fast` reset | physics, PLAYERPOS stream, A* |
| A2 | Press a stone button and observe the lamp it powers turn on | interact, node change events |
| A3 | Open and close a door, pull a lever | interact, verification by node change |
| A4 | Chop a tree, craft planks, sticks, a crafting table and a wooden pickaxe (2x2 grid, then 3x3 next to the table) | dig timing, pickup, inventory moves, craft, table proximity |
| A5 | Pick a better tool automatically and mine stone and iron | tool selection from ITEMDEF capabilities |
| A6 | Wear a full set of iron armor | armor equip by right-click and by inventory move |
| A7 | Kill a zombie at night without dying, respawn if it does | attack loop, knockback, HP tracking, death, respawn |
| A8 | Kill a skeleton at range with a bow | held `place` key, aim solver, arrows from inventory |
| A9 | Hand 10 cobblestone to a named player standing 5 nodes away | facing, drop, observing the item entity |
| A10 | Survive a server restart and reconnect with the same name | reconnect, ALREADY_CONNECTED handling |
| A11 | React to damage within two server steps by retreating, with no model in the loop | reflex rules, event bus |

## Glossary

- **Node**: one map cell. Coordinates are integers; the node centre is at the integer coordinate.
- **Block / MapBlock**: 16x16x16 nodes, the unit the server sends. Block coordinate = node coordinate floor-divided by 16.
- **BS**: 10. Positions and speeds on the wire are node units times BS.
- **MTP**: Luanti's reliable-UDP transport (three channels, sequence numbers, ACKs, split packets).
- **Command**: one application message, `u16 id` followed by fields, carried in an MTP packet.
- **Active object (AO)**: anything the server simulates and streams: players, Lua entities, dropped items.
- **Wield index / hotbar**: index of the selected inventory slot; only the first `hotbar_itemcount` slots are valid.
- **Formspec**: server-defined UI. The avatar does not parse layouts; it reacts to open and close events and
  talks to inventories directly.
- **Knowledge pack**: per-game data (recipes, mob stats) generated from a running server and loaded at start-up.
- **Reflex**: a declarative rule the avatar evaluates in-process on every tick or event, without asking an LLM.
