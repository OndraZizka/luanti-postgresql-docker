package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.control.path.PathFollower
import ch.zizka.luanti.avatar.control.path.PathResult
import ch.zizka.luanti.avatar.control.path.Pathfinder
import ch.zizka.luanti.avatar.control.runtime.Drive
import ch.zizka.luanti.avatar.control.runtime.Lease
import ch.zizka.luanti.avatar.control.runtime.TickController
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Walking, facing and holding keys. Everything that moves the avatar takes the body's lease first. */
class Movement(private val live: Live) {
    private val pathfinder = Pathfinder()
    private val body get() = live.body

    private fun deadOrNull(): Outcome? =
        if (live.data.avatar.link == LinkState.DEAD || live.data.avatar.hp <= 0) Outcome.fail(FailureReason.DEAD, "the avatar is dead; call respawn") else null

    private fun busy(): Outcome = Outcome.fail(
        FailureReason.BUSY,
        "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it) (${body.holder?.owner}); call stop, or retry with preempt",
    )

    private fun passable(p: NodePos): Boolean = live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { !it.walkable && !it.isLiquid } ?: false

    private fun solidAt(p: NodePos): Boolean = live.session.map.node(p)?.let { live.data.nodes[it.content] }?.walkable ?: false

    private fun standable(p: NodePos) = passable(p) && passable(p.offset(0, 1, 0)) && solidAt(p.offset(0, -1, 0))

    /**
     * Goal cell: where the feet should be. A solid target means "stand on top of it", and a cell nobody can stand in
     * slides to the nearest standable cell in the same column, so a slightly wrong y still gets the avatar there.
     */
    private fun resolveGoal(target: NodePos): NodePos {
        if (standable(target)) return target
        if (solidAt(target)) return resolveGoal(target.offset(0, 1, 0)).takeIf { standable(it) } ?: target.offset(0, 1, 0)
        for (d in 1..GOAL_SEARCH_RADIUS) {
            for (c in listOf(target.offset(0, -d, 0), target.offset(0, d, 0))) if (standable(c)) return c
        }
        return target
    }

    /**
     * A goal in space the server has not sent yet: pick loaded standable ground in its direction, so walking there
     * makes the server stream the blocks beyond it. Null when no ground leads that way.
     */
    private fun exploreStep(goal: NodePos): NodePos? {
        val me = live.feetCell()
        val dx = (goal.x - me.x).toDouble()
        val dz = (goal.z - me.z).toDouble()
        val dist = hypot(dx, dz)
        if (dist < 1.0) return null
        var step = minOf(dist, EXPLORE_STEP.toDouble())
        while (step >= 3.0) {
            val cx = me.x + (dx / dist * step).toInt()
            val cz = me.z + (dz / dist * step).toInt()
            var best: NodePos? = null
            var bestScore = Double.MAX_VALUE
            for (ox in -3..3) for (oz in -3..3) for (y in me.y + 6 downTo me.y - 8) {
                val c = NodePos(cx + ox, y, cz + oz)
                if (!standable(c)) continue
                val score = hypot((goal.x - c.x).toDouble(), (goal.z - c.z).toDouble()) + abs(c.y - me.y) * 0.5
                if (score < bestScore) { bestScore = score; best = c }
            }
            if (best != null) return best
            step -= 3.0
        }
        return null
    }

    /** Waits for the avatar to land; planning from mid-air has no valid start. */
    private suspend fun settle() {
        var waited = 0
        while (!body.state.onGround && waited < 40) {
            delay(50)
            waited++
        }
    }

