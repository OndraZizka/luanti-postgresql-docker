# 02 Protocol cheat sheet (Luanti 5.18.1, protocol 54, serialization 29)

Every fact here was read from the Luanti source at tag `5.18.1` (`reference-codebases/luanti`, commit `d4692a50d060`);
the file and function are given so it can be re-checked. Paths are relative to `src/` unless they start with
`builtin/`. Items marked **(verify)** are believed right but were not re-read in the final pass: check them
against a real packet before relying on them.

Conventions: all integers are **big-endian**. `u8 u16 u32 u64 s16 s32` as usual; `f32` is IEEE-754 bits;
`bool` is `u8`. `string16` is `u16` length plus bytes (UTF-8 for text, raw for binary such as SRP values).
`string32` ("long string") is `u32` length plus bytes. `wstring` is `u16` count of UTF-16BE code units plus the
units. `v3f` is three `f32`; `v3s16` three `s16`; `v3s32` three `s32`. **Positions and speeds in `v3f` fields are
node units times `BS` = 10** (`MOVE_PLAYER`, active objects); `PLAYERPOS` multiplies that by a further 100.
The Kotlin primitives are in `ondra-protocol/.../wire/`.

## 1. Transport: MTP (`network/mtp/`)

### Datagram

```
u32 0x4f457403      protocol id
u16 peer_id         0 until the server assigns one; the server is always 1
u8  channel         0, 1 or 2
u8  type            then type-specific fields
```

| type | name | fields after `type` |
|------|------|---------------------|
| 0 | CONTROL | `u8 controltype`; `0` ACK: `u16 seq`; `1` SET_PEER_ID: `u16 peer_id`; `2` PING; `3` DISCO |
| 1 | ORIGINAL | the command payload |
| 2 | SPLIT | `u16 seq`, `u16 chunk_count`, `u16 chunk_num`, chunk data |
| 3 | RELIABLE | `u16 seq`, then one inner body (CONTROL, ORIGINAL or SPLIT; never RELIABLE) |

`BASE_HEADER_SIZE` is 7, `RELIABLE_HEADER_SIZE` 3 (`mtp/internal.h`). Implemented and tested in `MtpCodec`.

### Reliability rules

- Sequence numbers are `u16` on a ring. Reliable sequence, split sequence and the expected incoming number all
  start at `SEQNUM_INITIAL` = **65500**, per channel (`mtp/internal.h`).
- **Connect**: send `RELIABLE(65500){ORIGINAL(empty)}` on channel 0 with `peer_id` 0. The server answers
  `RELIABLE{CONTROL SET_PEER_ID(n)}`; use `n` on every later datagram.
- **ACK every RELIABLE you receive, including duplicates**, with `CONTROL ACK(seq)` on the same channel.
- Deliver reliable packets **in order** per channel; buffer out-of-order ones inside the window
  (`MAX_RELIABLE_WINDOW_SIZE` 0x8000) and drop sequence numbers outside it.
- Send window: starts at 64 packets, min 32, max 2048 (`START/MIN_RELIABLE_WINDOW_SIZE`,
  `MAX_RELIABLE_WINDOW_SIZE_SEND`). Resend timeout = RTT x 2 clamped to 0.1 s .. 2.0 s (`mtp/impl.cpp`
  `RESEND_TIMEOUT_*`); use 0.5 s before any RTT sample exists.
- Messages larger than one datagram are split into chunks, each sent as `RELIABLE{SPLIT}`; reassemble by
  `(channel, split seq)` (`SplitReassembler`). The engine uses 512-byte datagrams **(verify the exact value in
  `Client` construction)**; do not send larger ones.
- The server drops peers that are silent too long and pings idle ones; answer pings with ACKs and send a `PING`
  at least every few seconds when idle **(verify constants in `mtp/impl.cpp`, `PING_TIMEOUT`, and the 30 s
  connection timeout)**.
- Disconnect: send `CONTROL DISCO` once or twice.

### Channels and reliability per command

Fixed by the engine in `network/clientopcodes.cpp` (client to server). Use this table; do not choose per call site.

| Command | id | channel | reliable |
|---------|----|---------|----------|
| INIT | 0x02 | 1 | **no** (resend every 1.5 s until HELLO arrives, `Client::step`) |
| INIT2 | 0x11 | 1 | yes |
| MODCHANNEL_JOIN / LEAVE / MSG | 0x17 0x18 0x19 | 0 | yes |
| PLAYERPOS | 0x23 | 0 | **no** |
| GOTBLOCKS | 0x24 | 2 | yes |
| DELETEDBLOCKS | 0x25 | 2 | yes |
| INVENTORY_ACTION | 0x31 | 0 | yes |
| CHAT_MESSAGE | 0x32 | 0 | yes |
| DAMAGE | 0x35 | 0 | yes |
| PLAYERITEM | 0x37 | 0 | yes |
| RESPAWN_LEGACY | 0x38 | 0 | yes |
| INTERACT | 0x39 | 0 | yes |
| REMOVED_SOUNDS | 0x3A | 2 | yes |
| NODEMETA_FIELDS | 0x3B | 0 | yes |
| INVENTORY_FIELDS | 0x3C | 0 | yes |
| REQUEST_MEDIA | 0x40 | 1 | yes |
| HAVE_MEDIA | 0x41 | 2 | yes |
| CLIENT_READY | 0x43 | 1 | yes |
| FIRST_SRP / SRP_BYTES_A / SRP_BYTES_M | 0x50 0x51 0x52 | 1 | yes |
| UPDATE_CLIENT_INFO | 0x53 | 2 | yes |

