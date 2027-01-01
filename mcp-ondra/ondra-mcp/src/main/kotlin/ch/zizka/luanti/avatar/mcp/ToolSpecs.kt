package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.impl.ThreatResponse
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Description of one model-facing MCP tool and its JSON input contract. */
internal data class ToolSpec(
    val name: String,
    val description: String,
    val properties: JsonObject,
    val required: List<String> = emptyList(),
    val compatibility: Boolean = false,
) {
    val inputSchema: ToolSchema
        get() = ToolSchema(properties = properties, required = required)

    val annotations: ToolAnnotations
        get() = ToolAnnotations(
            readOnlyHint = name in READ_ONLY_TOOLS,
            destructiveHint = name in DESTRUCTIVE_TOOLS,
            idempotentHint = name in IDEMPOTENT_TOOLS,
        )
}

private val READ_ONLY_TOOLS = setOf(
    "status", "inventory", "entities", "node_at", "cube_bitmap", "area_heightmap", "find_blocks", "map", "look_around",
    "path_check", "recipes", "describe", "job_status", "wiki", "blueprint",
)

private val DESTRUCTIVE_TOOLS = setOf(
    "dig", "mine_to_depth", "attack", "shoot", "drop", "give", "container", "smelt",
)

private val IDEMPOTENT_TOOLS = setOf("look_at", "look", "select_slot", "stop", "connect", "disconnect")

private val COMPATIBILITY_TOOLS = setOf(
    "connect", "disconnect", "status", "inventory", "goto", "look_at", "dig", "dig_batch", "place",
    "place_batch", "chat", "chat_read", "wait", "find_blocks", "node_at", "craft", "open_crafting_table",
    "smelt", "mine_to_depth", "defend", "entities",
)