    suspend fun goto(target: NodePos, tolerance: Double, timeoutSeconds: Double, preempt: Boolean, progress: Progress, digThrough: Boolean = false): Outcome {
        deadOrNull()?.let { return it }
        if (digThrough) {
            val plain = goto(target, tolerance, minOf(timeoutSeconds, 20.0), preempt, progress, false)
            if (plain.ok || plain.reason != FailureReason.UNREACHABLE) return plain
            return tunnel(target, tolerance, timeoutSeconds, progress)
        }
        val lease = body.acquire("goto", preempt) ?: return busy()
        val goal = resolveGoal(target)
        val started = System.nanoTime()
        var replans = 0
        var lastReport = 0L
        var framesStuck = 0
        var unstick = 0
        val avoid = HashSet<NodePos>()
        val doorTries = HashMap<NodePos, Int>()
        val openedDoors = LinkedHashSet<NodePos>()
        var lastPath: PathResult? = null
        try {
            val result = withTimeoutOrNull((timeoutSeconds * 1000).toLong()) {
                while (true) {
                    if (live.data.avatar.link == LinkState.DEAD) return@withTimeoutOrNull Outcome.fail(FailureReason.DEAD, "died while walking")
                    settle()
                    if (arrived(goal, tolerance)) return@withTimeoutOrNull arrivedOutcome(lastPath?.doors, openedDoors)
                    var subGoal = goal
                    var path = planTo(goal, avoid)
                    if (!path.complete && path.waypoints.isEmpty()) {
                        // No route over what we know and no frontier to head for: walk towards the goal over loaded ground.
                        val step = exploreStep(goal)
                        if (step != null) {
                            subGoal = step
                            path = pathfinder.findPath(live.feetCell(), step, live.world, strict = true, maxExpansions = 15_000, avoid = avoid, openable = IS_DOOR)
                        }
                    }
                    lastPath = path
                    if (path.waypoints.isEmpty() && !path.complete && path.failureReason?.name == "BLOCKED_START" && unstick++ < 6) {
                        // Hovering over something the map says is not floor (a plant, a half-loaded block), or wedged in a fence or
                        // a doorway: hop in place first, then try to walk out in each of the four directions while jumping.
                        if (unstick <= 2) {
                            lease.input = InputState(jump = true)
                            delay(350)
                        } else {
                            body.face(((unstick - 3) % 4) * 90.0, 0.0)
                            lease.input = InputState(moving = true, jump = true)
                            delay(600)
                        }
                        lease.input = InputState()
                        delay(450)
                        continue
                    }
                    if (path.waypoints.isEmpty() && !path.complete) {
                        return@withTimeoutOrNull Outcome.fail(
                            FailureReason.UNREACHABLE,
                            "no walkable route to ${cell(goal)} (${path.failureReason}); the area may be unexplored, walled off, or the goal blocked" + startDiagnosis(path),
                            mapOf("position" to cell(live.feetCell()), "hp" to live.data.avatar.hp),
                        )
                    }
                    val end = followSegment(lease, path, goal, tolerance, started, progress) { lastReport = it }
                    when (end) {
                        "arrived" -> if (subGoal == goal || arrived(goal, tolerance)) return@withTimeoutOrNull arrivedOutcome(lastPath?.doors, openedDoors)
                        "stuck" -> {
                            val door = lastPath?.doors?.firstOrNull { d ->
                                val me = body.state.position
                                hypot(d.x - me.x, d.z - me.z) <= 2.6 && abs(d.y - live.feetCell().y) <= 2 && doorTries.getOrDefault(d, 0) < 2
                            }
                            if (door != null) {
                                // Stuck beside a door of the route: it is probably closed (its state is not visible to us), so toggle it and walk on.
                                doorTries.merge(door, 1, Int::plus)
                                openedDoors += door
                                live.interaction.interact(door, false, null)
                                delay(500)
                                continue
                            }
                            framesStuck++
                            // Whatever we bumped into is not what the map says: keep the next steps of that route out of the next plan.
                            val me = body.state.position
                            lastPath?.waypoints?.firstOrNull { hypot(it.x - me.x, it.z - me.z) in 0.7..2.5 && abs(it.y - live.feetCell().y) <= 1 }?.let { avoid += it }
                            if (framesStuck > MAX_STUCK) return@withTimeoutOrNull Outcome.fail(FailureReason.UNREACHABLE, "kept getting stuck on the way to ${cell(goal)}", mapOf("position" to cell(live.feetCell())))
                            jiggle(lease)
                        }
                        "frontier" -> {
                            replans++
                            delay(FRONTIER_WAIT_MILLIS) // let the server stream the blocks we just turned towards
                        }
                        "released", "preempted" -> return@withTimeoutOrNull Outcome.fail(FailureReason.CANCELLED, "movement was cancelled")
                        else -> delay(100)
                    }
                    if (replans > MAX_REPLANS) return@withTimeoutOrNull Outcome.fail(FailureReason.UNREACHABLE, "explored towards ${cell(goal)} but never found a way", mapOf("position" to cell(live.feetCell())))
                }
                @Suppress("UNREACHABLE_CODE") null
            }
            return result ?: Outcome.fail(
                FailureReason.TIMEOUT, "did not reach ${cell(goal)} within ${timeoutSeconds.toInt()} s",
                mapOf("arrived" to false, "position" to cell(live.feetCell()), "hp" to live.data.avatar.hp, "distance_left" to round1(distanceTo(goal))),
            )
        } finally {
            lease.release("goto ended")
        }
    }