The server accepts a command only in the right state (`network/serveropcodes.cpp`): INIT, INIT2 and the SRP
commands before login; GOTBLOCKS, REQUEST_MEDIA and CLIENT_READY from the loading state; everything else
(PLAYERPOS, INTERACT, INVENTORY_ACTION, CHAT, DAMAGE, ...) only in game.

### Commands

A command is `u16 id` followed by its fields. The id tables are the enums `ToServer` and `ToClient`
(`CommandIds.kt`), taken from `network/networkprotocol.h`. v1 handling of the server-to-client ones:

| Handling | Commands |
|----------|----------|
| Decode and apply | HELLO, AUTH_ACCEPT, ACCESS_DENIED, SRP_BYTES_S_B, ITEMDEF, NODEDEF, MOVEMENT, TIME_OF_DAY, BLOCKDATA, ADDNODE, REMOVENODE, NODEMETA_CHANGED, INVENTORY, DETACHED_INVENTORY, ACTIVE_OBJECT_REMOVE_ADD, ACTIVE_OBJECT_MESSAGES, HP, BREATH, MOVE_PLAYER, MOVE_PLAYER_REL, PLAYER_SPEED, PRIVILEGES, CHAT_MESSAGE, UPDATE_PLAYER_LIST, SHOW_FORMSPEC, HUD_SET_PARAM (hotbar size only), EYE_OFFSET, DEATHSCREEN_LEGACY |
| Decode, keep for events | PLAY_SOUND (damage and footstep sounds are cheap signals), MODCHANNEL_MSG and SIGNAL |
| Ignore (`Unhandled`) | everything else: particles, HUD elements, sky, sun, moon, stars, clouds, lighting, minimap, formspec prepend, fov, camera, media, announce media, CSM flags, local player animations, FADE/STOP_SOUND, override day/night ratio |

## 2. Handshake

```
client                                           server
  RELIABLE ORIGINAL(empty), peer 0 ───────────▶
                              ◀─────────────── SET_PEER_ID(n)
  INIT ───────────────────────────────────────▶   (resend every 1.5 s until HELLO)
                              ◀─────────────── HELLO | ACCESS_DENIED
  SRP_BYTES_A  (or FIRST_SRP) ────────────────▶
                              ◀─────────────── SRP_BYTES_S_B
  SRP_BYTES_M ────────────────────────────────▶
                              ◀─────────────── AUTH_ACCEPT | ACCESS_DENIED
  INIT2 ──────────────────────────────────────▶
                              ◀─────────────── ITEMDEF, NODEDEF, ANNOUNCE_MEDIA, CSM_RESTRICTION_FLAGS,
                                               MOVEMENT, TIME_OF_DAY, ... (order not guaranteed)
  [REQUEST_MEDIA(0)] ─────────────────────────▶   optional, see note
  CLIENT_READY ───────────────────────────────▶
                              ◀─────────────── MOVE_PLAYER (spawn), INVENTORY, HP, BREATH, PRIVILEGES,
                                               UPDATE_PLAYER_LIST, HUD_*, ACTIVE_OBJECT_REMOVE_ADD ...
  PLAYERPOS stream ───────────────────────────▶   starts the BLOCKDATA flow
                              ◀─────────────── BLOCKDATA ...
```

| Step | Layout | Source |
|------|--------|--------|
| INIT | `u8 ser=29`, `u16 0`, `u16 min_proto`, `u16 max_proto`, `string16 name`. Send min = max = 54. | `Client::sendInit` |
| HELLO | `u8 ser`, `u16 unused`, `u16 proto`, `u32 auth_mechs`, `string16 unused` | `handleCommand_Hello` |
| Auth choice | SRP (2) if offered, else FIRST_SRP (4), else LEGACY_PASSWORD (1) | `Client::choseAuthMech` |
| SRP_BYTES_A | `string16 A`, `u8 based_on` (1 for SRP, 0 for legacy) | `Client::startAuth` |
| SRP_BYTES_S_B | `string16 s`, `string16 B` | `handleCommand_SrpBytesSandB` |
| SRP_BYTES_M | `string16 M` | same |
| FIRST_SRP (new account) | `string16 salt`, `string16 verifier`, `u8 is_empty_password` | `Client::startAuth` |
| AUTH_ACCEPT | `v3f pos (ignored)`, `u64 map_seed`, `f32 send_interval`, `u32 sudo_mechs`. `send_interval` is the PLAYERPOS period. | `handleCommand_AuthAccept` |
| INIT2 | `string16 language` (e.g. `en`) | same |
| CLIENT_READY | `u8 major`, `u8 minor`, `u8 patch`, `u8 0`, `string16 version_hash`, `u16 formspec_api_version` | `Client::sendReady` |
| ACCESS_DENIED | `u8 code`, then optional `string16 reason`, then optional `u8 reconnect` | `handleCommand_AccessDenied` |