internal val TOOL_SPECS: List<ToolSpec> = listOf(
    spec("connect", "Connect to the Luanti server.", listOf(
        "host" to stringField("Server host; defaults to LUANTI_HOST."),
        "port" to intField("Server port; defaults to LUANTI_PORT."),
        "username" to stringField("Player name; defaults to LUANTI_USER."),
        "password" to stringField("Server password; defaults to LUANTI_PASSWORD."),
        "wait_for_map" to numberField("Seconds to wait for nearby map data.", 15),
    )),
    spec("disconnect", "Disconnect from the server.", emptyList()),
    spec("status", "Position, health, time, nearby threats.", emptyList()),
    spec("inventory", "Carried items, armor, selected slot.", emptyList()),
    spec("goto", "Walk to integer x, y, z.", listOf(
        "x" to intField("Target node coordinate, east-west."),
        "y" to intField("Target node coordinate, vertical."),
        "z" to intField("Target node coordinate, north-south."),
        "tolerance" to numberField("Arrival tolerance in nodes.", 1),
        "timeout" to numberField("Action deadline in seconds.", 180),
        "preempt" to boolField("Cancel the current movement job before starting."),
        "dig" to boolField("When no walkable route exists, tunnel through diggable blocks (slow; never through protected builds)."),
    ), listOf("x", "y", "z"), job = true),
    spec("look_at", "Turn toward a node or entity.", listOf(
        "x" to intField("Target node coordinate, east-west."),
        "y" to intField("Target node coordinate, vertical."),
        "z" to intField("Target node coordinate, north-south."),
        "entity" to intField("Visible entity id; use this instead of x, y and z."),
    )),
    spec("dig", "Dig one node, collect drops.", listOf(
        "x" to intField("Node coordinate, east-west."),
        "y" to intField("Node coordinate, vertical."),
        "z" to intField("Node coordinate, north-south."),
        "timeout" to numberField("Action deadline in seconds.", 30),
        "tool" to stringField("Optional item name to use as the digging tool."),
        "collect" to boolField("Wait for the drops to be collected.", true),
    ), listOf("x", "y", "z"), job = true),
    spec("place", "Place an item in one cell.", listOf(
        "x" to intField("Cell node coordinate, east-west."),
        "y" to intField("Cell node coordinate, vertical."),
        "z" to intField("Cell node coordinate, north-south."),
        "item" to stringField("Item name to place."),
        "against" to stringField("Optional support node as 'x,y,z'."),
        "sneak" to boolField("Sneak while placing against a node."),
        "facing" to numberField("Optional facing yaw in degrees."),
    ), listOf("x", "y", "z", "item")),
    spec("dig_batch", "Dig 2-4 nearby nodes in order.", listOf(
        "positions" to positionsField("Two to four [x, y, z] node positions, in order.", 2, 4),
        "timeout" to numberField("Deadline in seconds for each target.", 30),
    ), listOf("positions"), job = true),
    spec("place_batch", "Place an item at 2-48 scattered cells.", listOf(
        "positions" to positionsField("Two to 48 [x, y, z] node positions, in build order.", 2, 48),
        "item" to stringField("Item name to place at each cell."),
    ), listOf("positions", "item"), job = true),
    spec("chat", "Send one chat message.", listOf(
        "message" to stringField("Text to send in game chat."),
    ), listOf("message")),
    spec("chat_read", "Read unread chat lines.", emptyList()),
    spec("wait", "Wait a few seconds in place. Rarely useful: prefer digging stone, crafting, gathering or sleeping in a bed. A second wait in a row (with no action between) is refused.", listOf(
        "seconds" to numberField("How many seconds to wait, from 1 to 30.", 10),
    )),
    spec("find_blocks", "Find nearby nodes by name or group.", listOf(
        "name" to stringField("Node name or group:<name> to search for."),
        "radius" to intField("Search radius in nodes.", 32),
        "limit" to intField("Maximum number of matching positions.", 20),
        "nearest_first" to boolField("Sort matching positions nearest first.", true),
    ), listOf("name")),
    spec("area_heightmap", "The ground around you seen from above as a square of characters, one per x/z column: the height of the ground relative to where you stand. 0 = same level, A..Z = 1..26 higher, a..z = 1..26 lower, ? = unknown. Diameter up to 99. Spot hills, pits, cliffs and flat places at a glance.", listOf(
        "diameter" to intField("Square edge in nodes, odd, 1 to 99 (an even number is raised by one).", 25),
    ), emptyList()),
    spec("set_respawn", "Set your respawn point: walks to the nearest bed, right-clicks it and reports the server's answer (\"New respawn position set!\"). Do this first, right after connecting, so that death does not put you back in a hole. Without a bed you respawn at a random place.", emptyList(), emptyList()),
    spec("combat_policy", "Set the standing combat policy: the avatar then fights or flees by itself, at once, taking over from whatever it is doing, until the mobs are dead or gone. You can change it at any time (for example when chat asks for help). Only mobs that can really reach you count: a mob behind a wall is no threat, a creeper needs a route and a line of sight, a skeleton needs a line of sight within bow range. No arguments: show the current policy.", listOf(
        "policy" to enumField("ATTACK_ON_SPOT: attack any mob within distance (default 4), even animals, never players. ATTACK_ENEMIES: attack any hostile mob that is a threat within distance (default 16), chasing it. ATTACK_APPROACHING: fight back only against a hostile threat that comes closer and is within distance (default 5). RUN_AWAY: never fight; run from hostile threats that approach within distance (default 8). DEFAULT: the built-in reflexes.", listOf("ATTACK_ON_SPOT", "ATTACK_ENEMIES", "ATTACK_APPROACHING", "RUN_AWAY", "DEFAULT")),
        "distance" to numberField("N: the distance in nodes, see policy (1 to 40).", 5),
        "retreat_hp" to intField("Fighting policies switch to running at this health or lower (default 6; 0 = never retreat).", 6),
    ), emptyList()),
    spec("cube_bitmap", "The solidity of the cube around you as a compact bitmap: seen from above, every x/z column is one base-62 number (0-9a-zA-Z) whose bits say, from the lowest node up, whether a node can be passed through (0) or not (1). Diameter up to 49. Decode it yourself to plan routes, holes and walls.", listOf(
        "diameter" to intField("Cube edge in nodes, odd, 1 to 49 (an even number is raised by one).", 15),
    ), emptyList()),
    spec("node_at", "Inspect one node.", listOf(
        "x" to intField("Node coordinate, east-west."),
        "y" to intField("Node coordinate, vertical."),
        "z" to intField("Node coordinate, north-south."),
    ), listOf("x", "y", "z")),
    spec("craft", "Craft an item from inventory.", listOf(
        "item" to stringField("Output item name."),
        "times" to intField("Number of recipe batches to craft.", 1),
    ), listOf("item"), job = true),
    spec("open_crafting_table", "Open a placed crafting table.", listOf(
        "x" to intField("Node coordinate, east-west."),
        "y" to intField("Node coordinate, vertical."),
        "z" to intField("Node coordinate, north-south."),
    ), listOf("x", "y", "z")),
    spec("smelt", "Smelt an item in a furnace.", listOf(
        "x" to intField("Furnace node coordinate, east-west."),
        "y" to intField("Furnace node coordinate, vertical."),
        "z" to intField("Furnace node coordinate, north-south."),
        "item" to stringField("Input item name."),
        "fuel" to stringField("Fuel item name."),
        "count" to intField("Number of items to smelt.", 1),
        "timeout" to numberField("Action deadline in seconds.", 180),
    ), listOf("x", "y", "z", "item", "fuel"), job = true),
    spec("mine_to_depth", "Stair-mine down to a target y.", listOf(
        "target_y" to intField("Target vertical node coordinate."),
        "timeout" to numberField("Action deadline in seconds.", 900),
        "torches" to boolField("Place torches while descending.", true),
    ), listOf("target_y"), job = true),
    spec("scan_region", "Dump a structure as text to copy it: a legend of lines `<char> <material id> <orientation>` and the slices from the bottom to the top (rows north to south, columns west to east). Choose the corners so the box holds the house and as little ground as you can, and list ground and plants in ignore to drop them. At most 32 per side and 8000 nodes; the map must be loaded, so stand within a few dozen nodes.", listOf(
        "x1" to intField("First corner, east-west."), "y1" to intField("First corner, vertical."), "z1" to intField("First corner, north-south."),
        "x2" to intField("Opposite corner, east-west."), "y2" to intField("Opposite corner, vertical."), "z2" to intField("Opposite corner, north-south."),
        "ignore" to stringArrayField("Name parts to leave out as air, for example [\"dirt\", \"grass\", \"stone\", \"sand\", \"leaves\", \"flowers\", \"water\"].", "A part of a material id."),
    ), listOf("x1", "y1", "z1", "x2", "y2", "z2")),
    spec("read_signs", "Read nearby signs.", listOf(
        "radius" to intField("Search radius in nodes, 1 to 10.", 10),
    ), emptyList()),
    spec("fill_region", "Fill a box with blocks (walls, roof, floor).", listOf(
        "x1" to intField("First corner, east-west."), "y1" to intField("First corner, vertical."), "z1" to intField("First corner, north-south."),
        "x2" to intField("Opposite corner, east-west."), "y2" to intField("Opposite corner, vertical."), "z2" to intField("Opposite corner, north-south."),
        "mode" to stringField("solid, hollow, walls, floor or roof (existing solid nodes are kept and the rest is filled around them), or replace_type: the whole box, digging away solid nodes of other types first.", "walls"),
        "item" to stringField("Block item; default is the most plentiful carried block."),
        "timeout" to numberField("Action deadline in seconds.", 120),
    ), listOf("x1", "y1", "z1", "x2", "y2", "z2"), job = true),
    spec("goto_tree", "Walk to the ground beside the nearest reachable tree (tries up to 3 trunks) and report the trunk. Only the walking; cut it with chop_tree, which you queue right after (batch). Trees within 70 nodes of (0, 0) are mostly protected: prefer groves further out.", listOf(
        "radius" to intField("Search radius in nodes, 2 to 64.", 40),
        "timeout" to numberField("Deadline in seconds for the walk (5 to 120).", 60),
    ), emptyList(), job = true),
    spec("chop_tree", "Get logs from the tree you stand next to: cut the lowest log of the nearest trunk within radius (the whole tree falls on a server with the falling_trees mod) and pick up the drops, in at most 10 seconds. It does not walk: get next to the tree first (goto_tree, or goto) and queue the two. A trunk that floats above the ground is reached with a column of the cheapest blocks you carry (dirt is enough: dig some first). Leaves are not harvested: dig leaves for saplings and plant them.", listOf(
        "radius" to intField("Search radius in nodes, 2 to 64; the default 6 is for standing next to the tree.", 6),
    ), emptyList(), job = true),
    spec("column_below", "Build a one-wide column under yourself: jump and place a block where your feet were, height times. Uses cheap blocks (cobblestone, dirt, ...) and checks you carry enough, putting them in the hotbar. To get out of a pit, reach something above, or get out of reach of mobs. The column stays: dig it away with dig_region (its cells are in the result) when you no longer need it. Leaves overhead are dug away by the tool itself. Add ladders up its side and it becomes a reusable way up. It refuses a height that would put your head into a ceiling (the top must stay 2 below the lowest solid node above, a closed trapdoor counts; the error gives max_height): build a column, dig away the blocks above, then build the next one.", listOf(
        "height" to intField("How many blocks high, 1 to 32.", 4),
        "item" to stringField("Optional block to use; default the cheapest you have (cobblestone, dirt, ...)."),
    ), emptyList(), job = true),
    spec("build_bridge", "Cross a gap at the level of your feet: sneaks (you cannot fall off), places a block ahead next to the one you stand on, steps onto it, repeats until x,z (x first, then z; at most 32 nodes). Use it when a column from a pit leaves you too far from the surface to jump, or any gap in your way. Stand at the edge first (on a solid block, at the height you want to cross at; area_heightmap shows the gap). Needs enough blocks (cobblestone, dirt, ...; the result says short_by). Stops at anything solid in the route: dig it away first. The bridge stays.", listOf(
        "x" to intField("Target x."),
        "z" to intField("Target z."),
        "item" to stringField("Optional block to use; default the cheapest you have."),
    ), listOf("x", "z"), job = true),
    spec("dig_forward", "Dig a straight 2-high tunnel.", listOf(
        "direction" to enumField("Compass direction: N (+z), S (-z), E (+x), W (-x).", listOf("N", "S", "E", "W"), "N"),
        "length" to intField("How many nodes to dig, 1 to 200.", 16),
        "torch_every" to intField("Hang a torch every this many nodes (0 = none); 10 to 14 is right for tunnels.", 12),
        "timeout" to numberField("Action deadline in seconds.", 300),
    ), listOf("direction"), job = true),
    spec("dig_region", "Dig out a box (room, pit, corridor).", listOf(
        "x1" to intField("First corner, east-west."), "y1" to intField("First corner, vertical."), "z1" to intField("First corner, north-south."),
        "x2" to intField("Opposite corner, east-west."), "y2" to intField("Opposite corner, vertical."), "z2" to intField("Opposite corner, north-south."),
        "mode" to stringField("solid, hollow, walls, floor or roof.", "solid"),
        "timeout" to numberField("Action deadline in seconds.", 180),
    ), listOf("x1", "y1", "z1", "x2", "y2", "z2"), job = true),
    spec("find_flat_patch", "Find flat building spots nearby.", listOf(
        "width" to intField("Patch size east-west, 1 to 16.", 5),
        "depth" to intField("Patch size north-south, 1 to 16.", 5),
        "height" to intField("Free headroom above the floor, 1 to 8.", 2),
        "radius" to intField("Search radius in nodes around the avatar (or x, z), 1 to 32.", 16),
        "x" to intField("Optional search centre, east-west."),
        "y" to intField("Optional level (needs x and z): the patch floor is then at most 2 nodes above or below this y. Omit it to let the floor follow the terrain around you."),
        "z" to intField("Optional search centre, north-south."),
        "limit" to intField("How many patches to return.", 5),
        "max_cost" to intField("Drop patches that would need more changes than this."),
    ), emptyList()),
    spec("defend", "Fight nearby hostile mobs: by punching/weapon, or by your strategies (same names as entities on_threat), repeated until the mobs are gone.", listOf(
        "radius" to numberField("Hostile search radius in nodes.", 8),
        "strategies" to enumArrayField("Optional. Fight by these strategies, tried in order and repeated while a hostile mob is within radius (e.g. [\"hit_if_weapon_then_run\", \"build_wall\", \"run_away\"]); each round performs the first possible one and the result lists every action. Without it the avatar just attacks.", ThreatResponse.STRATEGIES),
        "timeout" to numberField("Action deadline in seconds.", 60),
    ), job = true),
    spec("entities", "List nearby entities.", listOf(
        "radius" to numberField("Observation radius in nodes.", 24),
        "kind" to enumField("Optional kind filter: mob, item, or player.", listOf("mob", "item", "player")),
        "hostile" to boolField("Optional hostile-only filter."),
        "on_threat" to enumArrayField(
            "Strategies to try, in order, if a hostile mob is within trigger_distance; the first one possible now (weapon, blocks, soil, space) is performed and reported in `reaction`. See wiki tools/entities.",
            ThreatResponse.STRATEGIES,
        ),
        "trigger_distance" to numberField("Distance in nodes at which a hostile mob triggers on_threat.", 6),
        "watch_seconds" to numberField("Keep applying on_threat automatically for this many seconds (0 = only now, at most 600).", 0),
    )),
    spec("batch", "Run up to 50 tool steps in a row.", listOf(
        "steps" to stepsField(),
        "stop_on" to stopOnField(),
        "timeout" to numberField("Overall batch deadline in seconds."),
    ), listOf("steps"), job = true),
    spec("interact", "Right-click a node.", listOf(
        "x" to intField("Node coordinate, east-west."),
        "y" to intField("Node coordinate, vertical."),
        "z" to intField("Node coordinate, north-south."),
        "sneak" to boolField("Sneak while interacting.", false),
        "item" to stringField("Optional item to hold while interacting."),
    ), listOf("x", "y", "z")),
    spec("use_item", "Use or hold an item.", listOf(
        "item" to stringField("Item name to use; optional when using the selected slot."),
        "slot" to intField("Optional inventory slot to select before use."),
        "mode" to enumField("Use mode: use, activate, or hold.", listOf("use", "activate", "hold"), "use"),
        "seconds" to numberField("Duration to hold the item, in seconds.", 0),
        "x" to intField("Optional target node x coordinate."),
        "y" to intField("Optional target node y coordinate."),
        "z" to intField("Optional target node z coordinate."),
        "entity" to intField("Optional target entity id."),
    ), listOf("mode")),
    spec("eat", "Eat food.", listOf(
        "item" to stringField("Optional food item name."),
    )),
    spec("drop", "Drop an item.", listOf(
        "item" to stringField("Item name to drop."),
        "count" to intField("Optional item count to drop."),
        "all" to boolField("Drop the full matching stack.", false),
    ), listOf("item")),
    spec("give", "Give an item to a nearby player.", listOf(
        "player" to stringField("Nearby player's name."),
        "item" to stringField("Item name to give."),
        "count" to intField("Optional item count."),
        "timeout" to numberField("Pickup deadline in seconds.", 60),
    ), listOf("player", "item"), job = true),
    spec("select_slot", "Select a hotbar slot.", listOf(
        "slot" to intField("0-based inventory slot index."),
    ), listOf("slot")),
    spec("respawn", "Respawn after death.", emptyList()),
    spec("recover_items", "Collect items dropped where you died.", listOf(
        "timeout" to numberField("Action deadline in seconds.", 60),
    ), job = true),
    spec("move_item", "Move items between slots or containers.", listOf(
        "from" to slotField("Source inventory list and 0-based index."),
        "to" to slotField("Destination inventory list and 0-based index."),
        "count" to intField("Optional number of items to move."),
        "container" to objectOrPositionField("Optional container position [x, y, z]."),
    ), listOf("from", "to")),
    spec("container", "List, sort, organize or move items in one or several chests.", listOf(
        "x" to intField("One container: node coordinate, east-west. Omit x, y, z to cover several containers."),
        "y" to intField("One container: node coordinate, vertical."),
        "z" to intField("One container: node coordinate, north-south."),
        "action" to enumField("list, sort (merge partial stacks and pack to the front), organize (several chests: gather each item type into one chest, then sort), take, put or close. Without x, y, z only list, sort and organize.", listOf("list", "sort", "organize", "take", "put", "close")),
        "item" to stringField("Item name for take or put."),
        "count" to intField("Optional item count for take or put."),
        "positions" to positionsField("Several containers by [x, y, z] position; omit to use every chest within radius.", 1, 12),
        "radius" to numberField("Without x, y, z or positions: containers within this many nodes of you, nearest first, at most 12.", 8),
    ), listOf("action")),
    spec("equip_armor", "Wear armor.", listOf(
        "item" to stringField("Optional armor item name."),
        "unequip" to boolField("Remove equipped armor instead of equipping.", false),
    )),
    spec("recipes", "Look up recipes.", listOf(
        "output" to stringField("Optional output item name."),
        "ingredient" to stringField("Optional ingredient item name."),
        "craftable" to boolField("Only return recipes craftable now.", false),
    )),
    spec("describe", "Describe an item or node.", listOf(
        "item" to stringField("Item or node name."),
        "node" to stringField("Node name; use instead of item."),
    )),
    spec("use_entity", "Right-click an animal or object with an item: shear a sheep (shears), feed an animal (wheat, carrot, seeds) to breed it, milk a cow (bucket). Walks up to it.", listOf(
        "entity" to intField("Target entity id; use this or name."),
        "name" to stringField("Target entity name; use this or entity."),
        "item" to stringField("Optional item to hold, for example mcl_tools:shears or mcl_farming:wheat_item."),
    )),
    spec("attack", "Attack a nearby entity.", listOf(
        "entity" to intField("Target entity id; use this or name."),
        "name" to stringField("Target entity name; use this or entity."),
        "hits" to intField("Maximum number of hits.", 20),
        "until" to enumField("Stop condition: dead or gone.", listOf("dead", "gone")),
        "timeout" to numberField("Action deadline in seconds.", 30),
        "retreat_hp" to intField("Retreat when health falls below this value.", 6),
    ), job = true),
    spec("shoot", "Fire a ranged weapon.", listOf(
        "entity" to intField("Target entity id; use this or x, y, z."),
        "x" to intField("Target node coordinate, east-west."),
        "y" to intField("Target node coordinate, vertical."),
        "z" to intField("Target node coordinate, north-south."),
        "weapon" to stringField("Optional weapon item name."),
        "charge" to numberField("Bow charge between 0 and 1.", 1),
    ), listOf("charge")),
    spec("look", "Set yaw and pitch.", listOf(
        "yaw" to numberField("Yaw angle in degrees."),
        "pitch" to numberField("Pitch angle in degrees."),
    ), listOf("yaw", "pitch")),
    spec("hold_keys", "Hold control keys briefly.", listOf(
        "keys" to stringArrayField("Keys: forward, back, left, right, jump, sneak, sprint, dig, place, zoom."),
        "seconds" to numberField("Duration in seconds; at most 10."),
    ), listOf("keys", "seconds")),
    spec("stop", "Cancel the current movement.", emptyList()),
    spec("map", "ASCII top-view map around you.", listOf(
        "y" to intField("Optional vertical node coordinate; defaults to feet level."),
        "radius" to intField("Slice radius in nodes, at most 24.", 12),
        "view" to enumField("Slice orientation: top, slice_x, or slice_z.", listOf("top", "slice_x", "slice_z"), "top"),
    )),
    spec("look_around", "Summary of nearby nodes and entities.", listOf(
        "radius" to intField("Observation radius in nodes.", 16),
    )),
    spec("path_check", "Check if a target is reachable.", listOf(
        "x" to intField("Target node coordinate, east-west."),
        "y" to intField("Target node coordinate, vertical."),
        "z" to intField("Target node coordinate, north-south."),
    ), listOf("x", "y", "z")),
    spec("job_status", "Poll or list long-running jobs.", listOf(
        "id" to stringField("Optional job id; omit to list recent jobs."),
        "wait" to numberField("Maximum seconds to wait for a selected job.", 0),
    )),
    spec("job_cancel", "Cancel a running job.", listOf(
        "id" to stringField("Job id; omit to cancel the current running job."),
    )),
    spec("notes", "Keep short notes between sessions. append: save one line (at most 200 characters) such as where your shelter, trees or ore are, what worked or failed. tail: read the last notes (default 15). Your notes are kept per player name without the account number.", listOf(
        "action" to enumField("append or tail.", listOf("append", "tail")),
        "text" to stringField("For append: the single-line note, at most 200 characters."),
        "count" to intField("For tail: how many of the last notes, 1 to 200.", 15),
    ), listOf("action")),
    spec("wiki", "Read guide pages (topics, blueprints/<id>, tools/<tool>); no pages lists them.", listOf(
        "pages" to stringArrayField("Page ids to read, up to 12, for example [\"shelter\", \"blueprints/house-roofed-5x5\", \"tools/fill_region\"]; omit to list.", "A page id."),
        "filter" to stringField("For the recipe lists mineclonia/recipes/all and mineclonia/recipes/craftable: only item ids containing this text."),
        "limit" to intField("Most recipe lines to return from those lists, 1 to 300.", 60),
    )),
    spec("blueprint", "List building plans, or get one by id.", listOf(
        "id" to stringField("Blueprint id from the list; omit to list blueprints."),
    )),
)

