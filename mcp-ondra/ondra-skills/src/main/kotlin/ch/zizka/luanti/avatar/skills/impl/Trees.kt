package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay

/**
 * Two separate actions, queued by the bot: [approach] walks next to the nearest reachable tree, [chop] cuts the nearest trunk in reach (on a server
 * with a falling-trees mod the whole tree drops) and collects what fell, in at most 10 seconds. A trunk that floats above the ground is reached with a
 * column of the cheapest blocks carried.
 */
class Trees(private val live: Live) {
    private fun logCount(): Int = live.data.inventory["main"]?.slots.orEmpty().filterNotNull()
        .filter { it.name.contains(":tree_") || it.name.endsWith(":tree") }.sumOf { it.count }

    private fun def(p: NodePos) = live.session.map.node(p)?.let { live.data.nodes[it.content] }
    private fun passable(p: NodePos) = def(p)?.let { !it.walkable && !it.isLiquid } ?: false
    private fun solid(p: NodePos) = def(p)?.let { it.walkable && !it.isLiquid } ?: false
    private fun standable(p: NodePos) = passable(p) && passable(p.offset(0, 1, 0)) && solid(p.offset(0, -1, 0))

    /** The lowest log of each trunk within [radius] of the feet, nearest first; trees near the world spawn (mostly protected) last. Null with the failure when none. */
    private fun trunksAround(radius: Int): Pair<List<NodePos>, Outcome?> {
        if (live.data.avatar.hp <= 0) return emptyList<NodePos>() to Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val ids = live.observation.idsFor("group:tree")
        if (ids.isEmpty()) return emptyList<NodePos>() to Outcome.fail(FailureReason.NOT_IMPLEMENTED, "this game has no tree nodes")
        val me = live.feetCell()
        val logs = live.session.map.find(ids, me, radius.coerceIn(2, 64), 400).positions
        if (logs.isEmpty()) return emptyList<NodePos>() to Outcome.fail(
            FailureReason.NO_SUCH_TARGET,
            "no tree within $radius nodes of ${cell(me)} (unknown_fraction of the map may be high): walk 30 nodes and call again, or go to the tree areas listed in the server notes. Trees within 70 nodes of (0, 0) are mostly protected.",
        )
        val trunks = logs.groupBy { it.x to it.z }.values.map { col -> col.minBy { it.y } }
            .sortedBy { t ->
                val d = (t.x - me.x) * (t.x - me.x) + (t.z - me.z) * (t.z - me.z) + (t.y - me.y) * (t.y - me.y)
                if (kotlin.math.hypot(t.x.toDouble(), t.z.toDouble()) < SPAWN_PROTECTED_RADIUS) d + 40_000 else d
            }
        return trunks to null
    }

    /**
     * Walks to the ground beside the nearest reachable tree (up to three trunks are tried) and reports the trunk, so that `chop_tree` can be queued
     * right after. Only the walking: the deadline is [timeoutSeconds].
     */
    suspend fun approach(radius: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        val (trunks, failure) = trunksAround(radius)
        if (failure != null) return failure
        val end = System.nanoTime() + (timeoutSeconds.coerceIn(5.0, MAX_TOTAL_SECONDS) * 1e9).toLong()
        val tried = ArrayList<String>()
        for (trunk in trunks.take(3)) {
            if (secondsLeft(end) < MIN_TRUNK_SECONDS || live.data.avatar.hp <= 0) break
            progress.report("walking to the tree at ${cell(trunk)}")
            val base = groundCellBelow(trunk)
            if (base == null) { tried += "${cell(trunk)}: no standable ground beside it"; continue }
            val walk = live.movement.goto(base, 1.5, minOf(45.0, secondsLeft(end) - 1.0), false, Progress.NONE)
            if (!walk.ok) { tried += "${cell(trunk)}: could not walk to ${cell(base)}: ${walk.detail}"; continue }
            return Outcome.done(mapOf(
                "trunk" to cell(trunk), "standing_at" to cell(live.feetCell()), "floats_above_ground" to (trunk.y - 1 - base.y).coerceAtLeast(0),
                "next" to "chop_tree (queue it right after this, e.g. with batch): it only cuts, it does not walk",
            ))
        }
        return Outcome.fail(
            FailureReason.NO_EFFECT,
            "could not get next to any of the ${tried.size} nearest trees: ${tried.joinToString("; ")}. Do not repeat from here: walk 30+ nodes to another grove (flat ground, away from the spawn area and cliffs) and call again.",
            mapOf("tried" to tried),
        )
    }

    /**
     * Cuts the nearest trunk within [radius] (default 6: the bot stands next to it) and picks up the logs, in at most [CHOP_MILLIS] in total. It does
     * not walk: `goto_tree` does that. A trunk floating above the ground is reached with a column.
     */
    suspend fun chop(radius: Int, progress: Progress): Outcome {
        val (trunks, failure) = trunksAround(radius)
        if (failure != null) return failure
        val before = logCount()
        val tried = ArrayList<Map<String, Any?>>()
        val finished = kotlinx.coroutines.withTimeoutOrNull(CHOP_MILLIS) {
            for (trunk in trunks.take(MAX_TRUNKS)) {
                if (live.data.avatar.hp <= 0) break
                progress.report("cutting the tree at ${cell(trunk)}")
                val result = tryCut(trunk)
                tried += mapOf("at" to cell(trunk), "result" to result)
                if (logCount() > before) break
            }
            true
        }
        if (finished == null) tried += mapOf("at" to "-", "result" to "out of time (10 s limit for chopping and picking up)")
        val gained = logCount() - before
        val data = mapOf("logs_gained" to gained, "logs_now" to logCount(), "tried" to tried)
        if (gained <= 0) return Outcome.fail(
            FailureReason.NO_EFFECT,
            "no log gained from ${tried.size} trunks: ${tried.joinToString("; ") { "${it["at"]}: ${it["result"]}" }}. chop_tree does not walk: be next to the tree first (goto_tree, or goto the ground beside the trunk), or go to another grove 30+ nodes away.",
            data,
        )
        return Outcome.done(data + ("note" to "plant the saplings the leaves drop (place a sapling on dirt or grass); dig a column you built away when done"))
    }

    private fun secondsLeft(end: Long) = ((end - System.nanoTime()) / 1e9).coerceAtLeast(1.0)

    private suspend fun tryCut(trunk: NodePos): String {
        var cut = live.interaction.dig(trunk, 4.0, null, true)
        if (!cut.ok) {
            val ground = groundCellBelow(trunk) ?: return "cannot reach it: ${cut.detail}"
            val height = trunk.y - 1 - ground.y
            if (height > MAX_COLUMN) return "floats $height nodes up: too high for a column"
            if (height >= 1) {
                val column = live.columns.build(height, null, Progress.NONE)
                if (!column.ok) return "column of $height failed: ${column.detail}"
            }
            cut = live.interaction.dig(trunk, 4.0, null, true)
            if (!cut.ok) return "dig failed after the column: ${cut.detail}"
        }
        delay(700)
        live.items.recoverItems(3.0, Progress.NONE)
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
        /** Chopping and picking up the logs of one tree is over in this many milliseconds; the walk to the tree is not counted. */
        const val CHOP_MILLIS = 10_000L
        const val MAX_TOTAL_SECONDS = 120.0
        const val MIN_TRUNK_SECONDS = 3.0
        const val SPAWN_PROTECTED_RADIUS = 70.0
        const val MAX_COLUMN = 8
    }
}
