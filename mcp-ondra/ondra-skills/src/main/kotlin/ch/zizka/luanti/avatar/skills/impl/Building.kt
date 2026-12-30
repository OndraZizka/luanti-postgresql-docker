package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.math.abs
import kotlin.math.hypot

/** Whole-structure skills: a roofless walled ring on the flattest free ground nearby, in one call. */
class Building(private val live: Live) {
    private val data get() = live.data

    private fun def(p: NodePos): NodeDef? = live.session.map.node(p)?.let { data.nodes[it.content] }

    private fun solid(d: NodeDef?) = d != null && d.walkable && !d.isLiquid
    private fun passable(d: NodeDef?) = d != null && !d.walkable && !d.isLiquid && d.damagePerSecond <= 0

    private fun natural(d: NodeDef?): Boolean {
        val n = d?.name ?: return false
        return NATURAL.any { n.contains(it) } && !n.contains("planks") && !n.contains("wood") && !n.contains("cobble") && !n.contains("brick")
    }

    /** Top solid node of the column near [around], or null when the column has no clear ground. */
    private fun ground(x: Int, z: Int, around: Int): Int? {
        for (y in around + 5 downTo around - 6) {
            if (solid(def(NodePos(x, y, z))) && passable(def(NodePos(x, y + 1, z))) && passable(def(NodePos(x, y + 2, z)))) return y
        }
        return null
    }

    private fun ringOf(cx: Int, cz: Int, size: Int): List<Pair<Int, Int>> {
        val x0 = cx - size / 2
        val z0 = cz - size / 2
        val out = ArrayList<Pair<Int, Int>>()
        for (i in 0 until size) {
            out += (x0 + i) to z0
            out += (x0 + i) to (z0 + size - 1)
        }
        for (i in 1 until size - 1) {
            out += x0 to (z0 + i)
            out += (x0 + size - 1) to (z0 + i)
        }
        return out
    }

    private var rejectNoGround = 0
    private var rejectNotNatural = 0
    private var rejectSlope = 0
    private var rejectInside = 0

    private class Site(val cx: Int, val cz: Int, val heights: Map<Pair<Int, Int>, Int>, val score: Double)

    private fun findSite(size: Int, radius: Int): Site? {
        val me = live.feetCell()
        rejectNoGround = 0; rejectNotNatural = 0; rejectSlope = 0; rejectInside = 0
        var best: Site? = null
        for (dx in -radius..radius) for (dz in -radius..radius) {
            val cx = me.x + dx
            val cz = me.z + dz
            val ring = ringOf(cx, cz, size)
            val heights = HashMap<Pair<Int, Int>, Int>()
            var ok = true
            for (c in ring) {
                val g = ground(c.first, c.second, me.y - 1)
                if (g == null) { rejectNoGround++; ok = false; break }
                if (!natural(def(NodePos(c.first, g, c.second)))) { rejectNotNatural++; ok = false; break }
                heights[c] = g
            }
            if (!ok) continue
            val lo = heights.values.min()
            val hi = heights.values.max()
            if (hi - lo > 1) { rejectSlope++; continue }
            // the inside must be free of foreign blocks too
            val x0 = cx - size / 2
            val z0 = cz - size / 2
            var inside = true
            loop@ for (x in x0 + 1 until x0 + size - 1) for (z in z0 + 1 until z0 + size - 1) {
                val g = ground(x, z, hi) ?: run { inside = false; null } ?: break@loop
                if (abs(g - hi) > 2) { inside = false; break@loop }
            }
            if (!inside) { rejectInside++; continue }
            val score = hypot(dx.toDouble(), dz.toDouble()) + (hi - lo) * 2.0
            if (best == null || score < best.score) best = Site(cx, cz, heights, score)
        }
        return best
    }

