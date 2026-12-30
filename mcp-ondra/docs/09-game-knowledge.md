# 09 Game knowledge

The protocol tells a client what the world *looks like* and what items and nodes *are*; it does not tell it the rules
of the game. A player who knows nothing of Mineclonia's recipes, mobs and food cannot play it. This document says
where each kind of fact comes from, how the missing ones are loaded, and how they are kept out of the engine layers
and out of git ([ADR 0009](adr/0009-game-knowledge-packs.md)).

## Where each fact lives

| Question | On the wire? | Where the avatar gets it |
|----------|:------------:|--------------------------|
| Can I walk through, stand on, climb, swim in, get hurt by this node? | yes | `NODEDEF` (walkable, climbable, liquid, `damage_per_second`, boxes) |
| How long does this tool take to dig that node, and how much wear? | yes | `ITEMDEF` tool capabilities and node groups, plus the stack's metadata override ([04](04-actions.md#digging)) |
| How far can I reach with this item? | yes | `ITEMDEF` `range`, the hand is the item named `""` |
| Is this node a door, button, lever, chest? | partly | `rightclickable` flag and groups from `NODEDEF`; which *states* pair up (open and closed door) is game knowledge |
| Which piece of armor is this, how strong? | yes | `ITEMDEF` groups `armor_head`, `armor_torso`, `armor_legs`, `armor_feet`, `mcl_armor_points`, `mcl_armor_toughness`, `mcl_armor_uses` |
| Can I eat this, how many hunger points? | yes | `ITEMDEF` groups `food` (2 food, 3 drink) and `eatable` (hunger points) |
| How much *saturation* does it give? | no | pack (`_mcl_saturation` is a custom definition field) |
| What is the recipe for X? What does X cook into? How long does fuel burn? | **no** | pack, or probing |
| Is this entity hostile? Its health, damage, reach, drops? | **no** (names only) | pack, or learning at run time |
| How bright is it here? Is it night? | yes | `param1` of nodes plus `light_source`, and `TIME_OF_DAY` |
| What does the game do on death (drop items, respawn point)? | no | the `GameProfile` |

So everything about *nodes, items, tools, armor and food values* comes from the server itself every time the avatar
connects and is therefore always right for the running game, including modded games. Only **recipes, mob data and a
few rules** need a pack.

## Knowledge packs

A pack is a directory of JSON files, one per game and game version, found under `ONDRA_KNOWLEDGE_DIR`
(default `$XDG_DATA_HOME/ondra/knowledge`, falling back to `~/.local/share/ondra/knowledge`):

```
knowledge/mineclonia/0.125.0/
  manifest.json     schema version, game, game version, Luanti version, generation date, itemdef hash, counts
  recipes.json      crafting recipes (shaped and shapeless)
  cooking.json      smelting, blasting, smoking
  fuels.json        burn times
  mobs.json         entities that are creatures, with their stats
  foods.json        saturation and effects (hunger points come from the wire)
  nodes.json        door, trapdoor and gate state pairs, interactive kinds, which nodes need power
```

Schemas (all fields not marked optional are required; unknown fields are ignored so packs can grow):

```jsonc
// manifest.json
{ "schema": 1, "game": "mineclonia", "game_version": "0.125.0", "luanti": "5.18.1",
  "generated": "2026-12-30T12:00:00Z", "itemdef_hash": "sha256:…", "counts": { "recipes": 1530, "mobs": 41 } }

// recipes.json: an array
{ "output": "mcl_tools:pick_wood", "count": 1, "type": "shaped", "width": 3, "height": 3,
  "grid": [["group:wood","group:wood","group:wood"], [null,"mcl_core:stick",null], [null,"mcl_core:stick",null]],
  "replacements": [] }
{ "output": "mcl_core:stick", "count": 4, "type": "shaped", "width": 1, "height": 2, "grid": [["group:wood"],["group:wood"]] }
{ "output": "mcl_dye:white", "count": 1, "type": "shapeless", "items": ["mcl_core:bone"] }

// cooking.json / fuels.json
{ "input": "mcl_core:stone_with_iron", "output": "mcl_core:iron_ingot", "time": 10, "stations": ["furnace","blast_furnace"] }
{ "item": "mcl_core:coal_lump", "burntime": 80 }

// mobs.json (optional fields marked ?)
{ "name": "mobs_mc:zombie", "kind": "monster", "hostile": true, "hp": 20,
  "armor_groups": { "fleshy": 90, "undead": 90 }, "collisionbox": [-0.3,0,-0.3,0.3,1.95,0.3],
  "attack": { "type": "melee", "damage": 3, "reach": 2.0, "interval": 1.0 },       // ?
  "burns_in_daylight": true, "drops": ["mcl_mobs:rotten_flesh"] }                  // ?

// nodes.json
{ "state_pairs": [ ["mcl_doors:wooden_door_b_1","mcl_doors:wooden_door_b_2"] ],
  "needs_power": ["mcl_doors:iron_door_b_1"], "kinds": { "mcl_buttons:button_stone_off": "button" } }
```

Items named `group:<name>` in a recipe mean "any item in that group"; the avatar expands them from the item
groups on the wire and from what it carries.

### Loading and matching

`KnowledgeStore` (in `ondra-skills`) loads the directory matching the server's game id and version, which it learns
from the definitions: the game id from a node-prefix census, or from `ONDRA_GAME` when set, and the version from the
pack directory the user pointed at. On connect it compares the manifest's `itemdef_hash` with the hash of the
`ITEMDEF` it just received:

- equal: the pack is current;
- different: warn once, drop every recipe that mentions an item the server does not define, keep the rest;
- no pack: log what is missing and run on the fallbacks below.

The store is immutable after loading and shared by every skill; `recipes`, `describe` and the compat `craft` tool
read it ([05](05-mcp-surface.md)).

## Generating a pack: the dump mod

`server-mods/ondra_dump/` (planned, M5; our code under the module's licence) is a small Lua mod that runs inside the
server and writes the pack. It needs no engine changes and changes nothing in the world:

- recipes: for every registered item, `core.get_all_craft_recipes(name)` gives the shaped and shapeless recipes with
  their grids, and cooking and fuel entries come from `core.get_craft_result` probes with the `cooking` and `fuel`
  methods;
- creatures: every entry of `core.registered_entities` that carries the game's mob fields (`type`, `hp_max`,
  `damage`, `armor`, ...; in Mineclonia `mcl_mobs.register_mob` stores them on the entity table);
- foods: items with the saturation field, joined with the `eatable` group;
- node facts: door, trapdoor and gate pairs found by the game's own naming and metadata fields.

Run it once per game version: set `ondra_dump_on_start = true` in the server's `minetest.conf` and restart, or run
`/ondra_dump` as an administrator. It writes to `<world>/ondra-knowledge/<game>/<version>/`; copy that directory
out (`docker cp`) into `ONDRA_KNOWLEDGE_DIR`. The same mod, under the integration setup of [07](07-testing.md),
produces the pack the tests use.

The mod reads game data through the public Lua API; it does not copy code from the game. Which fields to read for a
given game is the `GameProfile`'s business, so supporting another game means writing a profile and re-running the
dump.

## Without a pack

The avatar must still be useful, just less informed:

| Need | Fallback |
|------|----------|
| Recipes | The `craft` tool accepts an explicit `grid` the model supplies; the `Crafter` places it and reads `craftpreview` before committing, so a wrong recipe costs nothing. A small built-in table of the universal tool shapes (pickaxe, axe, shovel, sword, hoe, sticks, planks from logs) covers the first minutes. |
| Fuel and cooking | Put the item in, watch the furnace's node metadata (`fuel_totaltime`, `fuel_time`, `src_time`; **verify** names on the first run), and learn the times for the session. |
| Hostility | Unknown entities are neutral until one is the only candidate near us when we take damage; then it is marked hostile for the session and logged. No name keywords, which misclassify (a "zombie villager" is not a zombie). |
| Mob health and damage | Unknown; the avatar uses its *own* HP as the retreat signal, which is observable. |
| Armor and food | Already on the wire (above). |

## The `GameProfile`

Game rules that do not fit in a pack, or in the wire definitions, live in one interface, with a Mineclonia
implementation and a generic default:

| Member | Mineclonia value |
|--------|------------------|
| `armorSlots` | head 1, torso 2, legs 3, feet 4 on the wire, quick-equip 0 ([04](04-actions.md#armor)) |
| `hotbarSize` | 9, read from `HUD_SET_PARAM` rather than assumed |
| `craftGrid` | list `craft`, width 3; the 2x2 inventory grid uses slots 0, 1, 3, 4; a table is needed within reach for 3x3 |
| `holdToEatSeconds` | 1.61 |
| `bowCharge` | half 0.2 s, full 0.5 s, speed 60 nodes/s, gravity 9.81, zoom bit route |
| `handRange` | 4.5 (from the hand item definition when present) |
| `deathBehaviour` | drops `main`, `craft`, `armor`, `offhand`; items live 300 s; respawn through `__builtin:death` |
| `dropVelocity`, `pickupMagnetRadius` | look direction x 4 plus 2 up; 2 nodes after 1 s |
| `hungerSource` | the `hunger` statbar HUD (texture `hbhunger_icon.png`), planned |
| `fluidAndHazardNodes` | lava, fire, cactus and so on, derived from `damage_per_second` first, names last |

The engine layers (`ondra-protocol`, `-transport`, `-world`, `-session`, `-control`) never reference a game; skills
ask the profile. This is what keeps "Luanti avatar" and "Mineclonia player" separable.

## Provenance and licensing

- `mineclonia-src/` is a read-only reference (GPL-3.0). Nothing is copied from it; facts such as constants and field
  names are cited by file in these documents so a reader can check them.
- Packs are **generated locally from the user's own server and not committed**: they contain the game's recipe and
  mob data, which are the game's content. What is committed is the schema, a small *synthetic* sample game
  (`ondra-skills/src/test/resources/knowledge/testgame/`, invented items) for tests, and the dump mod.
- The pinned Luanti reference clone, the luanti-rs clone and the game checkouts are ignored by git
  (`reference-codebases/README.md`).

## Keeping packs current

A server upgrade changes recipes; the `itemdef_hash` check on connect notices and says so. A stale pack degrades to
"some recipes unknown", never to wrong behaviour, because recipes are verified against `craftpreview` before
anything is crafted and facts on the wire are always taken from the live server.

## Local generation (as built)

`scripts/dump-knowledge.sh` runs the `server-mods/ondra_dump` mod against a throw-away local server and writes
`knowledge/mineclonia/{recipes,fuel,items,mobs}.json` (gitignored). The `ondra-game` module loads it
(`KnowledgePack`, `RecipeBook`, `MinecloniaProfile`); point `ONDRA_KNOWLEDGE_DIR` at another directory to override.
Without a pack the server still runs, but `craft`, `recipes` and mob facts are unavailable.
