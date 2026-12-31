#!/usr/bin/env python3
"""Writes the Mineclonia recipe wiki pages from the knowledge dump.

    python3 -I scripts/gen_recipe_pages.py [knowledge/mineclonia] [ondra-mcp/src/main/resources/META-INF/wiki/mineclonia/recipes]

One page per craftable or smeltable item: `<item id with ':' replaced by '_'>.md`, starting with a header the MCP parses:

    ---
    item: mcl_core:stick
    recipes: 2
    recipe: produces=4 station=none needs=group:wood*2
    recipe: produces=1 station=none needs=mcl_bamboo:bamboo_small*2
    ---

`needs` is a comma separated list of `<item or group:name>*<count>`; `station` is none (the 2x2 hand grid),
crafting_table or furnace. Also writes `index.md`, the list of the key recipes. Existing pages are replaced.
"""
import json
import os
import re
import sys
from collections import Counter

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
knowledge = sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "knowledge", "mineclonia")
target = sys.argv[2] if len(sys.argv) > 2 else os.path.join(root, "ondra-mcp", "src", "main", "resources", "META-INF", "wiki", "mineclonia", "recipes")

# The key recipes listed in the index: item id -> what it is for.
INDEX = [
    # basics
    ("mcl_trees:wood_oak", "oak planks: 4 from one log, no table needed; any wood works as `group:wood`"),
    ("mcl_core:stick", "sticks: 4 from two planks, no table needed; the handle of every tool"),
    ("mcl_crafting_table:crafting_table", "crafting table: 2x2 planks; place it and open it for 3x3 recipes"),
    ("mcl_torches:torch", "torch: coal above a stick, 4 at once, no table needed; light for stairs and mines"),
    # wooden tools
    ("mcl_tools:pick_wood", "wooden pickaxe: the first tool, digs stone and coal"),
    ("mcl_tools:axe_wood", "wooden axe: fast on logs and planks"),
    ("mcl_tools:shovel_wood", "wooden shovel: fast on dirt, sand and gravel"),
    ("mcl_farming:hoe_wood", "wooden hoe: turns dirt into farmland for crops"),
    ("mcl_tools:sword_wood", "wooden sword: the first real weapon"),
    # stone tools
    ("mcl_tools:pick_stone", "stone pickaxe: digs iron ore, lasts longer than wood"),
    ("mcl_tools:axe_stone", "stone axe: better wood tool and a decent weapon"),
    ("mcl_tools:shovel_stone", "stone shovel: faster soil digging"),
    ("mcl_farming:hoe_stone", "stone hoe: a sturdier farming tool"),
    ("mcl_tools:sword_stone", "stone sword: the standard early weapon"),
    # iron tools
    ("mcl_tools:pick_iron", "iron pickaxe: digs diamonds and everything softer"),
    ("mcl_tools:axe_iron", "iron axe: fast wood tool and strong weapon"),
    ("mcl_tools:shovel_iron", "iron shovel: fastest soil digging"),
    ("mcl_farming:hoe_iron", "iron hoe: durable farming tool"),
    ("mcl_tools:sword_iron", "iron sword: strong weapon for night fights"),
    # smelting and storage
    ("mcl_core:iron_ingot", "iron ingot: smelt iron ore in a furnace; needed for iron tools and armor"),
    ("mcl_furnaces:furnace", "furnace: 8 cobblestone; smelts ore into ingots and cooks food"),
    ("mcl_chests:chest", "chest: 8 planks; stores items"),
    # armor
    ("mcl_armor:helmet_iron", "iron helmet: head armor"),
    ("mcl_armor:chestplate_iron", "iron chestplate: body armor, the biggest single protection"),
    ("mcl_armor:leggings_iron", "iron leggings: leg armor"),
    ("mcl_armor:boots_iron", "iron boots: foot armor"),
    ("mcl_shields:shield", "shield: held in the off hand to block hits"),
    # diamond
    ("mcl_tools:pick_diamond", "diamond pickaxe: digs obsidian and every ore"),
    ("mcl_tools:sword_diamond", "diamond sword: the strongest common weapon"),
    # utility and building
    ("mcl_core:ladder", "ladder: climbs walls and pits"),
    ("mcl_buckets:bucket_empty", "bucket: carries water or lava; water stops lava and fall damage"),
    ("mcl_doors:door_oak", "oak door: closes a doorway (there is no door-toggle tool, so a plain gap is simpler)"),
    ("mcl_stairs:stair_cobble", "cobblestone stairs: 4 from 6 cobblestone; steps for builds"),
    ("mcl_beds:bed_red_bottom", "red bed: sleep through the night and set the respawn point"),
    # food, ranged, tools of the trade
    ("mcl_farming:bread", "bread: food from wheat"),
    ("mcl_bows:bow", "bow: ranged weapon, needs arrows"),
    ("mcl_bows:arrow", "arrow: ammunition for the bow"),
    ("mcl_tools:shears", "shears: cut leaves, wool and cobwebs"),
    ("mcl_fire:flint_and_steel", "flint and steel: lights fires"),
    ("mcl_compass:compass", "compass: points to the world spawn"),
]