    /** Plans through diggable blocks and clears each flagged cell before stepping into it. */
    private suspend fun tunnel(goal: NodePos, tolerance: Double, timeoutSeconds: Double, progress: Progress): Outcome {
        val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        var dug = 0
        repeat(14) {
            settle()
            if (arrived(goal, tolerance)) return arrivedOutcome()
            // Long digs explode the search space: tunnel towards the goal in legs of at most 14 nodes.
            val here = live.feetCell()
            val d = hypot((goal.x - here.x).toDouble(), (goal.z - here.z).toDouble())
            // Legs of at most 14 nodes sideways and 4 up or down, so a climb of 12 nodes becomes a staircase of legs.
            val dy = (goal.y - here.y).coerceIn(-4, 4)
            val ratio = if (d < 1.0) 0.0 else minOf(d, 14.0) / d
            val leg = if (d <= 14.0 && abs(goal.y - here.y) <= 4) goal
            else NodePos(here.x + ((goal.x - here.x) * ratio).roundToInt(), here.y + dy, here.z + ((goal.z - here.z) * ratio).roundToInt())
            var path = pathfinder.findPath(
                live.feetCell(), leg, live.world, strict = false, maxExpansions = 40_000,
                breakable = { _, def -> if (def.diggable && !def.isLiquid) 3.0 else null },
            )
            if (path.waypoints.isEmpty() && path.failureReason?.name == "BLOCKED_GOAL") {
                // The leg end sits in a bad cell (inside a tree, over air): try a cell a little higher or lower.
                for (shift in listOf(1, -1, 2)) {
                    val alt = pathfinder.findPath(
                        live.feetCell(), leg.offset(0, shift, 0), live.world, strict = false, maxExpansions = 40_000,
                        breakable = { _, def -> if (def.diggable && !def.isLiquid) 3.0 else null },
                    )
                    if (alt.waypoints.isNotEmpty()) { path = alt; break }
                }
            }
            if (path.waypoints.isEmpty()) {
                return Outcome.fail(FailureReason.UNREACHABLE, "no route to ${cell(goal)} even through diggable blocks (${path.failureReason})", mapOf("position" to cell(live.feetCell()), "blocks_dug" to dug))
            }
            for ((i, w) in path.waypoints.withIndex()) {
                if (System.nanoTime() > end) return Outcome.fail(FailureReason.TIMEOUT, "ran out of time tunnelling", mapOf("position" to cell(live.feetCell()), "blocks_dug" to dug))
                if (live.data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "died while tunnelling")
                if (path.digFlags.getOrElse(i) { false }) {
                    for (c in listOf(w, w.offset(0, 1, 0), w.offset(0, 2, 0))) {
                        val def = live.session.map.node(c)?.let { live.data.nodes[it.content] }
                        if (def != null && def.walkable && def.diggable) {
                            if (live.interaction.dig(c, 15.0, null, false).ok) dug++
                        }
                    }
                }
                progress.report("tunnelling: step ${i + 1} of ${path.waypoints.size}, $dug blocks dug")
                val step = goto(w, 0.6, 12.0, false, Progress.NONE, false)
                if (!step.ok) return@repeat
            }
            if (arrived(goal, tolerance)) return arrivedOutcome()
        }
        return Outcome.fail(FailureReason.UNREACHABLE, "could not tunnel to ${cell(goal)}", mapOf("position" to cell(live.feetCell()), "blocks_dug" to dug))
    }

    /** For a blocked start: what is in the avatar's own cells, so the caller can dig or step out. */
    private fun startDiagnosis(path: PathResult): String {
        if (path.failureReason?.name != "BLOCKED_START") return ""
        val f = live.feetCell()
        fun n(p: NodePos) = live.nodeName(p) ?: "unloaded"
        return ". Your cells: feet ${n(f)}, head ${n(f.offset(0, 1, 0))}, below ${n(f.offset(0, -1, 0))}; you may be walled in: dig the solid neighbour or jump out"
    }

    /** Strict route over known ground first; failing that, an optimistic one that may cross unexplored space. */
    private fun planTo(goal: NodePos, avoid: Collection<NodePos>): PathResult {
        // Walks stay near the surface: a route may not dive more than MAX_DIVE below the lower of start and goal (no detours through caves).
        val minY = minOf(live.feetCell().y, goal.y) - MAX_DIVE
        val limited = planWith(goal, avoid, minY)
        if (limited.complete || limited.waypoints.isNotEmpty()) return limited
        return planWith(goal, avoid, null)
    }

