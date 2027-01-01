package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Cuboid primitives: fill a region with blocks, dig one out, and measure how flat a patch of ground is. They carry no
 * game policy (what a shelter or a house is): that is composed by the caller from these calls.
 */
class Regions(private val live: Live) {
    private val data get() = live.data

    private fun def(p: NodePos): NodeDef? = live.session.map.node(p)?.let { data.nodes[it.content] }

    private fun solid(d: NodeDef?) = d != null && d.walkable && !d.isLiquid

    private class Box(a: NodePos, b: NodePos) {
        val x0 = min(a.x, b.x); val x1 = max(a.x, b.x)
        val y0 = min(a.y, b.y); val y1 = max(a.y, b.y)
        val z0 = min(a.z, b.z); val z1 = max(a.z, b.z)
        val volume get() = (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1)
        fun describe() = "${x1 - x0 + 1}x${y1 - y0 + 1}x${z1 - z0 + 1}"
    }

    /** Cells of [box] selected by [mode]: solid (all), hollow (shell), walls (four sides), floor, roof. */
    private fun cells(box: Box, mode: String): List<NodePos> {
        val out = ArrayList<NodePos>()
        for (y in box.y0..box.y1) for (x in box.x0..box.x1) for (z in box.z0..box.z1) {
            val side = x == box.x0 || x == box.x1 || z == box.z0 || z == box.z1
            val keep = when (mode) {
                "solid" -> true
                "walls" -> side
                "hollow" -> side || y == box.y0 || y == box.y1
                "floor" -> y == box.y0
                "roof" -> y == box.y1
                else -> false
            }
            if (keep) out += NodePos(x, y, z)
        }
        return out
    }

    /** Carried full blocks that can be placed, by item name. */
    internal fun blockCount(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (s in data.inventory["main"]?.slots.orEmpty().filterNotNull()) {
            val d = data.nodes.byName(s.name) ?: continue
            val n = s.name
            if (solid(d) && d.collisionBoxes.size == 1 && listOf("stair", "slab", "chest", "furnace", "table").none { n.contains(it) }) out.merge(n, s.count, Int::plus)
        }
        return out
    }

