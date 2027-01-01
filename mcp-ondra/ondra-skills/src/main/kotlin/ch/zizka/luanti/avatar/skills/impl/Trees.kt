package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay

/**
 * Gets logs from the nearest reachable tree: finds the lowest log of each trunk nearby, walks up to it and cuts it (on a server with a
 * falling-trees mod the whole tree drops), and collects what fell. A trunk that floats above the ground is reached with a column of
 * the cheapest blocks carried. Tries a few trunks until logs arrive.
 */
class Trees(private val live: Live) {
    private fun logCount(): Int = live.data.inventory["main"]?.slots.orEmpty().filterNotNull()
        .filter { it.name.contains(":tree_") || it.name.endsWith(":tree") }.sumOf { it.count }

    private fun def(p: NodePos) = live.session.map.node(p)?.let { live.data.nodes[it.content] }
    private fun passable(p: NodePos) = def(p)?.let { !it.walkable && !it.isLiquid } ?: false
    private fun solid(p: NodePos) = def(p)?.let { it.walkable && !it.isLiquid } ?: false
    private fun standable(p: NodePos) = passable(p) && passable(p.offset(0, 1, 0)) && solid(p.offset(0, -1, 0))

    suspend fun chop(radius: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        if (live.data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val ids = live.observation.idsFor("group:tree")
        if (ids.isEmpty()) return Outcome.fail(FailureReason.NOT_IMPLEMENTED, "this game has no tree nodes")
        val me = live.feetCell()
        val logs = live.session.map.find(ids, me, radius.coerceIn(4, 64), 400).positions
        if (logs.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no tree within $radius nodes of $me (unknown_fraction of the map may be high: walk 30 nodes and call again, or go to the tree areas in your notes)")
        val trunks = logs.groupBy { it.x to it.z }.values.map { col -> col.minBy { it.y } }
            .sortedBy { t ->
                val d = (t.x - me.x) * (t.x - me.x) + (t.z - me.z) * (t.z - me.z) + (t.y - me.y) * (t.y - me.y)
                // Trees near the world spawn (0, 0) mostly sit in protected areas: try the others first.
                if (kotlin.math.hypot(t.x.toDouble(), t.z.toDouble()) < SPAWN_PROTECTED_RADIUS) d + 40_000 else d
            }
        val before = logCount()
        val end = System.nanoTime() + (timeoutSeconds.coerceIn(2.0, MAX_SECONDS) * 1e9).toLong()
        val tried = ArrayList<Map<String, Any?>>()
        // A hard stop: the walk inside a dig or a path search must not stretch the call beyond its time.
        val limitMillis = ((timeoutSeconds.coerceIn(2.0, MAX_SECONDS) + 0.1) * 1000).toLong()
        val finished = kotlinx.coroutines.withTimeoutOrNull(limitMillis) {
            for (trunk in trunks.take(MAX_TRUNKS)) {
                if (secondsLeft(end) < MIN_TRUNK_SECONDS || live.data.avatar.hp <= 0) break
                // Walking speed is 4 nodes/s: a trunk that cannot be reached, cut and picked up in the time left is skipped, not started.
                val far = kotlin.math.hypot((trunk.x - me.x).toDouble(), (trunk.z - me.z).toDouble())
                if (far / 4.0 + MIN_TRUNK_SECONDS > secondsLeft(end)) { tried += mapOf("at" to cell(trunk), "result" to "too far for the time left (${far.toInt()} nodes)"); continue }
                progress.report("tree at ${cell(trunk)}: ${logCount() - before} logs so far")
                val result = tryTrunk(trunk, end)
                tried += mapOf("at" to cell(trunk), "result" to result)
                if (logCount() > before) break
            }
            true
        }
        if (finished == null) tried += mapOf("at" to "-", "result" to "out of time (10 s limit)")
        val gained = logCount() - before
        val data = mapOf("logs_gained" to gained, "logs_now" to logCount(), "tried" to tried)
        if (gained <= 0) return Outcome.fail(FailureReason.NO_EFFECT, "no log gained from ${tried.size} trunks: ${tried.joinToString("; ") { "${it["at"]}: ${it["result"]}" }}" + ". Do not call chop_tree again from here: walk 30+ nodes to another grove (on flat ground, away from the spawn area and from cliffs) and call it there; or dig_region the trunk's lowest logs from the side.", data)
        return Outcome.done(data + ("note" to "plant the saplings the leaves drop (place a sapling on dirt or grass); dig a column you built away when done"))
    }

    private fun secondsLeft(end: Long) = ((end - System.nanoTime()) / 1e9).coerceAtLeast(1.0)

    private suspend fun tryTrunk(trunk: NodePos, end: Long): String {
        var cut = live.interaction.dig(trunk, minOf(4.0, secondsLeft(end)), null, true)
        if (!cut.ok) {
            val base = groundCellBelow(trunk) ?: return "cannot reach it: ${cut.detail}"
            val height = trunk.y - 1 - base.y
            if (height > MAX_COLUMN) return "floats $height nodes up: too high for a column"
            val walk = live.movement.goto(base, 1.5, secondsLeft(end) - 2.0, false, Progress.NONE)
            if (!walk.ok) return "cannot walk to the ground below it at ${cell(base)}: ${walk.detail}"
            if (height >= 1) {
                val column = live.columns.build(height, null, Progress.NONE)
                if (!column.ok) return "column of $height failed: ${column.detail}"
            }
            cut = live.interaction.dig(trunk, minOf(4.0, secondsLeft(end)), null, true)
            if (!cut.ok) return "dig failed after the column: ${cut.detail}"
        }
        delay(700)
        live.items.recoverItems(minOf(3.0, secondsLeft(end) + 1.0), Progress.NONE)
        return "cut"
    }

    /** A standable cell near the trunk's column that is the highest one below the trunk's lowest log, or null. */
    private fun groundCellBelow(trunk: NodePos): NodePos? {
        var best: NodePos? = null
        for (r in 1..2) for (dx in -r..r) for (dz in -r..r) {
            if (maxOf(kotlin.math.abs(dx), kotlin.math.abs(dz)) != r) continue
            for (y in (trunk.y - 1) downTo (trunk.y - MAX_COLUMN - 2)) {
                val p = NodePos(trunk.x + dx, y, trunk.z + dz)
                if (standable(p)) {
                    if (best == null || p.y > best.y) best = p
                    break
                }
            }
        }
        return best
    }

    companion object {
        const val MAX_TRUNKS = 5
        /** The whole call, walking, cutting and picking up, is over in this many seconds. */
        const val MAX_SECONDS = 10.0
        const val MIN_TRUNK_SECONDS = 3.0
        const val SPAWN_PROTECTED_RADIUS = 70.0
        const val MAX_COLUMN = 8
    }
}