ESCAPES = re.compile(r"\x1b\([^)]*\)|\x1b[A-Za-z]")


def clean(text):
    return ESCAPES.sub("", text or "").strip().splitlines()[0].strip() if text and text.strip() else ""


def page_name(item):
    return item.replace(":", "_")


def split_output(spec):
    name, _, count = spec.partition(" ")
    return name, int(count) if count else 1


def variant(recipe):
    items = recipe["items"]
    width = recipe["width"]
    needs = Counter(i["item"] for i in items)
    if recipe["type"] == "cooking":
        station = "furnace"
    elif width == 0:
        station = "crafting_table" if len(items) > 4 else "none"
    else:
        rows = (max(i["index"] for i in items) - 1) // width + 1
        station = "crafting_table" if width > 2 or rows > 2 else "none"
    return {"produces": split_output(recipe["output"])[1], "station": station, "needs": needs, "recipe": recipe}


def short(spec):
    return spec if spec.startswith("group:") else spec.split(":", 1)[-1]


def grid_lines(v):
    recipe = v["recipe"]
    width = recipe["width"]
    if recipe["type"] == "cooking":
        return [f"Smelt `{recipe['items'][0]['item']}` in a furnace with fuel."]
    if width == 0:
        return ["Shapeless (any arrangement): " + ", ".join(f"{n} x `{k}`" for k, n in sorted(v["needs"].items()))]
    cells = {i["index"]: i["item"] for i in recipe["items"]}
    rows = (max(cells) - 1) // width + 1
    lines = ["```"]
    for r in range(rows):
        lines.append(" | ".join(short(cells.get(r * width + c + 1, ".")) for c in range(width)))
    lines.append("```")
    return lines


def needs_text(needs):
    return ",".join(f"{k}*{n}" for k, n in sorted(needs.items()))


recipes = json.load(open(os.path.join(knowledge, "recipes.json")))
items = json.load(open(os.path.join(knowledge, "items.json")))
os.makedirs(target, exist_ok=True)
for name in os.listdir(target):
    if name.endswith(".md"):
        os.remove(os.path.join(target, name))

seen = {}
for item, alternatives in sorted(recipes.items()):
    variants, keys = [], set()
    for r in alternatives:
        if split_output(r["output"])[0] != item:
            continue
        v = variant(r)
        key = (v["produces"], v["station"], tuple(sorted(v["needs"].items())))
        if key not in keys:
            keys.add(key)
            variants.append(v)
    if not variants:
        continue
    if page_name(item) in seen:
        sys.exit(f"page name collision: {item} and {seen[page_name(item)]}")
    seen[page_name(item)] = item
    description = clean(items.get(item, {}).get("description"))
    out = ["---", f"item: {item}", f"recipes: {len(variants)}"]
    out += [f"recipe: produces={v['produces']} station={v['station']} needs={needs_text(v['needs'])}" for v in variants]
    out += ["---", "", f"# {item}"]
    if description:
        out += ["", description]
    for n, v in enumerate(variants, 1):
        station = {"none": "no station (2x2 hand grid)", "crafting_table": "crafting table", "furnace": "furnace"}[v["station"]]
        out += ["", f"## Recipe {n}: {station}, makes {v['produces']}", ""] + grid_lines(v)
    open(os.path.join(target, page_name(item) + ".md"), "w").write("\n".join(out) + "\n")

lines = ["# Important recipes", "",
         "Read one with page `mineclonia/recipes/<item id>` (a `:` in the id may be written as `_`). "
         "Every page starts with a header: what it needs and how many, how many it makes, and the station "
         "(none = the 2x2 hand grid, crafting_table, furnace). "
         "`mineclonia/recipes/all` lists every known recipe and `mineclonia/recipes/craftable` the ones you can make with what you carry now.", ""]
for item, text in INDEX:
    if page_name(item) not in seen:
        sys.exit(f"index item without a recipe: {item}")
    lines.append(f"{item}: {text}")
open(os.path.join(target, "index.md"), "w").write("\n".join(lines) + "\n")
print(f"{len(seen)} recipe pages, {len(INDEX)} in the index, written to {target}")
