package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.game.Disposition
import ch.zizka.luanti.avatar.protocol.defs.InvList
import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.MapView
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.LinkState

/** Read-only queries: nothing here sends a packet or moves the avatar. */
class Observation(private val live: Live) {
    /**
     * Texts written on signs and similar labels near the avatar. A node counts as a label when it is a sign node or carries
     * a `text` field in its metadata; the text comes from the metadata the server sent with the map block.
     */
    /** Mineclonia stores sign text as a serialized Lua table of code points, `return {72,105,...}`: turn it back into text. */
    private fun decodeText(raw: String): String {
        val body = raw.trim()
        if (!body.startsWith("return {") || !body.endsWith("}")) return raw
        return Regex("\\d+").findAll(body.substring(7)).map { it.value.toInt() }
            .filter { it in 0..0x10FFFF }.joinToString("") { String(Character.toChars(it)) }
    }

    /**
     * Dumps the cuboid between [a] and [b] as text, so a structure can be copied. Every distinct (material, orientation) pair
     * gets one character; the legend lines read `<char> <material id> <orientation>` (orientation is the node's param2).
     * Slices go from the lowest y to the highest; within a slice the first row is the northernmost z (+z) and the first
     * column the westernmost x. Nodes whose name contains one of [ignore] (ground, grass, ...) are written as air.
     */
    fun scanRegion(a: NodePos, b: NodePos, ignore: List<String>): Outcome {
        val x0 = minOf(a.x, b.x); val x1 = maxOf(a.x, b.x)
        val y0 = minOf(a.y, b.y); val y1 = maxOf(a.y, b.y)
        val z0 = minOf(a.z, b.z); val z1 = maxOf(a.z, b.z)
        val sx = x1 - x0 + 1; val sy = y1 - y0 + 1; val sz = z1 - z0 + 1
        if (sx > MAX_SCAN_SIDE || sy > MAX_SCAN_SIDE || sz > MAX_SCAN_SIDE || sx * sy * sz > MAX_SCAN_VOLUME) {
            return Outcome.fail(FailureReason.INVALID_ARGUMENT, "the region is ${sx}x${sy}x$sz; at most $MAX_SCAN_SIDE per side and $MAX_SCAN_VOLUME nodes: scan it in parts")
        }
        val chars = LinkedHashMap<Pair<String, Int>, Char>()
        val pool = (('A'..'Z') + ('a'..'z') + ('0'..'9') + "#%&*+=@$^".toList()).toMutableList()
        var unknown = 0
        val slices = ArrayList<Map<String, Any?>>()
        for (y in y0..y1) {
            val rows = ArrayList<String>()
            for (z in z1 downTo z0) {
                val row = StringBuilder()
                for (x in x0..x1) {
                    val node = live.session.map.node(NodePos(x, y, z))
                    if (node == null) { row.append('?'); unknown++; continue }
                    val def = live.data.nodes[node.content]
                    val name = def?.name ?: "unknown"
                    if (name == "air" || ignore.any { it.isNotBlank() && name.contains(it) }) { row.append('.'); continue }
                    row.append(chars.getOrPut(name to orientation(def?.paramType2 ?: 0, node.param2)) { if (pool.isEmpty()) '!' else pool.removeAt(0) })
                }
                rows += row.toString()
            }
            if (rows.any { r -> r.any { it != '.' } }) slices += mapOf("y" to y, "rows" to rows)
        }
        val legend = listOf(". air (or ignored)") + (if (unknown > 0) listOf("? not loaded yet (walk closer)") else emptyList()) +
            chars.map { (k, c) -> "$c ${k.first} ${k.second}" }
        return Outcome.done(
            mapOf(
                "region" to mapOf("from" to listOf(x0, y0, z0), "to" to listOf(x1, y1, z1), "size" to listOf(sx, sy, sz)),
                "layout" to "slices go from the lowest y up; in a slice the first row is the northernmost z=$z1 and the last row z=$z0; columns run west x=$x0 to east x=$x1",
                "legend" to legend,
                "slices" to slices,
                "empty_slices_skipped" to (sy - slices.size),
                "not_loaded" to unknown,
            ),
        )
    }