    private fun checkRegion(mode: String, modes: Set<String>, box: Box, maxVolume: Int): Outcome? {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (mode !in modes) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "mode must be one of ${modes.sorted()}")
        if (box.volume > maxVolume) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "region ${box.describe()} has ${box.volume} nodes; the limit is $maxVolume (split it into parts)")
        return null
    }

    private fun nearestFirst(cells: List<NodePos>, descending: Boolean): List<NodePos> {
        val me = live.feetCell()
        return cells.sortedWith(
            compareBy<NodePos> { if (descending) -it.y else it.y }
                .thenBy { hypot((it.x - me.x).toDouble(), (it.z - me.z).toDouble()) },
        )
    }

    /** Places [item] on every non-solid node of the selected cells of the cuboid, bottom layer first. */
    suspend fun fill(a: NodePos, b: NodePos, requestedMode: String, item: String?, timeoutSeconds: Double, progress: Progress): Outcome {
        // `replace_type` fills the whole cuboid and also digs away solid nodes of any other type first; every other mode keeps them.
        val replace = requestedMode.lowercase() == REPLACE_TYPE
        val mode = if (replace) "solid" else requestedMode.lowercase()
        val box = Box(a, b)
        checkRegion(mode, FILL_MODES, box, 600)?.let { return it }
        val deadline = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        val have = blockCount()
        val block = if (item != null) have.keys.firstOrNull { live.inventory.sameItem(it, item) }
        else have.entries.maxByOrNull { it.value }?.key
        if (block == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, if (item != null) "no '$item' blocks in the inventory" else "no placeable blocks in the inventory; dig some first (dig_region, dig_batch)")
        val all = cells(box, mode)
        // Plants and other soft junk in the way are dug out first (placing over them is refused).
        var replaced = 0
        for (p in all) {
            val d = def(p)
            if (d != null && d.name != "air" && !d.walkable && !d.isLiquid && d.diggable) live.interaction.dig(p, 5.0, null, false)
            // replace_type: a solid node of another type than the block is dug away so the block can take its place.
            else if (replace && d != null && solid(d) && d.name != block && d.diggable && live.interaction.dig(p, 15.0, null, true).ok) replaced++
        }
        fun edgeDistance(p: NodePos) = minOf(p.x - box.x0, box.x1 - p.x, p.z - box.z0, box.z1 - p.z)
        val me = live.feetCell()
        val standing = setOf(me, me.offset(0, 1, 0))
        val available = have.getValue(block)
        var placed = 0
        val failures = ArrayList<String>()
        val deferred = ArrayList<NodePos>()
        var stopped: String? = null
        // Bottom layer first and the outer ring of each layer first, so every block has a neighbour to lean on; cells that
        // failed for want of support get further passes once their neighbours stand.
        passes@ for (pass in 1..3) {
            val todo = all.filter { !solid(def(it)) }
                .sortedWith(compareBy<NodePos> { it.y }.thenBy { edgeDistance(it) }.thenBy { hypot((it.x - me.x).toDouble(), (it.z - me.z).toDouble()) })
            if (todo.isEmpty()) break
            val before = placed
            failures.clear()
            deferred.clear()
            for ((i, p) in todo.withIndex()) {
                if (System.nanoTime() > deadline) { stopped = "timeout"; break@passes }
                if (data.avatar.hp <= 0) { stopped = "dead"; break@passes }
                if (placed >= available) { stopped = "out_of_blocks"; break@passes }
                if (p in standing) { deferred += p; continue }
                if (i % 6 == 0) progress.report("placing ${i + 1} of ${todo.size} (pass $pass)")
                val r = live.interaction.place(p, block, null, false, null)
                if (r.ok) placed++ else {
                    failures += "${cell(p)}: ${r.detail}"
                    if (failures.size >= 8 && placed == 0) { stopped = "too_many_failures"; break@passes }
                }
            }
            if (placed == before) break
        }
        val remaining = all.count { !solid(def(it)) }
        return Outcome.done(
            buildMap {
                put("region", "${box.describe()} $mode")
                put("item", block)
                put("cells", all.size)
                put("placed", placed)
                if (replace) put("replaced_other_types", replaced)
                put("remaining", remaining)
                put("blocks_left", live.inventory.count(block))
                if (remaining > 0 && stopped == "out_of_blocks") put("short_by", remaining)
                if (deferred.isNotEmpty()) put("not_placed_because_standing_there", deferred.map { cell(it) })
                if (failures.isNotEmpty()) put("failures", failures.take(8))
                if (stopped != null) put("stopped_reason", stopped)
                put("position", cell(live.feetCell()))
            },
        )
    }

    /** Digs out the selected cells of the cuboid, top layer first, collecting the drops. */
    suspend fun dig(a: NodePos, b: NodePos, mode: String, timeoutSeconds: Double, progress: Progress): Outcome {
        val box = Box(a, b)
        checkRegion(mode, DIG_MODES, box, 600)?.let { return it }
        val deadline = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        val all = cells(box, mode)
        fun diggable(p: NodePos) = def(p).let { it != null && it.name != "air" && it.diggable && !it.isLiquid }
        val todo0 = all.filter { diggable(it) }
        val shortage = live.interaction.handOnlyShortage(todo0.mapNotNull { def(it) })
        if (shortage.isNotEmpty()) {
            val need = shortage.entries.joinToString(", ") { (cls, n) -> "a $cls for $n node${if (n == 1) "" else "s"}" }
            return Outcome.fail(
                FailureReason.NOT_ALLOWED,
                "dig_region does not dig by hand: the region needs $need, and you carry none that works. Craft the tool (wiki crafting, skills/first-stone-pickaxe) or shrink the region to what your tools dig. A 2x1 entrance (feet and head cell of a doorway or the first tunnel step) you may dig by hand: queue the same column twice with `dig_batch` (positions [[x,y,z],[x,y+1,z]]) or two `dig` calls.",
                mapOf("needs_tools" to shortage),
            )
        }
        var dug = 0
        val failures = ArrayList<String>()
        var stopped: String? = null
        val collected = HashMap<String, Int>()
        val deferred = ArrayList<NodePos>()
        var consecutiveFailures = 0
        val todo = nearestFirst(all.filter { diggable(it) }, descending = true)
        for ((i, p) in todo.withIndex()) {
            if (System.nanoTime() > deadline) { stopped = "timeout"; break }
            if (data.avatar.hp <= Batches.LOW_HP) { stopped = "hp_low"; break }
            live.batches.hostileWithin(6.0)?.let { stopped = "hostile_nearby:$it"; break }
            val me = live.feetCell()
            if (p == me || p == me.offset(0, 1, 0) || p == me.offset(0, -1, 0)) { deferred += p; continue }
            val hazard = live.batches.hazardBeside(p)
            if (hazard != null) { failures += "${cell(p)}: beside hazard $hazard"; continue }
            if (i % 6 == 0) progress.report("digging ${i + 1} of ${todo.size}")
            val r = live.interaction.dig(p, 30.0, null, collect = true, requireTool = true)
            if (r.ok) {
                dug++
                (r.data["drops"] as? Map<*, *>)?.forEach { (k, v) -> collected.merge(k as String, (v as? Int) ?: 0, Int::plus) }
            } else {
                failures += "${cell(p)}: ${r.detail}"
                // The server refusing removals one after another (and nothing dug yet) means a protected area or a rate limit.
                consecutiveFailures++
                if (dug == 0 && consecutiveFailures >= 4) { stopped = "protected_area_suspected: the server refused the first $consecutiveFailures removals; walk 30+ nodes away from the spawn plaza and dig there"; break }
            }
            if (r.ok) consecutiveFailures = 0
        }
        val remaining = all.count { diggable(it) }
        return Outcome.done(
            buildMap {
                put("region", "${box.describe()} $mode")
                put("cells", all.size)
                put("dug", dug)
                put("remaining", remaining)
                put("collected", collected)
                if (deferred.isNotEmpty()) put("not_dug_because_standing_there", deferred.map { cell(it) })
                if (failures.isNotEmpty()) put("failures", failures.take(8))
                if (stopped != null) put("stopped_reason", stopped)
                put("position", cell(live.feetCell()))
            },
        )
    }

    // ---- flatness ----------------------------------------------------------------------------------------------

    private class Column(val top: Int, val liquid: Boolean)

    /** The topmost solid node of the column within [yLow]..[yHigh]; null where the map is unloaded or has none. */
    private fun column(x: Int, z: Int, yLow: Int, yHigh: Int): Column? {
        var y = yHigh
        while (y >= yLow) {
            val node = live.session.map.node(NodePos(x, y, z)) ?: return null
            val d = data.nodes[node.content]
            if (d != null && d.isLiquid) return Column(y, true)
            if (solid(d)) return Column(y, false)
            y--
        }
        return null
    }

    /**
     * Finds rectangles of [width] x [depth] near the avatar (or [centre]) that cost the fewest node changes to become a
     * level floor with [height] free nodes above it. The cost counts the solid nodes standing in the free volume
     * (to remove) plus the missing nodes between the ground and the chosen floor level (to fill).
     */
    fun findFlatPatch(width: Int, depth: Int, height: Int, radius: Int, centre: NodePos?, limit: Int, maxCost: Int?, levelY: Int? = null): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (width !in 1..16 || depth !in 1..16 || height !in 1..8 || radius !in 1..32) {
            return Outcome.fail(FailureReason.INVALID_ARGUMENT, "width and depth must be 1-16, height 1-8, radius 1-32")
        }
        val me = centre?.let { NodePos(it.x, levelY ?: live.feetCell().y, it.z) } ?: live.feetCell()
        // An explicit level y is honoured: the floor may differ from it by at most LEVEL_TOLERANCE nodes.
        val yLow = me.y - 12
        val yHigh = me.y + 12
        val cache = HashMap<Long, Column?>()
        fun col(x: Int, z: Int) = cache.getOrPut((x.toLong() shl 32) xor (z.toLong() and 0xffffffffL)) { column(x, z, yLow, yHigh) }
        class Patch(val x0: Int, val z0: Int, val floorY: Int, val remove: Int, val fill: Int, val dist: Double)
        val found = ArrayList<Patch>()
        var unloaded = 0
        var wet = 0
        for (dx in -radius..radius) for (dz in -radius..radius) {
            val x0 = me.x + dx - width / 2
            val z0 = me.z + dz - depth / 2
            val tops = ArrayList<Int>(width * depth)
            var bad = false
            scan@ for (x in x0 until x0 + width) for (z in z0 until z0 + depth) {
                val c = col(x, z)
                if (c == null) { unloaded++; bad = true; break@scan }
                if (c.liquid) { wet++; bad = true; break@scan }
                tops += c.top
            }
            if (bad) continue
            var best: Patch? = null
            for (level in tops.toSet()) {
                if (levelY != null && abs(level - levelY) > LEVEL_TOLERANCE) continue
                var remove = 0
                var fill = 0
                for (t in tops) {
                    if (t > level) remove += min(t - level, height) else fill += level - t
                }
                val p = Patch(x0, z0, level, remove, fill, hypot((x0 + width / 2.0 - me.x), (z0 + depth / 2.0 - me.z)))
                if (best == null || remove + fill < best.remove + best.fill) best = p
            }
            best?.let { found += it }
        }
        val ranked = found.filter { maxCost == null || it.remove + it.fill <= maxCost }
            .sortedWith(compareBy<Patch> { it.remove + it.fill }.thenBy { it.dist })
        val picked = ArrayList<Patch>()
        for (p in ranked) {
            if (picked.size >= limit) break
            if (picked.none { abs(it.x0 - p.x0) < width && abs(it.z0 - p.z0) < depth }) picked += p
        }
        if (picked.isEmpty()) {
            return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no ${width}x$depth patch within $radius nodes (unloaded or missing ground columns: $unloaded, water: $wet" + (maxCost?.let { ", cost limit $it" } ?: "") + "); move and try again")
        }
        return Outcome.done(
            mapOf(
                "patches" to picked.map {
                    mapOf(
                        "cost" to it.remove + it.fill,
                        "remove" to it.remove,
                        "fill" to it.fill,
                        "floor_y" to it.floorY,
                        "free_volume" to mapOf(
                            "from" to listOf(it.x0, it.floorY + 1, it.z0),
                            "to" to listOf(it.x0 + width - 1, it.floorY + height, it.z0 + depth - 1),
                        ),
                        "floor" to mapOf(
                            "from" to listOf(it.x0, it.floorY, it.z0),
                            "to" to listOf(it.x0 + width - 1, it.floorY, it.z0 + depth - 1),
                        ),
                        "distance" to round1(it.dist),
                    )
                },
                "size" to listOf(width, depth, height),
                "note" to "cost = solid nodes to dig out of the free volume + missing nodes to fill under the floor; 0 is perfectly flat. Use dig_region on free_volume and fill_region on floor to level it.",
            ),
        )
    }

    companion object {
        const val REPLACE_TYPE = "replace_type"
        val FILL_MODES = setOf("solid", "hollow", "walls", "floor", "roof")
        const val LEVEL_TOLERANCE = 2
        val DIG_MODES = setOf("solid", "hollow", "walls", "floor", "roof")
    }
}