    private fun blockCount(): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (s in data.inventory["main"]?.slots.orEmpty().filterNotNull()) {
            val d = data.nodes.byName(s.name) ?: continue
            if (solid(d) && d.collisionBoxes.size == 1 && !s.name.contains("stair") && !s.name.contains("slab") && !s.name.contains("chest") && !s.name.contains("furnace") && !s.name.contains("table")) {
                out.merge(s.name, s.count, Int::plus)
            }
        }
        return out
    }

    suspend fun buildShelter(size: Int, height: Int, item: String?, radius: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (size !in 3..9 || height !in 1..3) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "size must be 3-9 and height 1-3")
        val deadline = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        progress.report("choosing a site")
        val site = findSite(size, radius.coerceIn(3, 16))
            ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no flat, free patch of natural ground for a ${size}x$size ring within $radius nodes; walk elsewhere and try again (rejected: no ground $rejectNoGround, not natural $rejectNotNatural, slope $rejectSlope, inside $rejectInside)")
        val ring = ringOf(site.cx, site.cz, size)
        val needed = ring.size * height
        var have = blockCount()
        val choose = item?.let { n -> have.keys.firstOrNull { live.inventory.sameItem(it, n) } }
        if (item != null && choose == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' blocks in the inventory")
        val total = if (choose != null) (have[choose] ?: 0) else have.values.sum()
        var gathered = 0
        if (total < needed) {
            progress.report("gathering ${needed - total} more blocks")
            gathered = gatherDirt(needed - total, site, size, deadline)
            have = blockCount()
        }
        val positions = ArrayList<NodePos>()
        for (layer in 1..height) for (c in ring) positions += NodePos(c.first, site.heights.getValue(c) + layer, c.second)
        val placed = ArrayList<NodePos>()
        val failed = ArrayList<String>()
        // clear plants and other buildable-over junk first
        for (p in positions) {
            val d = def(p)
            if (d != null && d.name != "air" && !d.walkable && d.diggable) live.interaction.dig(p, 5.0, null, false)
        }
        val inside = NodePos(site.cx, site.heights.values.max() + 1, site.cz)
        live.movement.goto(inside, 1.5, 20.0, false, Progress.NONE)
        for ((i, p) in positions.withIndex()) {
            if (System.nanoTime() > deadline) { failed += "out of time at block $i of ${positions.size}"; break }
            if (live.data.avatar.hp <= 0) break
            val existing = def(p)
            if (solid(existing)) { placed += p; continue }
            val block = choose?.takeIf { live.inventory.count(it) > 0 } ?: blockCount().entries.maxByOrNull { it.value }?.key
            if (block == null) { failed += "ran out of blocks at $i of ${positions.size}"; break }
            if (i % 6 == 0) progress.report("placing ${i + 1} of ${positions.size}")
            val r = live.interaction.place(p, block, null, false, null)
            if (r.ok) placed += p else failed += "${cell(p)}: ${r.detail}"
        }
        val stillMissing = positions.count { !solid(def(it)) }
        val me = live.feetCell()
        return Outcome.done(
            mapOf(
                "built" to (stillMissing == 0),
                "center" to listOf(site.cx, site.heights.values.max() + 1, site.cz),
                "size" to size, "height" to height,
                "blocks_placed" to placed.size, "missing" to stillMissing,
                "gathered" to gathered,
                "inside" to (abs(me.x - site.cx) < size / 2 && abs(me.z - site.cz) < size / 2),
                "failures" to failed.take(8),
                "position" to cell(me),
            ),
        )
    }

    /** Digs grass/dirt blocks outside the footprint, closest first, until [want] blocks arrived. */
    private suspend fun gatherDirt(want: Int, site: Site, size: Int, deadline: Long): Int {
        val before = live.inventory.count("mcl_core:dirt")
        val half = size / 2 + 2
        val ids = data.nodes.all.filter { it.name == "mcl_core:dirt_with_grass" || it.name == "mcl_core:dirt" }.map { it.id }.toSet()
        val me = live.feetCell()
        val found = live.session.map.find(ids, me, 10, 120).positions
            .filter { abs(it.x - site.cx) > half || abs(it.z - site.cz) > half }
            .filter { passable(def(it.offset(0, 1, 0))) }
            .sortedBy { abs(it.x - me.x) + abs(it.z - me.z) }
        var dug = 0
        val gatherStart = System.nanoTime()
        for (p in found) {
            if (System.nanoTime() > minOf(deadline - 30_000_000_000L, gatherStart + 40_000_000_000L) || dug >= want + 2) break
            if (live.interaction.dig(p, 8.0, null, true).ok) dug++
        }
        return live.inventory.count("mcl_core:dirt") - before
    }

    companion object {
        val NATURAL = listOf("dirt", "grass", "stone", "sand", "gravel", "snow", "podzol", "clay", "path", "mycelium", "andesite", "granite", "diorite")
    }
}