    /** The facing part of param2: only for node kinds where it is a direction (colour, leaf and liquid bits are dropped). */
    private fun orientation(paramType2: Int, param2: Int): Int = when (paramType2) {
        3, 6 -> param2          // facedir, degrotate
        9, 12 -> param2 and 0x1f // colored facedir, colored degrotate
        4 -> param2             // wallmounted
        10 -> param2 and 7      // colored wallmounted
        13, 14 -> param2 and 3  // 4dir, colored 4dir
        else -> 0
    }

    fun readSigns(radius: Int): Outcome {
        if (radius !in 1..MAX_SIGN_RADIUS) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "radius must be 1 to $MAX_SIGN_RADIUS")
        val me = live.body.state.position
        val found = live.session.nodeMeta.entries.mapNotNull { (pos, meta) ->
            val name = live.nodeName(pos) ?: return@mapNotNull null
            // Mineclonia keeps a sign's text in "utext" (unicode), older code in "text"; "infotext" is the hover text of other nodes.
            val text = listOf("utext", "text").firstNotNullOfOrNull { k -> meta.fields[k]?.takeIf { it.isNotBlank() } }
            val isSign = name.contains("sign")
            if (!isSign && text == null) return@mapNotNull null
            val distance = live.dist(me, ch.zizka.luanti.avatar.world.geometry.Vec3d(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble()))
            if (distance > radius) return@mapNotNull null
            distance to mapOf("position" to cell(pos), "node" to name, "text" to decodeText(text ?: ""), "distance" to round1(distance))
        }.sortedBy { it.first }.map { it.second }
        return Outcome.done(mapOf("radius" to radius, "count" to found.size, "signs" to found, "position" to cell(live.feetCell()), "nodes_with_metadata_known" to live.session.nodeMeta.size))
    }

    private val data get() = live.data

    private fun solidAt(p: NodePos): Boolean =
        live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { it.walkable && !it.isLiquid } ?: false

    /** Non-null when solid walls at least 2 high stand on all four sides of the feet: a jump cannot clear them. */
    private fun pitDiagnosis(pos: NodePos): Map<String, Any?>? {
        val walls = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).map { (dx, dz) -> (0..7).takeWhile { solidAt(pos.offset(dx, it, dz)) }.size }
        val low = walls.min()
        if (low < 2) return null
        return mapOf(
            "wall_heights_e_w_s_n" to walls,
            "hint" to "you are in a pit: walls at least $low high on all four sides. Do not wait. Dig the shaft above you in ONE dig_region call (from 2 above your feet up as far as you reach, about 4 nodes; shovel for dirt, pickaxe for stone), then column_below height=4 lifts you into it; repeat until sky. Never dig single nodes and jump one by one. Or stairs up the lowest wall, or ladders. See wiki situations.",
        )
    }

    /**
     * Non-null in a dark spot away from the sun: the light at the feet (the node's day bank is the sun, the night bank holds torches too), with the
     * reminder to torch it and to carry stone. Monsters spawn at light 7 and below.
     */
    @Volatile private var lastDarkHint = 0L
    private val DARK_HINT_INTERVAL_MILLIS = 120_000L

    private fun darkness(pos: NodePos): Map<String, Any?>? {
        val raw = live.session.map.node(pos) ?: return null
        val sun = raw.param1 and 0x0F
        val artificial = (raw.param1 ushr 4) and 0x0F
        if (sun > 3 || artificial > 7) return null
        val stone = live.regions.blockCount().filterKeys { it.endsWith(":cobble") || it.endsWith(":stone") || it.endsWith("cobbled_deepslate") }.values.sum()
        val now = System.currentTimeMillis()
        val explain = now - lastDarkHint > DARK_HINT_INTERVAL_MILLIS
        if (explain) lastDarkHint = now
        if (!explain) return mapOf("dark" to true, "torch_light" to artificial)
        return buildMap {
            put("dark", true)
            put("torch_light", artificial)
            put("hint", "dark spot (monsters spawn here): place a torch now and then one every 10 to 14 blocks, on the right wall when looking away from the entrance; " +
                "the torches on your left lead back out. Wiki lighting.")
            if (stone < 64) put("stone_hint", "you carry $stone stone; underground carry a stack (64) for columns and build_bridge")
        }
    }

    fun status(): Outcome {
        val a = data.avatar
        val s = live.body.state
        val pos = live.feetCell()
        val below = live.nodeName(pos.offset(0, -1, 0))
        val entities = live.session.entities.all().filter { it.id != live.session.entities.selfId && !it.isItem }
        val near = entities.map { it to live.dist(it.position, s.position) }.filter { it.second <= 32 }
        val hostile = near.filter { live.profile.disposition(it.first) == Disposition.HOSTILE }
            .sortedBy { it.second }.take(10)
            .map { mapOf("id" to it.first.id, "name" to it.first.name, "distance" to round1(it.second)) }
        val players = near.filter { it.first.isPlayer }.sortedBy { it.second }
            .map { mapOf("name" to it.first.name, "distance" to round1(it.second)) }
        val t = a.timeOfDay
        val pit = pitDiagnosis(pos)
        return Outcome.done(
            (if (pit == null) emptyMap() else mapOf("pit" to pit)) + (darkness(pos)?.let { mapOf("light" to it) } ?: emptyMap()) + mapOf(
                "link" to a.link.name,
                "connected" to (a.link == LinkState.IN_GAME || a.link == LinkState.DEAD),
                "position" to cell(pos),
                "exact_position" to listOf(round2(s.position.x), round2(s.position.y), round2(s.position.z)),
                "hp" to a.hp,
                "breath" to a.breath,
                "dead" to (a.link == LinkState.DEAD || a.hp <= 0),
                "standing_on" to below,
                "blocks_loaded" to live.session.map.blockCount,
                "lowest_y_known" to live.session.map.lowestLoadedY(),
                "hostiles_nearby" to hostile,
                "hud_texts" to live.hudTexts(),
                "reflex_log" to live.reflexes.recent(),
                "combat_policy" to live.reflexes.policy.describe(),
                "help_requests" to helpRequests(pos),
                "buried" to live.reflexes.buried(),
                "traffic" to (live.session.traffic.summary() + ("send_interval_seconds" to data.sendInterval)),
                "players_nearby" to players,
                "time_of_day" to t,
                "time_of_day_fraction" to round2(t / 24000.0),
                "day_phase" to dayPhase(t),
                "privileges" to data.privileges.sorted(),
                "connected_for_seconds" to ((System.currentTimeMillis() - live.connectedAtMillis) / 1000),
                "velocity" to listOf(round2(s.velocity.x), round2(s.velocity.y), round2(s.velocity.z)),
                "on_ground" to s.onGround,
                "yaw" to round1(live.body.yawDegrees),
                "pitch" to round1(live.body.pitchDegrees),
                "selected_slot" to a.selectedSlot,
                "hotbar_size" to data.hotbarSize,
                "open_form" to data.openForm,
            ),
        )
    }

    fun inventory(): Outcome {
        val inv = data.inventory
        val main = inv["main"]
        val items = main?.slots?.mapIndexedNotNull { i, s -> s?.let { stackJson(i, it) } }.orEmpty()
        val armor = inv["armor"]?.slots.orEmpty()
        fun armorAt(slot: ch.zizka.luanti.avatar.game.ArmorSlot) = armor.getOrNull(live.profile.armorIndex(slot))?.toString()
        return Outcome.done(
            mapOf(
                "items" to items,
                "wield_index" to data.avatar.selectedSlot,
                "hotbar_size" to data.hotbarSize,
                "armor" to mapOf(
                    "head" to armorAt(ch.zizka.luanti.avatar.game.ArmorSlot.HEAD),
                    "torso" to armorAt(ch.zizka.luanti.avatar.game.ArmorSlot.TORSO),
                    "legs" to armorAt(ch.zizka.luanti.avatar.game.ArmorSlot.LEGS),
                    "feet" to armorAt(ch.zizka.luanti.avatar.game.ArmorSlot.FEET),
                ),
                "offhand" to inv["offhand"]?.slots?.firstOrNull()?.toString(),
                "lists" to inv.lists.mapValues { (_, l) -> l.slots.count { it != null } to l.slots.size }
                    .filter { it.value.first > 0 }.mapValues { mapOf("used" to it.value.first, "size" to it.value.second) },
            ),
        )
    }

    private fun stackJson(slot: Int, s: ItemStack): Map<String, Any?> = buildMap {
        put("slot", slot)
        put("name", s.name)
        put("count", s.count)
        if (s.wear > 0) put("wear", s.wear)
        if (s.meta.isNotEmpty()) put("meta", true)
    }

    fun entities(radius: Double): Outcome {
        val self = live.session.entities.selfId
        val me = live.body.state.position
        val list = live.session.entities.all().filter { it.id != self && it.attachedTo == null }
            .map { it to live.dist(it.position, me) }.filter { it.second <= radius }.sortedBy { it.second }.take(40)
        return Outcome.done(
            mapOf(
                "count" to list.size,
                "entities" to list.map { (e, d) ->
                    val disp = live.profile.disposition(e)
                    buildMap<String, Any?> {
                        put("id", e.id)
                        put("name", e.name)
                        put("kind", if (e.isPlayer) "player" else if (e.isItem) "item" else "mob")
                        put("hp", if (e.isPlayer || e.hp > 0) e.hp else null)
                        put("is_player", e.isPlayer)
                        put("position", listOf(round1(e.position.x), round1(e.position.y), round1(e.position.z)))
                        put("distance", round1(d))
                        put("hostile", disp == Disposition.HOSTILE)
                        put("disposition", disp.name.lowercase())
                        if (e.isItem) ItemStack.parse(e.itemString).let { put("item", it.name); put("item_count", it.count) }
                        if (e.velocity != Vec3d.ZERO) put("velocity", listOf(round1(e.velocity.x), round1(e.velocity.y), round1(e.velocity.z)))
                    }
                },
            ),
        )
    }

    /**
     * The nodes around the avatar as a bitmap: a cube of [diameter] (odd, at most 49) nodes centred on the feet cell, seen from above.
     * Each x/z column is one number (bit 0 = lowest node) in base 62; a 1 bit is a node that cannot be passed through.
     */
    fun cubeBitmap(diameter: Int): Outcome {
        val n = (if (diameter % 2 == 0) diameter + 1 else diameter).coerceIn(1, CubeBitmap.MAX_DIAMETER)
        val r = n / 2
        val me = live.feetCell()
        val width = CubeBitmap.cellWidth(n)
        var unknown = 0
        val rows = ArrayList<String>()
        for (dz in -r..r) {
            val row = StringBuilder()
            for (dx in -r..r) {
                val bits = BooleanArray(n) { i ->
                    val node = live.session.map.node(NodePos(me.x + dx, me.y - r + i, me.z + dz))
                    if (node == null) { unknown++; true } else data.nodes[node.content].let { it != null && it.walkable && !it.isLiquid }
                }
                row.append(CubeBitmap.encodeColumn(bits, width))
            }
            rows += row.toString()
        }
        return Outcome.done(
            mapOf(
                "diameter" to n,
                "cell_width" to width,
                "x_min" to me.x - r,
                "z_min" to me.z - r,
                "y_min" to me.y - r,
                "centre" to cell(me),
                "rows" to rows,
                "unknown_fraction" to round2(unknown.toDouble() / (n.toDouble() * n * n)),
                "legend" to "rows[i] is z = z_min + i; in it, cell j (cell_width characters of 0-9a-zA-Z, base 62) is x = x_min + j. The number of a cell has bit k = 1 when the node at y = y_min + k cannot be passed through (solid, a closed door, a fence); 0 for air, water, plants and the like. Bit 0 is the lowest node. Unloaded nodes count as 1 (see unknown_fraction). Your feet are at the centre, y_min + (diameter - 1) / 2.",
            ),
        )
    }

    /**
     * The ground around the avatar seen from above: a square of [diameter] (odd, at most 99) columns centred on the feet, one character per column
     * (see [HeightMap]) for the height of the topmost solid node relative to the node the avatar stands in.
     */
    fun areaHeightmap(diameter: Int): Outcome {
        val n = (if (diameter % 2 == 0) diameter + 1 else diameter).coerceIn(1, HeightMap.MAX_DIAMETER)
        val r = n / 2
        val me = live.feetCell()
        var unknown = 0
        val rows = ArrayList<String>()
        for (dz in -r..r) {
            val row = StringBuilder()
            for (dx in -r..r) {
                var ch = HeightMap.UNKNOWN
                var y = me.y + HeightMap.MAX_DELTA
                while (y >= me.y - HeightMap.MAX_DELTA - 1) {
                    val node = live.session.map.node(NodePos(me.x + dx, y, me.z + dz))
                    if (node == null) break
                    if (data.nodes[node.content].let { it != null && it.walkable && !it.isLiquid }) { ch = HeightMap.char(y + 1 - me.y); break }
                    y--
                }
                if (ch == HeightMap.UNKNOWN) unknown++
                row.append(ch)
            }
            rows += row.toString()
        }
        return Outcome.done(
            mapOf(
                "diameter" to n,
                "x_min" to me.x - r,
                "z_min" to me.z - r,
                "centre" to cell(me),
                "standing_y" to me.y,
                "rows" to rows,
                "unknown_fraction" to round2(unknown.toDouble() / (n.toDouble() * n)),
                "legend" to "rows[i] is z = z_min + i; character j of it is x = x_min + j. Each character is the height of the topmost solid node of that column, as the level you would stand on, relative to your own level (standing_y): 0 = same, A..Z = 1..26 higher, a..z = 1..26 lower (clamped), ? = not loaded or no ground within 26 nodes. Trees and roofs count as ground, water does not (its floor is shown). The centre character is 0 when you stand on the ground.",
            ),
        )
    }

    fun nodeAt(pos: NodePos): Outcome {
        val raw = live.session.map.node(pos)
            ?: return Outcome.done(mapOf("loaded" to false, "name" to null, "detail" to "that position is in a block the server has not sent yet; it is unknown, not air"))
        val def = data.nodes[raw.content]
        val meta = live.session.nodeMeta[pos]
        return Outcome.done(
            buildMap {
                put("loaded", true)
                put("name", def?.name ?: "unknown:${raw.content}")
                put("walkable", def?.walkable ?: true)
                put("diggable", def?.diggable ?: false)
                put("damage_per_second", def?.damagePerSecond ?: 0)
                put("param2", raw.param2)
                put("light", raw.param1 and 0x0F)
                put("groups", def?.groups.orEmpty())
                put("metadata", meta?.fields.orEmpty())
                put("inventory", meta?.inventory?.lists?.mapValues { (_, l) -> l.slots.mapNotNull { it?.toString() } }.orEmpty())
            },
        )
    }

    fun findBlocks(name: String, radius: Int, limit: Int): Outcome {
        val ids = idsFor(name)
        if (ids.isEmpty()) return Outcome.done(mapOf("name" to name, "count" to 0, "positions" to emptyList<Any>(), "detail" to "no node is called '$name' in this game"))
        val r = live.session.map.find(ids, live.feetCell(), radius.coerceIn(1, 96), limit.coerceIn(1, 200))
        return Outcome.done(
            mapOf(
                "name" to name,
                "count" to r.positions.size,
                "total_found" to r.total,
                "positions" to r.positions.map { cell(it) },
                "unknown_fraction" to round2(r.unknownFraction),
            ),
        )
    }

    /** Content ids matching an exact node name, `group:<g>`, or a name suffix such as `:stone`. */
    fun idsFor(name: String): Set<Int> {
        val nodes = data.nodes
        if (name.startsWith("group:")) {
            val g = name.removePrefix("group:")
            return nodes.all.filter { it.group(g) > 0 }.map { it.id }.toSet()
        }
        nodes.byName(name)?.let { return setOf(it.id) }
        return nodes.all.filter { it.name.endsWith(":$name") }.map { it.id }.toSet()
    }

    fun map(yArg: Int?, radius: Int, view: MapView): Outcome {
        val c = live.feetCell()
        val r = radius.coerceIn(1, 24)
        val y = yArg ?: c.y
        val legend = LinkedHashMap<Char, String>()
        val names = HashMap<String, Char>()
        val symbols = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        var next = 0
        fun symbolFor(def: NodeDef?): Char {
            if (def == null) return '?'
            if (def.isAir) return '.'
            if (def.name.contains("lava")) return 'L'
            if (def.isLiquid) return '~'
            val key = def.name
            return names.getOrPut(key) {
                (if (def.walkable) symbols.getOrElse(next++) { '#' } else symbols.getOrElse(next++) { '*' }).also { legend[it] = key }
            }
        }
        val mobs = live.session.entities.all().filter { !it.isItem && it.id != live.session.entities.selfId }
            .associateBy { Triple(Math.round(it.position.x).toInt(), Math.round(it.position.y).toInt(), Math.round(it.position.z).toInt()) }
        val rows = ArrayList<String>()
        when (view) {
            MapView.TOP, MapView.SLICE_X, MapView.SLICE_Z -> for (v in r downTo -r) {
                val sb = StringBuilder()
                for (u in -r..r) {
                    val p = when (view) {
                        MapView.TOP -> NodePos(c.x + u, y, c.z + v)
                        MapView.SLICE_X -> NodePos(c.x, c.y + v, c.z + u)
                        MapView.SLICE_Z -> NodePos(c.x + u, c.y + v, c.z)
                    }
                    val isMe = (p.x == c.x && p.y == c.y && p.z == c.z) || (p.x == c.x && p.y == c.y + 1 && p.z == c.z)
                    val raw = live.session.map.node(p)
                    sb.append(
                        when {
                            isMe -> '@'
                            mobs.containsKey(Triple(p.x, p.y, p.z)) -> 'M'
                            raw == null -> '?'
                            else -> symbolFor(data.nodes[raw.content])
                        },
                    )
                }
                rows += sb.toString()
            }
        }
        return Outcome.done(
            mapOf(
                "view" to view.name.lowercase(),
                "center" to cell(c),
                "y" to y,
                "radius" to r,
                "rows" to rows,
                "legend" to (mapOf('.' to "air", '~' to "water", 'L' to "lava", '?' to "unknown", '@' to "you", 'M' to "mob") + legend)
                    .mapKeys { it.key.toString() },
                "orientation" to if (view == MapView.TOP) "north (+z) at the top, east (+x) to the right" else "up is +y",
            ),
        )
    }

    fun lookAround(radius: Int): Outcome {
        val c = live.feetCell()
        val r = radius.coerceIn(4, 48)
        val nodes = data.nodes
        val categories = linkedMapOf(
            "ore" to nodes.all.filter { it.name.contains("_with_") || it.name.endsWith("_ore") || it.name.contains("ancient_debris") }.map { it.id }.toSet(),
            "water" to nodes.all.filter { it.isLiquid && !it.name.contains("lava") }.map { it.id }.toSet(),
            "lava" to nodes.all.filter { it.name.contains("lava") }.map { it.id }.toSet(),
            "tree" to nodes.all.filter { it.group("tree") > 0 }.map { it.id }.toSet(),
            "container" to nodes.all.filter { live.profile.isContainer(it.name) || live.profile.isCraftingTable(it.name) }.map { it.id }.toSet(),
        )
        val out = linkedMapOf<String, Any?>()
        for ((cat, ids) in categories) {
            val res = live.session.map.find(ids, c, r, 500)
            out[cat] = mapOf(
                "count" to res.total,
                "nearest" to res.positions.take(3).map { p -> mapOf("name" to live.nodeName(p), "position" to cell(p)) },
            )
        }
        val entities = entities(r.toDouble()).data["entities"]
        return Outcome.done(mapOf("radius" to r, "nodes" to out, "entities" to entities, "light" to (live.session.map.node(c)?.param1?.and(0x0F))))
    }

    /**
     * Calls for help other players chatted in the last two minutes ("Help!", "[help]", "[TELEPORT]", "under attack"), with the coordinates they
     * named, the distance to them and the age, newest first: a teammate in trouble should change what the avatar does now.
     */
    private fun helpRequests(pos: NodePos): List<Map<String, Any?>> {
        val me = live.session.config.playerName
        val now = System.currentTimeMillis()
        val coords = Regex("(-?\\d+)[ ,]+(-?\\d+)[ ,]+(-?\\d+)")
        return live.session.chat.since(0, 200).asReversed()
            .filter { it.sender != me && it.sender.isNotEmpty() && now - it.timeMillis < 120_000 && HELP.containsMatchIn(it.text) }
            .take(4).map { line ->
                val c = coords.findAll(line.text).lastOrNull()?.groupValues?.drop(1)?.map { it.toInt() }
                buildMap<String, Any?> {
                    put("from", line.sender)
                    put("text", line.text.take(160))
                    put("age_seconds", (now - line.timeMillis) / 1000)
                    if (c != null) {
                        put("position", c)
                        put("distance", round1(Math.sqrt(((c[0] - pos.x) * (c[0] - pos.x) + (c[1] - pos.y) * (c[1] - pos.y) + (c[2] - pos.z) * (c[2] - pos.z)).toDouble())))
                    }
                }
            }
    }

    fun chatRead(readSeqHolder: LongArray): Outcome {
        val lines = live.session.chat.since(readSeqHolder[0], 100)
        if (lines.isNotEmpty()) readSeqHolder[0] = lines.last().seq
        return Outcome.done(
            mapOf(
                "count" to lines.size,
                "messages" to lines.map { mapOf("sender" to it.sender, "text" to it.text, "kind" to kind(it.type), "ts" to it.timeMillis / 1000) },
            ),
        )
    }

    private fun kind(type: Int) = when (type) { 0 -> "raw"; 1 -> "normal"; 2 -> "announce"; 3 -> "system"; else -> "other" }

    companion object {
        const val MAX_SIGN_RADIUS = 10
        private val HELP = Regex("(?i)\\bhelp\\b|\\[help\\]|\\[teleport\\]|under attack|attacking me|is attacking")
        const val MAX_SCAN_SIDE = 32
        const val MAX_SCAN_VOLUME = 8000
        fun dayPhase(t: Int): String = when {
            t < 4500 || t >= 19500 -> "night"
            t < 6000 -> "dawn"
            t < 18000 -> "day"
            else -> "dusk"
        }

        @Suppress("unused")
        private fun unusedList(l: InvList?) = l
    }
}

internal fun noLive(): Outcome = Outcome.fail(FailureReason.NOT_CONNECTED, "not connected to a Luanti server; call connect first")