internal val TOOL_SPEC_BY_NAME: Map<String, ToolSpec> = TOOL_SPECS.associateBy(ToolSpec::name)

internal val SERVER_INSTRUCTIONS = """
You control one avatar in a Luanti game. Coordinates are node positions (x east, y up, z north), integers.
Tools return { ok, reason, detail, state }. ok=false is normal gameplay feedback, not a crash: read `detail`,
adapt, retry differently. isError=true means the call was refused (not connected, dead, bad arguments).
Long actions (goto, mine_to_depth, defend, ...) may return a job id: poll with job_status or cancel with job_cancel.
Only one movement action runs at a time. Check `status` after surprises; check `entities` before fights.
Do not issue slash commands unless the task explicitly allows it.
""".trimIndent()

private fun spec(
    name: String,
    action: String,
    fields: List<Pair<String, JsonObject>>,
    required: List<String> = emptyList(),
    job: Boolean = false,
): ToolSpec {
    val allFields = fields.toMutableList()
    if (job) {
        allFields += "wait" to numberField("Seconds this call may block; default is timeout + 5 for compatibility tools, otherwise 60.")
        allFields += "async" to boolField("Return a job id immediately instead of waiting.", false)
    }
    val needed = when {
        name == "look_at" -> emptyList()
        name == "describe" -> emptyList()
        name == "attack" -> emptyList()
        name == "shoot" -> emptyList()
        else -> required
    }
    // The full description, argument notes and failure advice live in the wiki page META-INF/wiki/mcp/luanti/tools/<name>.md.
    return ToolSpec(
        name = name,
        description = "$action (wiki tools/$name)",
        properties = buildJsonObject { allFields.forEach { (key, value) -> put(key, value) } },
        required = needed,
        compatibility = name in COMPATIBILITY_TOOLS,
    )
}