    private fun planWith(goal: NodePos, avoid: Collection<NodePos>, minY: Int?): PathResult {
        val strict = pathfinder.findPath(live.feetCell(), goal, live.world, strict = true, maxExpansions = 15_000, avoid = avoid, openable = IS_DOOR, minY = minY)
        if (strict.complete) return strict
        val loose = pathfinder.findPath(live.feetCell(), goal, live.world, strict = false, maxExpansions = 8_000, avoid = avoid, openable = IS_DOOR, minY = minY)
        if (loose.complete || loose.failureReason?.name != "EXPANSION_LIMIT") return loose
        // A far goal: search again with a much larger budget before giving up.
        return pathfinder.findPath(live.feetCell(), goal, live.world, strict = false, maxExpansions = 60_000, avoid = avoid, openable = IS_DOOR, minY = minY)
    }

    private fun distanceTo(goal: NodePos): Double {
        val p = body.state.position
        return hypot(hypot(p.x - goal.x, p.z - goal.z), p.y - (goal.y - 0.5))
    }

    private fun arrived(goal: NodePos, tolerance: Double): Boolean {
        val p = body.state.position
        val horizontal = hypot(p.x - goal.x, p.z - goal.z)
        return horizontal <= tolerance.coerceAtLeast(0.6) && abs(p.y - (goal.y - 0.5)) <= 1.2 && body.state.onGround
    }

    private fun arrivedOutcome(doors: List<NodePos>? = null, opened: Collection<NodePos> = emptyList()) = Outcome.done(
        buildMap {
            put("arrived", true); put("position", cell(live.feetCell())); put("hp", live.data.avatar.hp)
            if (!doors.isNullOrEmpty()) put("route_doors", doors.map { cell(it) })
            if (opened.isNotEmpty()) put("doors_toggled", opened.map { cell(it) })
        },
    )

    private suspend fun followSegment(
        lease: Lease,
        path: PathResult,
        goal: NodePos,
        tolerance: Double,
        started: Long,
        progress: Progress,
        reported: (Long) -> Unit,
    ): String {
        val segmentDone = CompletableDeferred<String>()
        val follower = PathFollower(path)
        lease.controller = TickController { state, dt ->
            val out = follower.tick(state, dt)
            val drive = Drive.Go(out.input, out.yawDegrees)
            when {
                segmentDone.isCompleted -> Drive.Go(InputState(), body.yawDegrees)
                out.stuck -> { segmentDone.complete("stuck"); Drive.Go(InputState(), out.yawDegrees) }
                out.arrived || (out.done && path.complete) -> { segmentDone.complete("arrived"); Drive.Go(InputState(), out.yawDegrees) }
                out.done -> { segmentDone.complete(if (path.reachedFrontier || out.reachedFrontier) "frontier" else "done"); Drive.Go(InputState(), out.yawDegrees) }
                else -> drive
            }
        }
        var lastProgress = System.nanoTime()
        while (!segmentDone.isCompleted && !lease.done.isCompleted) {
            delay(100)
            if (System.nanoTime() - lastProgress > 2_000_000_000L) {
                lastProgress = System.nanoTime()
                progress.report("at ${cell(live.feetCell())}, ${round1(distanceTo(goal))} to go")
            }
        }
        lease.controller = null
        return select {
            segmentDone.onAwait { it }
            lease.done.onAwait { it }
        }
    }

    /** A short sideways hop to get out of whatever caught us. */
    private suspend fun jiggle(lease: Lease) {
        lease.input = InputState(moving = true, moveAngle = Math.PI.toFloat() / 2f, jump = true)
        delay(350)
        lease.input = InputState()
    }

    suspend fun lookAt(target: NodePos?, entityId: Int?): Outcome {
        val point: Vec3d = when {
            entityId != null -> live.session.entities[entityId]?.center ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no entity with id $entityId is in view")
            target != null -> Vec3d(target.x.toDouble(), target.y.toDouble(), target.z.toDouble())
            else -> return Outcome.fail(FailureReason.INVALID_ARGUMENT, "give x,y,z or an entity id")
        }
        val (yaw, pitch) = faceFor(live.body.eye(), point)
        body.face(yaw, pitch)
        return Outcome.done(mapOf("looked_at" to true, "yaw" to round1(body.yawDegrees), "pitch" to round1(body.pitchDegrees)))
    }

    suspend fun look(yaw: Double, pitch: Double): Outcome {
        body.face(yaw, pitch)
        return Outcome.done(mapOf("yaw" to round1(body.yawDegrees), "pitch" to round1(body.pitchDegrees)))
    }

