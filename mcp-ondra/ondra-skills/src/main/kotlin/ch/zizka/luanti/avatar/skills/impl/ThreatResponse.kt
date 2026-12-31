package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.protocol.command.SendChat
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.entities.Entity
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Reacts to hostile mobs that come close, with the first of the caller's strategies that is possible right now
 * (a weapon, enough blocks, soil under the feet, room around). Every strategy is built from the existing skills:
 * [Combat], [Regions] and [Interaction].
 */
class ThreatResponse(private val live: Live) {
    private val data get() = live.data
    private val me get() = live.body.state.position
    private var lastHelpCall = 0L

    /** Hostile mobs within [distance] nodes, nearest first. */
    fun threats(distance: Double): List<Pair<Entity, Double>> {
        val self = live.session.entities.selfId
        return live.session.entities.all()
            .filter { !it.isPlayer && !it.isItem && it.attachedTo == null && it.id != self && live.profile.isHostile(it) }
            .map { it to live.dist(it.position, me) }
            .filter { it.second <= distance }
            .sortedBy { it.second }
    }

    /**
     * If a hostile mob is within [triggerDistance], performs the first strategy of [requested] that is possible and
     * reports which one ran and which were skipped (with the reason). Succeeds with `threat=false` when nothing is close.
     */
    suspend fun react(requested: List<String>, triggerDistance: Double): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val found = threats(triggerDistance)
        if (found.isEmpty()) return Outcome.done(mapOf("threat" to false, "detail" to "no hostile mob within ${round1(triggerDistance)} nodes; nothing done"))
        val mobs = found.take(5).map { (e, d) -> "${e.name.substringAfter(':')} at ${round1(d)}" }
        val skipped = ArrayList<Map<String, Any?>>()
        for (raw in requested) {
            val strategy = normalize(raw)
            val why = unavailable(strategy, found)
            if (why != null) {
                skipped += mapOf("strategy" to strategy, "skipped" to why)
                continue
            }
            val result = perform(strategy, found)
            if (result.ok) {
                return Outcome.done(mapOf("threat" to true, "mobs" to mobs, "strategy" to strategy, "result" to result.data, "skipped" to skipped))
            }
            skipped += mapOf("strategy" to strategy, "failed" to (result.detail ?: result.reason?.name), "partial" to result.data)
        }
        return Outcome.fail(
            FailureReason.NO_EFFECT,
            "no requested strategy could be used against ${mobs.joinToString()}: " + skipped.joinToString("; ") { "${it["strategy"]}: ${it["skipped"] ?: it["failed"]}" },
            mapOf("threat" to true, "mobs" to mobs, "skipped" to skipped),
        )
    }

    // ---- which strategy is possible ------------------------------------------------------------------------------

    private fun unavailable(strategy: String, found: List<Pair<Entity, Double>>): String? = when (strategy) {
        HIT_THEN_RUN, RUN_AWAY -> null
        CALL_FOR_HELP -> when {
            helpers().isEmpty() -> "no player within ${HELP_RADIUS.toInt()} nodes to ask"
            System.nanoTime() - lastHelpCall < HELP_COOLDOWN_NANOS -> "already asked for help ${(System.nanoTime() - lastHelpCall) / 1_000_000_000L} s ago"
            else -> null
        }
        BUILD_WALL -> when {
            found.first().second < 2.5 -> "the nearest mob is ${round1(found.first().second)} nodes away, too close to put a wall between us"
            blocks() < 6 -> "needs at least 6 placeable blocks, carrying ${blocks()}"
            else -> null
        }
        DIG_AND_HIDE -> pitProblem(found.first().second)
        BUILD_COLUMN -> columnProblem()
        else -> "unknown strategy (use ${STRATEGIES.joinToString()})"
    }

    private fun def(p: NodePos): NodeDef? = live.session.map.node(p)?.let { data.nodes[it.content] }

    private fun solid(d: NodeDef?) = d != null && d.walkable && !d.isLiquid

    private fun hazard(d: NodeDef?) = d != null && (d.isLiquid || live.profile.isHazard(d.name, d.groups, d.damagePerSecond))

    private fun blocks() = live.regions.blockCount().values.sum()

    private fun helpers() = live.session.entities.all()
        .filter { it.isPlayer && it.id != live.session.entities.selfId && it.attachedTo == null }
        .map { it to live.dist(it.position, me) }
        .filter { it.second <= HELP_RADIUS }
        .sortedBy { it.second }

    private fun pitProblem(nearestMob: Double): String? {
        val f = live.feetCell()
        if (nearestMob < 3.0) return "the nearest mob is ${round1(nearestMob)} nodes away, too close to dig in safely"
        val pit = (1..PIT_DEPTH).map { f.offset(0, -it, 0) }
        for (p in pit) {
            val d = def(p) ?: return "the ground below is not loaded"
            if (!d.diggable || d.isLiquid || d.group("crumbly") == 0) return "${d.name} at depth ${f.y - p.y} is not soil that can be dug by hand"
            if (hazard(d)) return "hazard at depth ${f.y - p.y}"
        }
        if (!solid(def(f.offset(0, -(PIT_DEPTH + 1), 0)))) return "no solid floor under a ${PIT_DEPTH}-deep pit"
        for (p in pit) for ((dx, dz) in HORIZONTAL) {
            val d = def(p.offset(dx, 0, dz))
            if (!solid(d) || hazard(d)) return "the pit walls are not solid (cave, water, lava or a ledge next to ${cell(p)})"
        }
        return null
    }

    private fun columnProblem(): String? {
        val f = live.feetCell()
        if (blocks() < COLUMN_HEIGHT) return "needs at least $COLUMN_HEIGHT placeable blocks, carrying ${blocks()}"
        if (!solid(def(f.offset(0, -1, 0)))) return "not standing on solid ground"
        for (k in 1..COLUMN_HEIGHT + 2) {
            val p = f.offset(0, k, 0)
            val d = live.session.map.node(p)?.let { data.nodes[it.content] } ?: return "the space above is not loaded"
            if (solid(d) || d.isLiquid) return "no free space for a column: ${d.name} at ${k} nodes above"
        }
        return null
    }

    // ---- the strategies --------------------------------------------------------------------------------------------

    private suspend fun perform(strategy: String, found: List<Pair<Entity, Double>>): Outcome = when (strategy) {
        HIT_THEN_RUN -> hitThenRun(found)
        RUN_AWAY -> live.combat.fleeFrom(found.map { it.first }, FAR_SECONDS)
        CALL_FOR_HELP -> callForHelp(found.first().first)
        BUILD_WALL -> buildWall(found.first().first)
        DIG_AND_HIDE -> digAndHide()
        BUILD_COLUMN -> buildColumn()
        else -> Outcome.fail(FailureReason.INVALID_ARGUMENT, "unknown strategy $strategy")
    }

    /** Armed: hit and step back. Unarmed: hit only a lone weak mob (zombie, spider, skeleton), otherwise run far. */
    private suspend fun hitThenRun(found: List<Pair<Entity, Double>>): Outcome {
        val target = found.first().first
        val armed = live.combat.bestWeaponScore() >= Reflexes.ARMED_SCORE
        val hostiles = threats(9.0).size
        val weakAlone = hostiles == 1 && !target.name.contains("creeper") && WEAK.any { target.name.contains(it) }
        if (data.avatar.hp <= Reflexes.FIGHT_MIN_HP || !(armed || weakAlone)) {
            val ran = live.combat.fleeFrom(found.map { it.first }, FAR_SECONDS)
            if (!ran.ok) return ran
            val why = when {
                data.avatar.hp <= Reflexes.FIGHT_MIN_HP -> "health ${data.avatar.hp} is too low to fight"
                hostiles > 1 -> "$hostiles hostile mobs near and no weapon"
                target.name.contains("creeper") -> "a creeper and no weapon"
                else -> "no weapon and ${target.name} is not a weak mob"
            }
            return Outcome.done(ran.data + mapOf("action" to "ran_far", "because" to why))
        }
        val hit = live.combat.attack(target.id, null, if (armed) 4 else 6, 8.0, Reflexes.FIGHT_MIN_HP, Progress.NONE)
        if (hit.reason == FailureReason.BUSY || hit.reason == FailureReason.DEAD) return hit
        live.combat.flee(target, STEP_BACK_SECONDS)
        return Outcome.done(
            mapOf(
                "action" to if (armed) "hit_with_weapon_then_ran" else "hit_barehanded_then_ran",
                "hits" to hit.data["hits"],
                "target_gone" to hit.data["target_gone"],
                "weapon" to hit.data["weapon"],
                "hp" to data.avatar.hp,
            ),
        )
    }

    private suspend fun callForHelp(mob: Entity): Outcome {
        val players = helpers()
        val f = live.feetCell()
        val text = "Help! A ${mob.name.substringAfter(':').replace('_', ' ')} is attacking me near (${f.x}, ${f.y}, ${f.z})"
        live.session.send(SendChat(text))
        lastHelpCall = System.nanoTime()
        return Outcome.done(mapOf("message" to text, "players_in_range" to players.map { it.first.name }))
    }

    /** A 5 (or 3) wide, two high wall two nodes away from the avatar, on the mob's side, via the fill_region logic. */
    private suspend fun buildWall(mob: Entity): Outcome {
        val f = live.feetCell()
        val dx = mob.position.x - me.x
        val dz = mob.position.z - me.z
        val alongX = abs(dx) >= abs(dz)
        val sign = if ((if (alongX) dx else dz) >= 0) 1 else -1
        val half = if (blocks() >= 10) 2 else 1
        val from: NodePos
        val to: NodePos
        if (alongX) {
            val x = f.x + 2 * sign
            from = NodePos(x, f.y, f.z - half)
            to = NodePos(x, f.y + 1, f.z + half)
        } else {
            val z = f.z + 2 * sign
            from = NodePos(f.x - half, f.y, z)
            to = NodePos(f.x + half, f.y + 1, z)
        }
        val filled = live.regions.fill(from, to, "solid", null, WALL_TIMEOUT, Progress.NONE)
        if (!filled.ok) return filled
        val remaining = filled.data["remaining"] as? Int ?: 0
        if (remaining > 0) return Outcome.fail(FailureReason.NO_EFFECT, "the wall has $remaining gaps left (${filled.data["stopped_reason"] ?: filled.data["failures"]})", filled.data)
        return Outcome.done(mapOf("wall_from" to cell(from), "wall_to" to cell(to), "placed" to filled.data["placed"], "item" to filled.data["item"], "side" to if (alongX) (if (sign > 0) "east" else "west") else (if (sign > 0) "north" else "south")))
    }

    /** Digs a 1x1 pit [PIT_DEPTH] deep, drops into it and covers the opening; the caller may then tunnel away sideways. */
    private suspend fun digAndHide(): Outcome {
        val start = live.feetCell()
        live.movement.goto(start, 0.25, 3.0, false, Progress.NONE)
        for (depth in 1..PIT_DEPTH) {
            val dug = live.interaction.dig(NodePos(start.x, start.y - depth, start.z), 12.0, null, true)
            if (!dug.ok) return Outcome.fail(FailureReason.NO_EFFECT, "could not dig the pit at depth $depth: ${dug.detail}", mapOf("depth" to depth - 1))
            val until = System.nanoTime() + 2_500_000_000L
            while (live.feetCell().y > start.y - depth && System.nanoTime() < until) delay(100)
            if (live.feetCell().y > start.y - depth) return Outcome.fail(FailureReason.NO_EFFECT, "dug the node but did not drop into the pit (standing off-centre?)", mapOf("depth" to depth))
        }
        val opening = NodePos(start.x, start.y - 1, start.z)
        val covered = live.regions.fill(opening, opening, "solid", null, 8.0, Progress.NONE)
        if (!covered.ok || (covered.data["remaining"] as? Int ?: 0) > 0) {
            return Outcome.fail(FailureReason.NO_EFFECT, "dug the pit but could not cover it: ${covered.detail ?: covered.data["failures"]}", mapOf("pit_depth" to PIT_DEPTH))
        }
        return Outcome.done(
            mapOf(
                "pit_depth" to PIT_DEPTH,
                "covered_with" to covered.data["item"],
                "position" to cell(live.feetCell()),
                "next" to "dig sideways away from the pit (dig_forward) and surface somewhere else, or wait for the mob to leave",
            ),
        )
    }

    /** Jumps and places a block under the feet, [COLUMN_HEIGHT] times, ending on top of a one-wide column. */
    private suspend fun buildColumn(): Outcome {
        var built = 0
        repeat(COLUMN_HEIGHT) {
            val base = live.feetCell()
            val block = live.regions.blockCount().maxByOrNull { it.value }?.key
                ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "ran out of blocks after $built", mapOf("height" to built))
            val lease = live.body.acquire("column") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with another action", mapOf("height" to built))
            var risen = false
            try {
                lease.input = InputState(jump = true)
                val until = System.nanoTime() + 900_000_000L
                while (System.nanoTime() < until) {
                    if (live.body.state.position.y >= base.y + 0.5) { risen = true; break }
                    delay(15)
                }
            } finally {
                lease.release("jumped")
            }
            if (!risen) return Outcome.fail(FailureReason.NO_EFFECT, "could not jump high enough to place a block under the feet", mapOf("height" to built))
            val placed = live.interaction.place(base, block, null, false, null)
            if (!placed.ok) return Outcome.fail(FailureReason.NO_EFFECT, "could not place a block under the feet at level ${built + 1}: ${placed.detail}", mapOf("height" to built))
            built++
            val until = System.nanoTime() + 1_500_000_000L
            while (live.feetCell().y <= base.y && System.nanoTime() < until) delay(50)
            delay(150)
        }
        return Outcome.done(mapOf("height" to built, "top" to cell(live.feetCell())))
    }

    companion object {
        const val HIT_THEN_RUN = "hit_if_weapon_then_run"
        const val RUN_AWAY = "run_away"
        const val CALL_FOR_HELP = "call_for_help"
        const val BUILD_WALL = "build_wall"
        const val DIG_AND_HIDE = "dig_and_hide"
        const val BUILD_COLUMN = "build_column"

        val STRATEGIES = listOf(HIT_THEN_RUN, RUN_AWAY, CALL_FOR_HELP, BUILD_WALL, DIG_AND_HIDE, BUILD_COLUMN)

        private val ALIASES = mapOf("build_a_wall" to BUILD_WALL, "build_a_column" to BUILD_COLUMN, "hit_then_run" to HIT_THEN_RUN)

        /** Lower case with underscores, so "hit-if-weapon-then-run" and "call for help" are accepted. */
        fun normalize(raw: String): String = raw.trim().lowercase().replace('-', '_').replace(' ', '_').let { ALIASES[it] ?: it }

        private val WEAK = listOf("zombie", "spider", "skeleton")
        private val HORIZONTAL = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        private const val FAR_SECONDS = 5.0
        private const val STEP_BACK_SECONDS = 0.7
        private const val HELP_RADIUS = 40.0
        private const val HELP_COOLDOWN_NANOS = 20_000_000_000L
        private const val WALL_TIMEOUT = 10.0
        private const val PIT_DEPTH = 3
        private const val COLUMN_HEIGHT = 6
    }
}