Notes:

- The **spawn position is not in AUTH_ACCEPT**; it arrives as `MOVE_PLAYER` after CLIENT_READY
  (`serverpackethandler.cpp:505`, `Server::SendMovePlayer`).
- `REQUEST_MEDIA` with zero names is what the Python client sends; the state table accepts CLIENT_READY without
  it **(verify on the first live handshake and drop it if unneeded)**.
- Player names: 1 to 20 characters of `[A-Za-z0-9_-]`; a second login under the same name is rejected with
  `ALREADY_CONNECTED` until the server notices the old peer is gone.
- **Access-denied codes** (`AccessDeniedCode`): 0 WRONG_PASSWORD, 1 UNEXPECTED_DATA, 2 SINGLEPLAYER,
  3 WRONG_VERSION, 4 WRONG_CHARS_IN_NAME, 5 WRONG_NAME, 6 TOO_MANY_USERS, 7 EMPTY_PASSWORD,
  8 ALREADY_CONNECTED, 9 SERVER_FAIL, 10 CUSTOM_STRING, 11 SHUTDOWN, 12 CRASH. `TOO_MANY_USERS` implies reconnect.

### SRP-6a as Luanti does it (`util/srp.cpp`, `Client::startAuth`)

Group: RFC 5054 2048-bit `N`, `g = 2`, hash SHA-256. `PAD(x)` = big-endian bytes of `x` left-padded with zeros to
256 bytes. `bytes(x)` = minimal big-endian bytes (no padding). `I` is the name as typed, `I_l` its lowercase,
`P` the password (for LEGACY, `P = base64_nopad(sha1(I + P))`, 27 characters; not needed on current servers).

```
a      = 256 random bits          A = g^a mod N                  send bytes(A)
u      = SHA256( PAD(A) | PAD(B) )                               abort if B mod N == 0 or u == 0
x      = SHA256( s | SHA256( I_l | ":" | P ) )
k      = SHA256( PAD(N) | PAD(g) )
S      = (B - k * g^x) ^ (a + u*x)  mod N                        (keep the base non-negative)
K      = SHA256( bytes(S) )
M      = SHA256( SHA256(bytes(N)) xor SHA256(bytes(g)) | SHA256(I) | s | bytes(A) | bytes(B) | K )
```

Send `M` (32 bytes). The client does not verify a server proof; `AUTH_ACCEPT` is the success signal. **Gotchas:**
`u` and `k` use *padded* values, `M` uses *minimal* ones, `x` uses the *lowercased* name while `M` uses the name
*as typed*. Registration (`FIRST_SRP`) sends `salt` (random, any length; the engine uses a short random one) and
`verifier = bytes(g^x mod N)` with the same `x` formula. Test plan: a pure-Kotlin server-side counterpart in the
unit tests (`v`, `b`, `B = k*v + g^b`, `S = (A * v^u)^b`) proves the algebra; a docker server proves the encodings.

## 3. Definitions

Both arrive once, after INIT2, as `string32` of **compressed** data. Compression is chosen by the *negotiated
protocol version*: **zstd when `net_proto_version >= 48`, else zlib** (`Server::SendNodeDef`, `SendItemDef`). It
is *not* keyed on the serialization version. Luanti writes zstd frames with the streaming API, so the frame has no
content size; `Zstd.decompressFrame` handles that.

### NODEDEF (0x3A)

Decompressed: `u8 version=1`, `u16 count`, `string32 body`. `body` is `count` repetitions of
`u16 content_id`, `string16 ContentFeatures`. **air (126), ignore (127) and unknown (125) are not sent**; register
them before parsing: air and ignore are non-walkable, non-pointable, non-diggable, buildable_to
(`NodeDefManager::clear`). Treat unknown ids as blocked for path planning.

`ContentFeatures` version 13 (`nodedef.cpp ContentFeatures::serialize`, `CONTENTFEATURES_VERSION = 13`). Fields in
order; **bold** ones are what the avatar uses, the rest must be parsed past:

| # | Field | Encoding |
|---|-------|----------|
| 1 | version | `u8` (13) |
| 2 | **name** | `string16` |
| 3 | **groups** | `u16 n`, then `n` x (`string16 name`, `s16 rating`) |
| 4 | param_type, param_type_2 | `u8`, `u8` |
| 5 | **drawtype** | `u8` (NodeDrawType; airlike, liquid, nodebox, fencelike, ... decide collision shape) |
| 6 | mesh, visual_scale | `string16`, `f32` |
| 7 | tiledef x6, tiledef_overlay x6 | `u8 6`, then 6 `TileDef`; then 6 `TileDef` |
| 8 | tiledef_special | `u8 count`, then `count` `TileDef` |
| 9 | alpha (legacy), color r g b | `u8`, `u8 u8 u8` |
| 10 | palette_name | `string16` |
| 11 | waving, connect_sides | `u8`, `u8` |
| 12 | connects_to_ids | `u16 n`, `n` x `u16` |
| 13 | post_effect_color | ARGB `u32` |
| 14 | leveled | `u8` |
| 15 | light_propagates, sunlight_propagates, **light_source** | `u8` each |
| 16 | is_ground_content | `u8` |
| 17 | **walkable** | `u8` |
| 18 | **pointable** | `u8` PointabilityType: 0 pointable, 1 not pointable, 2 blocking |
| 19 | **diggable, climbable, buildable_to, rightclickable** | `u8` each |
| 20 | **damage_per_second** | `u32` |
| 21 | **liquid_type** | `u8` (0 none, 1 flowing, 2 source) |
| 22 | liquid_alternative_flowing, liquid_alternative_source | `string16` each |
| 23 | **liquid_viscosity**, liquid_renewable, liquid_range | `u8` each |
| 24 | **drowning, floodable** | `u8` each |
| 25 | **node_box, selection_box, collision_box** | `NodeBox` x3 (below) |
| 26 | sounds footstep, dig, dug | `SoundSpec` x3 (`string16 name`, `f32 gain`, `f32 pitch`, `f32 fade`) |
| 27 | legacy_facedir_simple, legacy_wallmounted | `u8`, `u8` |
| 28 | **node_dig_prediction** | `string16` (node the client shows after digging, usually `air`) |
| 29 | leveled_max, alpha, **move_resistance**, **liquid_move_physics**, post_effect_color_shaded | `u8` each |

`TileDef` (version 6): `u8 version`, `string16 name`, `TileAnimationParams`, `u16 flags`; then, by flag, 3 `u8`
colour bytes (`HAS_COLOR`), `u8` scale (`HAS_SCALE`), `u8` align style (`HAS_ALIGN_STYLE`).
`TileAnimationParams`: `u8 type` (0 none; 1 vertical frames: `u16 w`, `u16 h`, `f32 length`; 2 sheet: `u8 frames_w`,
`u8 frames_h`, `f32 frame_length`).
`NodeBox` (version 6): `u8 version`, `u8 type` (0 REGULAR, 1 FIXED, 2 WALLMOUNTED, 3 LEVELED, 4 CONNECTED);
types 1 and 3: `u16 n`, `n` x (`v3f min`, `v3f max`); type 2: three boxes (top, bottom, side) as `v3f min`,
`v3f max` each; type 4: 15 box lists, each `u16 n` + boxes, in the order `fixed, connect_top, bottom, front, left,
back, right, disconnected_top, bottom, front, left, back, right, disconnected, disconnected_sides`; REGULAR: nothing
more. Box coordinates are in BS units: a full node is -5 .. +5.
Self-check: every `ContentFeatures` string must be consumed exactly; on mismatch fall back to drawtype defaults
and log, as the Python client does.

### ITEMDEF (0x3D)

Decompressed: `u8 version=0`, `u16 count`, `count` x `string16 ItemDefinition`, then `u16 alias_count`,
`alias_count` x (`string16 alias`, `string16 target`). `ItemDefinition` version 6 (`itemdef.cpp`):

| Field | Encoding |
|-------|----------|
| version, **type** | `u8`, `u8` (0 none, 1 node, 2 craft, 3 tool) |
| **name**, description | `string16` each |
| inventory_image, wield_image | `ItemImageDef` (protocol >= 51: `string16 name`, `TileAnimationParams`) |
| wield_scale | `v3f` |
| **stack_max** | `s16` |
| usable, liquids_pointable | `u8` each |
| **tool_capabilities** | `string16` wrapper: empty, or a `ToolCapabilities` |
| **groups** | `u16 n`, `n` x (`string16`, `s16`) |
| node_placement_prediction | `string16` |
| sound_place, sound_place_failed | `SoundSpec` x2 |
| **range** | `f32` (reach of this item; the hand and most tools use 4.0, set per game) |
| palette_image, color | `string16`, ARGB `u32` |
| inventory_overlay, wield_overlay | `ItemImageDef` x2 |
| short_description | `string16` |
| sound_use, sound_use_air | `SoundSpec` x2 |
| place_param2 | `u8 present`, then `u8 value` if present |
| wallmounted_rotate_vertical | `u8` |
| touch_interaction | `u8 u8 u8` (nothing, node, object) |
| pointabilities | `string16` wrapper |
| wear_bar_params | `u8 present`, then `u8 version=1`, `u8 blend`, `u16 n`, `n` x (`f32 stop`, ARGB `u32`) |