private fun stringField(description: String, default: String? = null): JsonObject =
    field("string", description, default?.let(::JsonPrimitive))

private fun intField(description: String, default: Int? = null): JsonObject =
    field("integer", description, default?.let(::JsonPrimitive))

private fun numberField(description: String, default: Number? = null): JsonObject =
    field("number", description, default?.let { JsonPrimitive(it.toDouble()) })

private fun boolField(description: String, default: Boolean? = null): JsonObject =
    field("boolean", description, default?.let(::JsonPrimitive))

private fun enumField(description: String, values: List<String>, default: String? = null): JsonObject = buildJsonObject {
    put("type", "string")
    put("description", description)
    put("enum", kotlinx.serialization.json.JsonArray(values.map(::JsonPrimitive)))
    if (default != null) put("default", default)
}

private fun stringArrayField(description: String, itemDescription: String = "A key to hold."): JsonObject = buildJsonObject {
    put("type", "array")
    put("description", description)
    put("items", field("string", itemDescription))
}

private fun enumArrayField(description: String, values: List<String>): JsonObject = buildJsonObject {
    put("type", "array")
    put("description", description)
    put("items", enumField("One strategy.", values))
}

private fun positionsField(description: String, minimum: Int, maximum: Int): JsonObject = buildJsonObject {
    put("type", "array")
    put("description", description)
    put("minItems", minimum)
    put("maxItems", maximum)
    put("items", buildJsonObject {
        put("type", "array")
        put("minItems", 3)
        put("maxItems", 3)
        put("items", buildJsonObject {
            put("type", "integer")
            put("description", "Node coordinate.")
        })
    })
}

