package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.game.Disposition
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Short pre-planned sequences with the guards that stop them when the situation changes. */
class Batches(private val live: Live) {
    internal fun hostileWithin(radius: Double): String? {
        val me = live.body.state.position
        return live.session.entities.all()
            .filter { it.id != live.session.entities.selfId && live.profile.disposition(it) == Disposition.HOSTILE }
            .minByOrNull { live.dist(it.position, me) }?.takeIf { live.dist(it.position, me) <= radius }?.name
    }

    internal fun hazardBeside(p: NodePos): String? {
        val sides = listOf(p.offset(1, 0, 0), p.offset(-1, 0, 0), p.offset(0, 0, 1), p.offset(0, 0, -1), p.offset(0, 1, 0), p.offset(0, -1, 0))
        for (n in sides) {
            val d = live.session.map.node(n)?.let { live.data.nodes[it.content] } ?: continue
            if (d.isLiquid || live.profile.isHazard(d.name, d.groups, d.damagePerSecond)) return d.name
        }
        return null
    }

    suspend fun digBatch(positions: List<NodePos>, timeoutSeconds: Double, progress: Progress): Outcome {
        if (positions.size !in 2..4) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "positions must contain 2 to 4 targets")
        val results = ArrayList<Map<String, Any?>>()
        var stopped: String? = null
        for ((i, p) in positions.withIndex()) {
            if (live.data.avatar.hp <= LOW_HP) { stopped = "hp_low"; break }
            hostileWithin(6.0)?.let { stopped = "hostile_nearby:$it"; break }
            val me = live.feetCell()
            val skip = when {
                abs(p.x - me.x) + abs(p.y - me.y) + abs(p.z - me.z) > 8 && live.dist(live.body.state.position, ch.zizka.luanti.avatar.world.geometry.Vec3d(p.x.toDouble(), p.y.toDouble(), p.z.toDouble())) > 8 -> "more than 8 nodes away"
                p == me || p == me.offset(0, 1, 0) -> "that is where the avatar stands"
                p == me.offset(0, -1, 0) -> "that is the floor under the avatar"
                else -> hazardBeside(p)?.let { "beside hazard $it" }
            }
            if (skip != null) {
                results += mapOf("position" to cell(p), "dug" to false, "error" to skip)
                continue
            }
            progress.report("digging ${i + 1} of ${positions.size}")
            val r = live.interaction.dig(p, timeoutSeconds, null, collect = true)
            results += buildMap {
                put("position", cell(p))
                put("dug", r.ok)
                putAll(r.data.filterKeys { it in setOf("was", "now", "tool_slot", "expected_seconds", "drops") })
                if (!r.ok) put("error", r.detail)
            }
        }
        val dug = results.count { it["dug"] == true }
        return Outcome.done(
            buildMap {
                put("results", results)
                put("dug_count", dug)
                put("collected", results.flatMap { (it["drops"] as? Map<*, *>)?.entries.orEmpty() }.groupBy({ it.key as String }, { (it.value as? Int) ?: 0 }).mapValues { it.value.sum() })
                put("failed_count", results.size - dug)
                put("failures", results.filter { it["dug"] != true }.map { it["error"] })
                put("position", cell(live.feetCell()))
                put("hp", live.data.avatar.hp)
                if (stopped != null) put("stopped_reason", stopped)
            },
        )
    }

    suspend fun placeBatch(positions: List<NodePos>, item: String?, progress: Progress): Outcome {
        if (positions.size !in 2..48) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "positions must contain 2 to 48 targets")
        val results = ArrayList<Map<String, Any?>>()
        for ((i, p) in positions.withIndex()) {
            if (live.data.avatar.link == LinkState.DEAD) break
            if (i % 4 == 0) progress.report("placing ${i + 1} of ${positions.size}")
            val before = live.nodeName(p)
            val r = live.interaction.place(p, item, null, false, null)
            results += buildMap {
                put("position", cell(p))
                put("placed", r.ok)
                put("was", before)
                put("now", live.nodeName(p))
                if (!r.ok) put("error", r.detail)
            }
            delay(50)
        }
        val ok = results.count { it["placed"] == true }
        return Outcome.done(
            mapOf(
                "results" to results, "placed_count" to ok, "failed_count" to results.size - ok,
                "item" to (item ?: live.inventory.wielded()?.name), "position" to cell(live.feetCell()),
            ),
        )
    }

    companion object {
        const val LOW_HP = 8
    }
}