`ToolCapabilities` (version 5, `tool.cpp`): `u8 version`, `f32 full_punch_interval`, `s16 max_drop_level`,
`u32 n_groupcaps`, each (`string16 group`, `s16 uses`, `s16 maxlevel`, `u32 n_times`, `n_times` x
(`s16 level`, `f32 time`)); `u32 n_damage_groups`, each (`string16 group`, `s16 value`); `u16 punch_attack_uses`.
**The Python client stops parsing after `groups`, so it never reads `range`.**

Dig time for a node is derived from these two tables (`tool.cpp getDigParams`); [04](04-actions.md#digging) gives
the recipe. The hand's capabilities come from the player's `hand` inventory list in Mineclonia, not from the
unnamed item.

## 4. Map

### BLOCKDATA (0x20) (`Server::SendBlockNoLock`, `MapBlock::serialize`)

```
v3s16 block_pos
zstd frame {                           (one frame, no content size)
    u8  flags            0x01 underground, 0x02 not all air, 0x08 not generated
    u16 lighting_complete
    u8  content_width = 2
    u8  params_width  = 2
    u16 param0[4096]     content ids        planar arrays, never run-length encoded
    u8  param1[4096]     light
    u8  param2[4096]
    node metadata list   (below)
}
u8 2                                   network-specific version byte, OUTSIDE the frame
```

Node index inside a block is `z*256 + y*16 + x`; a block position is the floor division of node coordinates by 16.
A block's *memory* may be a single repeated node on the server, but the network always carries the full arrays.
After each BLOCKDATA the client must send `GOTBLOCKS` (channel 2) with `u8 count` and the `v3s16` positions;
without it the server's in-flight window fills and the stream stalls. When the client drops a block it sends
`DELETEDBLOCKS` (`u8 count`, positions) so the server may send it again.

**Node metadata list**: `u8 version` (0 when empty, otherwise 2), then `u16 count`, then per entry a `u16` packed
position (`z*256+y*16+x` inside the block), `u32 n_vars` of (`string16 key`, `string32 value`, `u8 private`), then
the node's inventory in the text format of section 7, ending with `EndInventory\n`.

### Single-node updates

| Command | Layout | Notes |
|---------|--------|-------|
| ADDNODE 0x21 | `v3s16 pos`, node (`u16 param0`, `u8 param1`, `u8 param2`), `u8 keep_metadata` | `handleCommand_AddNode`; also used for state changes (doors, levers) |
| REMOVENODE 0x22 | `v3s16 pos` | |
| NODEMETA_CHANGED 0x59 | `string32` of **zlib** data: a metadata map with absolute `v3s16` positions | **always zlib**, never zstd |

The server does not reliably echo a placement or dig back to the player who did it: the real client predicts it
using `node_placement_prediction` and `node_dig_prediction`. The avatar mirrors both predictions locally and
reconciles with whatever ADDNODE or REMOVENODE arrives ([04](04-actions.md)).

### Which blocks arrive

The server sends a block only if it is within `min(wanted_range, max_block_send_distance)` blocks (the latter is
13 by default), inside the camera's view cone derived from the reported yaw, pitch and fov, and not occluded
(`server_side_occlusion_culling`). Unknown is not air. Setting the fov byte of PLAYERPOS to 255 (3.19 rad) widens
the cone to almost every direction, which the control layer uses while exploring ([03](03-world-model.md#streaming)).

## 5. Active objects

Players, mobs and dropped items. Type ids: `LUAENTITY` 7, `PLAYER` 100 (`activeobject.h`).

**ACTIVE_OBJECT_REMOVE_ADD (0x31)**: `u16 n_removed`, `n_removed` x `u16 id`; `u16 n_added`, then per object
`u16 id`, `u8 type`, `string32 init_data`.

`init_data` (`GenericCAO::processInitData`): `u8 version` (>= 1), `string16 name` (the registered entity name such
as `mobs_mc:zombie`, or the player name), `u8 is_player`, `u16 id`, `v3f position` (BS units), `v3f rotation`
(degrees; `Y` is yaw), `u16 hp`, `u8 n_messages`, then `n_messages` x `string32 message` where each message is a
command as below. **Our own player object arrives here too** (`is_player` and `name == our name`); its
`SET_PROPERTIES` message carries our collision box and eye height.

**ACTIVE_OBJECT_MESSAGES (0x32)**: repeated (`u16 id`, `string16 message`) until the payload ends. A message is
`u8 command` plus fields (`GenericCAO::processMessage`):

| Command | Fields |
|---------|--------|
| 0 SET_PROPERTIES | `ObjectProperties` (below) |
| 1 UPDATE_POSITION | `v3f pos`, `v3f velocity`, `v3f acceleration`, `v3f rotation`, `u8 interpolate`, `u8 is_end_position`, `f32 update_interval`, optional `u8 interpolate_rotation` (protocol 53). **Not sent for our own object.** |
| 2 SET_TEXTURE_MOD | `string16` |
| 3 SET_SPRITE | `v2s16`, `u16`, `f32`, `u8` |
| 4 PUNCHED | `u16 result_hp`. Also sets our own HP when it is addressed to us. |
| 5 UPDATE_ARMOR_GROUPS | `u16 n`, `n` x (`string16 group`, `s16 rating`) |
| 6 SET_ANIMATION, 7 SET_BONE_POSITION | ignore |
| 8 ATTACH_TO | `s16 parent_id` (-1 detaches), `string16 bone`, `v3f pos`, `v3f rot`, optional `u8 force_visible` |
| 9 SET_PHYSICS_OVERRIDE | `f32 speed, jump, gravity`, `u8 !sneak`, `u8 sneak_glitch`... the full list is in `content_cao.cpp` after line 1719; applies to our own object |
| 10 OBSOLETE | ignore |
| 11 SPAWN_INFANT | `u16 child_id`, `u8 type` |
| 12 SET_ANIMATION_SPEED, 13 STOP_ANIMATION | ignore |

`ObjectProperties` version 4 (`object_properties.cpp`), in order: `u8 version`, `u16 hp_max`, `u8 physical`,
`f32 0`, `v3f collisionbox min`, `v3f max`, `v3f selectionbox min`, `v3f max`, `u8 pointable`, `string16 visual`,
`v3f visual_size`, `u16 n`, `n` x `string16 texture`, `v2s16 spritediv`, `v2s16 initial_sprite_basepos`,
`u8 is_visible`, `u8 makes_footstep_sound`, `f32 automatic_rotate`, `string16 mesh`, `u16 n`, `n` x ARGB color,
`u8 collide_with_objects`, `f32 stepheight`, `u8 automatic_face_movement_dir`, `f32 ..._offset`, `u8 backface_culling`,
`string16 nametag`, ARGB nametag_color, `f32 ..._max_rotation_per_sec`, `string16 infotext`, `string16 wield_item`,
`s8 glow`, `u16 breath_max`, `f32 eye_height`, `f32 zoom_fov`, `u8 use_texture_alpha`,
`string16 damage_texture_modifier`, `u8 shaded`, `u8 show_on_minimap`, ARGB nametag_bgcolor, `u8 rotate_selectionbox`,
`u16 node content`, `u8 param1`, `u8 param2`, `u32 nametag_fontsize` (`0xFFFFFFFF` = unset), `u8 nametag_scale_z`,
`u8 step_up_mode`. Box coordinates are in node units here (the client multiplies by BS).
Dropped items are entities named `__builtin:item` whose `wield_item` is the item string.

## 6. State of the player

| Command | Layout | Meaning |
|---------|--------|---------|
| MOVEMENT 0x45 | 12 x `f32`: acceleration_default, acceleration_air, acceleration_fast, speed_walk, speed_crouch, speed_fast, speed_climb, speed_jump, liquid_fluidity, liquid_fluidity_smooth, liquid_sink, gravity. Multiply each by BS. | The physics constants. Server settings defaults (`defaultsettings.cpp:513`): acceleration 3 / 2 / 10; speed walk 4, crouch 1.35, fast 20, climb 3, jump 6.5; fluidity 1, smooth 0.5, sink 10; gravity 9.81. The packet is authoritative; the game may change it |
| MOVE_PLAYER 0x34 | `v3f pos`, `f32 pitch`, `f32 yaw` | Server teleport. Obey it. |
| MOVE_PLAYER_REL 0x5D | `v3f added_pos` | Relative teleport |
| PLAYER_SPEED 0x2B | `v3f added_velocity` | Knockback (`add_velocity`); **(verify the unit before applying)** |
| HP 0x33 | `u16 hp`, optional `u8 damage_effect` | |
| BREATH 0x4E | `u16 breath` | |
| TIME_OF_DAY 0x29 | `u16 time (0..23999)`, `f32 speed` | |
| PRIVILEGES 0x41 | `u16 n`, `n` x `string16` | Needs `interact` to dig and place, `shout` to chat |
| EYE_OFFSET 0x52 | `v3f first`, `v3f third`, optional `v3f third_front` | Adds to the eye position for rays |
| INVENTORY 0x27 | `string32 text inventory`, `u8 skip_wield_anim` (protocol >= 52) | Section 7 |
| DETACHED_INVENTORY 0x43 | `string16 name`, `u8 keep` (0 deletes), `u16 ignored`, text inventory | |
| CHAT_MESSAGE 0x2F | `u8 version=1`, `u8 type` (0 raw, 1 normal, 2 announce, 3 system), `wstring sender`, `wstring message`, `u64 timestamp` | |
| UPDATE_PLAYER_LIST 0x56 | `u8 type` (0 init, 1 add, 2 remove), `u16 n`, `n` x `string16 name` | |
| SHOW_FORMSPEC 0x44 | `string32 formspec`, `string16 formname` | `__builtin:death` means we died |
| HUD_SET_PARAM 0x4D | `u16 param`, `string16 value`; param 1 = hotbar size, value is an `s32` in 4 bytes | Wield indices must be below it |
| DEATHSCREEN_LEGACY 0x37 | empty | Very old servers only |

Death: HP reaches 0 and the server shows `__builtin:death`. Respawn by sending INVENTORY_FIELDS for form
`__builtin:death` with the fields the button produces (`btn_respawn`, `quit`); the server respawns the player when
`fields.quit` is set and HP is 0 (`builtin/game/death_screen.lua:41`). Mineclonia 0.125.0 does not replace this
screen (no `show_death_screen` or `btn_respawn` in its mods), but it empties the inventory on death
(`mcl_death_drop`), so the items lie where the avatar died.

## 7. Inventories

Text format, line based (`inventory.cpp`):

```
List main 36
Width 0
Item mcl_core:stone 12
Empty
Item mcl_tools:pick_iron 1 1234 <meta>
EndInventoryList
KeepList craft
EndInventory
```

`List <name> <size>` starts a list and `EndInventoryList` ends it; slots are `Empty` or `Item <itemstring>`, where
the itemstring is `name [count [wear [metadata]]]` and the name may be a JSON string if it needs quoting.
`KeepList <name>` means "unchanged since the last update": **merge, do not replace**. Lists absent from an update
are removed.

Lists of `current_player` in Mineclonia 0.125.0: `main` (36, width 9), `craft` (**always size 9, width 3**; the 2x2
inventory grid only draws slots 0, 1, 3 and 4), `craftpreview`, `craftresult`, `armor` (5), `offhand` (1), `hand`
(1) and a few helper lists (`mcl_inventory/init.lua:263`, `mcl_inventory/survival.lua:126`). **All indices on the
wire are 0-based** while Lua's are 1-based, so Mineclonia's `armor` index 2 (head) is wire index 1.

### Client actions

`TOSERVER_INVENTORY_ACTION (0x31)` carries one line of text (`inventorymanager.cpp`):

```
Move <count> <from_inv> <from_list> <from_index> <to_inv> <to_list> <to_index>
MoveSomewhere <count> <from_inv> <from_list> <from_index> <to_inv> <to_list>
Drop <count> <from_inv> <from_list> <from_index>
Craft <count> <inv>
```

An inventory spec is `current_player`, `player:<name>`, `nodemeta:<x>,<y>,<z>` or `detached:<name>`. The server
refuses moves out of `craftpreview` and into `craftpreview` or `craftresult`. It answers by resending the changed
lists (`INVENTORY`), which is the confirmation. `Drop` spawns the item entity 1.2 nodes above the feet with
velocity `look_dir * 2.9` plus 2 upward in the engine (`builtin/game/item.lua`, `core.item_drop`); Mineclonia
replaces it with `look_dir * 4` plus 2, and drops a single item when sneak is held
(`mcl_item_entity/init.lua:255`, [04](04-actions.md#giving-and-throwing-items)).

## 8. Client to server: the commands that carry the game

### PLAYERPOS (0x23, unreliable)

```
v3s32 position * 100          the engine's BS-unit position times 100, so wire = node coordinate * 1000
v3s32 speed    * 100          likewise: wire = nodes per second * 1000
s32   pitch    * 100          degrees; positive looks down
s32   yaw      * 100          degrees
u32   keys                    section 8.1
u8    fov * 80                255 = widest, about 3.19 rad
u8    wanted_range            ceil(range_in_nodes / 16), i.e. blocks
u8    bits                    bit 0: camera inverted
f32   movement_speed          0..1
f32   movement_direction      radians relative to yaw: 0 forward, +pi/2 right
```

(`client.cpp writePlayerPos`, read by `Server::process_PlayerPos`.) Fields from `bits` on are optional for old
servers and mandatory for us. The server marks us dead-and-ignored while HP is 0, and **resets our position
(sending MOVE_PLAYER) when `checkMovementCheat()` trips**. The real client sends one PLAYERPOS every `send_interval`
and pauses after five identical ones.

**Look direction** (`ObjectRef::l_get_look_dir`): with `pitch` and `yaw` in radians as sent,
`dir = (-sin(yaw)*cos(pitch), -sin(pitch), cos(yaw)*cos(pitch))`. Yaw 0 faces +Z, yaw 90 degrees faces -X.

#### 8.1 Key bits

`KeyBits.kt`, from `player.cpp PlayerControl::getKeysPressed`:

| Bit | Mask | Key | Bit | Mask | Key |
|-----|------|-----|-----|------|-----|
| 0 | 1 | forward | 5 | 32 | aux1 (sprint) |
| 1 | 2 | backward | 6 | 64 | sneak |
| 2 | 4 | left | 7 | 128 | dig (left mouse) |
| 3 | 8 | right | 8 | 256 | place (right mouse) |
| 4 | 16 | jump | 9 | 512 | zoom |

The four direction bits are derived from `movement_direction`: a bit is set when the angle is within 3/8 pi of
that direction, so a diagonal sets two. The server reconstructs `get_player_control()` from this word every packet.

### INTERACT (0x39, reliable)

```
u8     action        0 START_DIGGING, 1 STOP_DIGGING, 2 DIGGING_COMPLETED, 3 PLACE, 4 USE, 5 ACTIVATE
u16    wield_index   must be < hotbar size
string32 pointed_thing
...    then the same position block as PLAYERPOS (position, speed, pitch, yaw, keys, fov, range, bits, movement)
```

`PointedThing`: `u8 version=0`, `u8 type` (0 nothing; 1 node: `v3s16 under`, `v3s16 above`; 2 object: `u16 id`).
(`Client::interact`, `Server::handleCommand_Interact`.)

| Action | Meaning |
|--------|---------|
| START_DIGGING | begins digging the node, **or punches the object** |
| STOP_DIGGING | aborts |
| DIGGING_COMPLETED | claims the node is dug; accepted only after the dig time has elapsed (lag-pool tolerance) |
| PLACE | right-click on a node: runs `on_rightclick` (doors, levers, buttons, chests, tables), else the wielded item's `on_place` |
| USE | left-click with a wielded item that has `on_use` |
| ACTIVATE | right-click on nothing: the wielded item's `on_secondary_use` (eat, equip armor, start a bow) |

The server ignores INTERACT from a dead player, requires the `interact` privilege, checks that the distance from
our eye to the target is at most the wielded item's `range` plus 2.6 nodes (the target point is the **centre of the
node**, or the object's base position; `Server::checkInteractDistance`, `network/serverpackethandler.cpp:848`), and
ignores a `wield_index` at or above the hotbar size. A right-click (PLACE) on a node runs the node's `on_rightclick`
**only if the sneak bit in the packet's key word is clear** (`core.item_place`, `builtin/game/item.lua:337`). `TOSERVER_PLAYERITEM (0x37, u16 index)` also selects a slot, with the same bounds check.

### Other client commands

| Command | Layout |
|---------|--------|
| GOTBLOCKS 0x24, DELETEDBLOCKS 0x25 | `u8 count`, `count` x `v3s16` |
| CHAT_MESSAGE 0x32 | `wstring message` (slash commands go through it). At most `chat_message_max_size` = 500 characters, and `chat_message_limit_per_10sec` = 8 messages; going far over (`chat_message_limit_trigger_kick` = 50) kicks the player (`defaultsettings.cpp:488`, `Server::handleChat`) |
| DAMAGE 0x35 | `u16 amount`: **fall damage is computed by the client and reported with this**; the server applies it |
| INVENTORY_FIELDS 0x3C | `string16 formname`, `u16 n`, `n` x (`string16 name`, `string32 value`): formspec answers, respawn, closing a container |
| NODEMETA_FIELDS 0x3B | `v3s16 pos`, `string16 formname`, `u16 n`, then fields as above: signs, node formspecs |
| MODCHANNEL_JOIN 0x17, LEAVE 0x18, MSG 0x19 | `string16 channel` [, `string16 message`]. Needs `enable_mod_channels` on the server (off by default) |

## 9. Server rules that shape the client

Defaults of 5.18.1 as configured by the docker image; read the live values from `luanti.conf` when in doubt.

- `anticheat_flags` = digging, interaction, movement; movement tolerance 1.0. The speed budget comes from
  `MOVEMENT`. Walking is 4 nodes/s, sprinting needs the `fast` privilege, jumping 6.5.
- Digging is checked against the time since `START_DIGGING` and a lag pool; a dig completed too early, on a node
  other than the one started, or out of reach is silently ignored ([04](04-actions.md#digging) has the rules).
- `enable_damage` is on. `default_privs` = `interact, shout`.
- `dedicated_server_step` 0.09 s; `active_object_send_range_blocks` 8 (entities within 128 nodes);
  `max_block_send_distance` 13; occlusion culling on; `time_speed` 72.
- Chat is rate-limited; mod channels are disabled.

## 10. Corrections to the Python client

Found by comparing it with the 5.18.1 source. They are listed so nobody "fixes" the new code to match the old.

| Python behaviour | Correct |
|------------------|---------|
| Access-denied code table | See the enum in section 2 |
| `PUNCHED` parsed as two `u16` | One `u16 result_hp` |
| Decompression chosen by serialization version | Chosen by protocol version (>= 48 zstd) |
| Node metadata changes decoded as zstd | `NODEMETA_CHANGED` is always zlib |
| `TOSERVER_DAMAGE` never sent | Fall damage must be reported |
| `keyPressed` always 0 | Real key bits; needed for bows, eating, any held button |
| ItemDefinition parsed only up to `groups` | Continue to `range` and beyond |
| Advertises 5.16.1, protocol max 48 | Advertise 54 |
| Hostility from name keywords | Knowledge pack ([09](09-game-knowledge.md)) |

## 11. How to check a fact

1. Read the cited function in `reference-codebases/luanti/`.
2. Capture real traffic: run the `luanti-shark` proxy from `reference-codebases/luanti-rs/` between a stock Luanti
   client and the docker server, save the datagrams, and decode them in a test ([07](07-testing.md)).
3. For a value that depends on game configuration, ask the server: `core.settings:get(...)` through a one-off Lua
   probe on the test server, never by guessing.
