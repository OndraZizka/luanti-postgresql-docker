package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * A bridge over a gap: standing at the edge, sneak (the avatar cannot fall off), place a block in the floor cell ahead against the floor cell under the
 * feet, step onto it, repeat. The placement is addressed by coordinates (the server only needs the block to be placed next to an existing one), so no
 * side of a block has to be seen. The route runs along x first, then z, at the level of the feet.
 */
class Bridges(private val live: Live) {
    suspend fun build(targetX: Int, targetZ: Int, requested: String?, progress: Progress): Outcome {
        if (live.data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val start = live.feetCell()
        val length = abs(targetX - start.x) + abs(targetZ - start.z)
        if (length == 0) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "you already stand at x=$targetX z=$targetZ")
        if (length > MAX_LENGTH) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "the bridge is $length nodes long (x first, then z); at most $MAX_LENGTH per call")
        if (!solid(start.offset(0, -1, 0))) return Outcome.fail(FailureReason.NO_EFFECT, "you do not stand on a solid block (the cell under your feet is ${live.nodeName(start.offset(0, -1, 0))}); stand at the edge first")
        val route = buildList {
            var p = start
            while (p.x != targetX) { p = NodePos(p.x + if (targetX > p.x) 1 else -1, p.y, p.z); add(p) }
            while (p.z != targetZ) { p = NodePos(p.x, p.y, p.z + if (targetZ > p.z) 1 else -1); add(p) }
        }
        val missing = route.count { !solid(it.offset(0, -1, 0)) }
        val item = live.columns.chooseItem(requested) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no placeable blocks in the inventory; dig some cobblestone or dirt first")
        val have = live.inventory.count(item)
        if (have < missing) {
            return Outcome.fail(FailureReason.NO_SUCH_ITEM, "the bridge needs $missing $item and you carry $have; short_by ${missing - have}", mapOf("item" to item, "needed" to missing, "have" to have))
        }
        live.inventory.wield(item) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "could not put $item into the hotbar")
        delay(250)
        var built = 0
        for ((i, next) in route.withIndex()) {
            if (live.data.avatar.hp <= 0) return result("dead", built, start, item)
            val floor = next.offset(0, -1, 0)
            val here = live.feetCell()
            if (blocked(next) || blocked(next.offset(0, 1, 0))) {
                return fail("the route is blocked at ${cell(next)} (${live.nodeName(next)} / ${live.nodeName(next.offset(0, 1, 0))}); dig it away first", built, start, item)
            }
            if (!solid(floor)) {
                val placed = live.interaction.place(floor, item, here.offset(0, -1, 0), true, null)
                if (!placed.ok) return fail("could not place $item at ${cell(floor)}: ${placed.detail}", built, start, item)
                built++
            }
            if (!stepOnto(next)) return fail("could not step onto ${cell(next)}", built, start, item)
            if ((i + 1) % 8 == 0) progress.report("bridge ${i + 1} of ${route.size}")
        }
        return result(null, built, start, item)
    }

    private suspend fun stepOnto(next: NodePos): Boolean {
        val lease = live.body.acquire("bridge") ?: return false
        try {
            val eye = live.body.eye()
            val (yaw, _) = Movement.faceFor(eye, Vec3d(next.x.toDouble(), eye.y, next.z.toDouble()))
            live.body.face(yaw, 0.0)
            lease.input = InputState(moving = true, moveAngle = 0f, sneak = true)
            val until = System.nanoTime() + 2_500_000_000L
            while (System.nanoTime() < until) {
                if (live.feetCell() == next) { delay(150); return true }
                delay(30)
            }
            return live.feetCell() == next
        } finally {
            lease.release("bridge step")
        }
    }

    private fun solid(p: NodePos): Boolean =
        live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { it.walkable && !it.isLiquid } == true

    private fun blocked(p: NodePos): Boolean =
        live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { it.walkable } == true

    private fun fail(why: String, built: Int, start: NodePos, item: String) =
        Outcome.fail(FailureReason.NO_EFFECT, why, resultMap(built, start, item))

    private fun result(stopped: String?, built: Int, start: NodePos, item: String) =
        Outcome.done(resultMap(built, start, item) + (if (stopped != null) mapOf("stopped_reason" to stopped) else emptyMap()))

    private fun resultMap(built: Int, start: NodePos, item: String): Map<String, Any?> = mapOf(
        "blocks_placed" to built, "item" to item, "from" to cell(start), "now_at" to cell(live.feetCell()),
    )

    companion object {
        const val MAX_LENGTH = 32
    }
}