    suspend fun holdKeys(keys: Set<String>, seconds: Double): Outcome {
        deadOrNull()?.let { return it }
        val unknown = keys - KEY_NAMES
        if (unknown.isNotEmpty()) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "unknown keys $unknown; use ${KEY_NAMES.sorted()}")
        val s = seconds.coerceIn(0.05, 10.0)
        val lease = body.acquire("hold_keys") ?: return busy()
        val before = cell(live.feetCell())
        try {
            val forward = "forward" in keys
            val back = "back" in keys
            val left = "left" in keys
            val right = "right" in keys
            val moving = forward || back || left || right
            val fx = (if (forward) 1.0 else 0.0) - (if (back) 1.0 else 0.0)
            val rx = (if (right) 1.0 else 0.0) - (if (left) 1.0 else 0.0)
            lease.input = InputState(
                moving = moving, moveAngle = atan2(rx, fx).toFloat(), jump = "jump" in keys, sneak = "sneak" in keys,
                aux1 = "sprint" in keys, dig = "dig" in keys, place = "place" in keys, zoom = "zoom" in keys,
            )
            delay((s * 1000).toLong())
        } finally {
            lease.release("keys released")
        }
        return Outcome.done(mapOf("position_before" to before, "position" to cell(live.feetCell()), "exact_position" to listOf(round2(body.state.position.x), round2(body.state.position.y), round2(body.state.position.z))))
    }

    suspend fun stop(): Outcome {
        val holder = body.holder
        holder?.release("stopped")
        return Outcome.done(mapOf("stopped" to (holder != null), "position" to cell(live.feetCell())))
    }

    suspend fun wait(seconds: Double): Outcome {
        val s = seconds.coerceIn(0.0, 30.0)
        val hp0 = live.data.avatar.hp
        val end = System.nanoTime() + (s * 1e9).toLong()
        var interrupted: String? = null
        while (System.nanoTime() < end) {
            delay(100)
            if (live.data.avatar.hp < hp0) { interrupted = "damage"; break }
            if (live.data.avatar.link == LinkState.OFFLINE) { interrupted = "disconnected"; break }
        }
        return Outcome.done(
            buildMap {
                put("waited_seconds", round1(s - maxOf(0.0, (end - System.nanoTime()) / 1e9)))
                put("connected_for_seconds", (System.currentTimeMillis() - live.connectedAtMillis) / 1000)
                put("hp", live.data.avatar.hp)
                if (interrupted != null) put("interrupted", interrupted)
            },
        )
    }

    fun pathCheck(target: NodePos): Outcome {
        val goal = resolveGoal(target)
        val path = pathfinder.findPath(live.feetCell(), goal, live.world, strict = false, maxExpansions = 30_000)
        val reachable = path.complete
        return Outcome.done(
            mapOf(
                "reachable" to reachable,
                "reaches_unexplored_edge" to path.reachedFrontier,
                "steps" to path.waypoints.size,
                "distance" to round1(distanceTo(goal)),
                "reason" to path.failureReason?.name,
            ),
        )
    }

    companion object {
        const val MAX_DIVE = 5
        /** Doors and fence gates are passable for the route planner; a closed one is opened by interacting with it. */
        val IS_DOOR: (ch.zizka.luanti.avatar.protocol.defs.NodeDef) -> Boolean = { (it.group("door") > 0 && it.group("door_iron") == 0) || it.group("fence_gate") > 0 }   // iron and copper doors only open with redstone: walls for a walker
        private const val GOAL_SEARCH_RADIUS = 6
        private const val EXPLORE_STEP = 18
        private const val MAX_STUCK = 4
        private const val MAX_REPLANS = 40
        private const val FRONTIER_WAIT_MILLIS = 600L
        val KEY_NAMES = setOf("forward", "back", "left", "right", "jump", "sneak", "sprint", "dig", "place", "zoom")

        /** Yaw and pitch (degrees) that point from [eye] at [point]. Yaw 0 faces +z, 90 faces -x; positive pitch looks down. */
        fun faceFor(eye: Vec3d, point: Vec3d): Pair<Double, Double> {
            val dx = point.x - eye.x
            val dy = point.y - eye.y
            val dz = point.z - eye.z
            val yaw = Math.toDegrees(atan2(-dx, dz))
            val pitch = -Math.toDegrees(atan2(dy, hypot(dx, dz)))
            return yaw to pitch
        }
    }
}