private fun slotField(description: String): JsonObject = buildJsonObject {
    put("type", "object")
    put("description", description)
    put("properties", buildJsonObject {
        put("list", field("string", "Inventory list name."))
        put("index", field("integer", "0-based slot index."))
    })
    put("required", kotlinx.serialization.json.JsonArray(listOf(JsonPrimitive("list"), JsonPrimitive("index"))))
}

private fun objectOrPositionField(description: String): JsonObject = buildJsonObject {
    put("description", description)
    put("oneOf", kotlinx.serialization.json.JsonArray(listOf(
        buildJsonObject {
            put("type", "array")
            put("minItems", 3)
            put("maxItems", 3)
            put("items", buildJsonObject { put("type", "integer") })
        },
        buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("x", field("integer", "Node x coordinate."))
                put("y", field("integer", "Node y coordinate."))
                put("z", field("integer", "Node z coordinate."))
            })
            put("required", kotlinx.serialization.json.JsonArray(listOf("x", "y", "z").map(::JsonPrimitive)))
        },
    )))
}

private fun stepsField(): JsonObject = buildJsonObject {
    put("type", "array")
    put("description", "At most 50 {tool, args} steps, in execution order.")
    put("maxItems", 50)
    put("items", buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            put("tool", buildJsonObject {
                put("type", "string")
                put("enum", kotlinx.serialization.json.JsonArray(
                    listOf("dig", "place", "goto", "interact", "select_slot", "move_item", "craft", "wait").map(::JsonPrimitive),
                ))
            })
            put("args", buildJsonObject { put("type", "object") })
        })
        put("required", kotlinx.serialization.json.JsonArray(listOf("tool", "args").map(::JsonPrimitive)))
    })
}

private fun stopOnField(): JsonObject = buildJsonObject {
    put("type", "object")
    put("description", "Stop conditions. failure defaults to true; unsupported predicates are reported as ignored.")
    put("properties", buildJsonObject {
        put("failure", boolField("Stop when a step returns ok=false.", true))
        put("hp_below", intField("Stop if health drops below this value.", 8))
        put("hostile_within", numberField("Stop if a hostile is this many nodes away.", 6))
        put("hazard", boolField("Stop when a hazard is detected.", true))
    })
}

private fun field(type: String, description: String, default: JsonElement? = null): JsonObject = buildJsonObject {
    put("type", type)
    put("description", description)
    if (default != null) put("default", default)
}
