package ch.zizka.luanti.avatar.control.path

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.control.physics.PlayerBodyState
import ch.zizka.luanti.avatar.control.physics.PlayerPhysics
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/** Per-tick command emitted by [PathFollower]. */
data class FollowOutput(
    val input: InputState,
    val yawDegrees: Double,
    val done: Boolean,
    val stuck: Boolean,
    val arrived: Boolean,
    val reachedFrontier: Boolean = false,
)

/**
 * Pure-logic waypoint steering and progress monitor.
 *
 * [physics] is retained as the shared control component for API composition; this follower only emits inputs and
 * does not advance the body itself.
 */
class PathFollower(
    private val path: PathResult,
    @Suppress("unused") private val physics: PlayerPhysics = PlayerPhysics(),
    private val tolerance: Double = 0.3,
    private val stuckAfterSeconds: Double = 1.5,
) {
    private var waypointIndex = 0
    private var bestDistance = Double.POSITIVE_INFINITY
    private var withoutProgress = 0.0
    private var finished = false
    private var stuck = false

    init {
        require(tolerance > 0.0)
        require(stuckAfterSeconds > 0.0)
    }

    /** Choose input and heading for the next physics tick. */
    fun tick(bodyState: PlayerBodyState, dt: Double): FollowOutput {
        if (finished || stuck) return stoppedOutput(stuck)
        if (path.waypoints.isEmpty()) {
            finished = true
            return stoppedOutput(false, arrived = path.complete)
        }

        while (waypointIndex < path.waypoints.size) {
            val target = path.waypoints[waypointIndex]
            val distance = horizontalDistance(bodyState, target)
            val verticalDistance = abs(bodyState.position.y - (target.y - 0.5))
            if (distance <= tolerance && verticalDistance <= max(0.35, tolerance) && bodyState.onGround) {
                waypointIndex++
                bestDistance = Double.POSITIVE_INFINITY
                withoutProgress = 0.0
                continue
            }
            break
        }

        if (waypointIndex >= path.waypoints.size) {
            finished = true
            return stoppedOutput(false, arrived = path.complete)
        }

        val target = path.waypoints[waypointIndex]
        val distance = horizontalDistance(bodyState, target)
        if (distance + 0.02 < bestDistance) {
            bestDistance = distance
            withoutProgress = 0.0
        } else {
            withoutProgress += max(0.0, dt)
        }
        if (withoutProgress >= stuckAfterSeconds) {
            stuck = true
            return stoppedOutput(true)
        }

        val dx = target.x - bodyState.position.x
        val dz = target.z - bodyState.position.z
        val yaw = Math.toDegrees(atan2(-dx, dz))
        val plan = path.jumps[target]
        val jump = if (plan != null) {
            // A jump over a gap: keep walking towards the landing and leave the ground at the edge of the takeoff cell.
            val along = (bodyState.position.x - plan.takeoff.x) * plan.dirX + (bodyState.position.z - plan.takeoff.z) * plan.dirZ
            along >= JUMP_EDGE && along < JUMP_EDGE + 0.4 && bodyState.onGround
        } else {
            val higher = target.y - 0.5 > bodyState.position.y + 0.25
            higher && bodyState.onGround
        }
        val input = InputState(moving = true, jump = jump)
        return FollowOutput(input, yaw, false, false, false, path.reachedFrontier)
    }

    private fun horizontalDistance(state: PlayerBodyState, target: NodePos) =
        hypot(target.x - state.position.x, target.z - state.position.z)

    private fun stoppedOutput(isStuck: Boolean, arrived: Boolean = false): FollowOutput {
        val done = isStuck || arrived || path.failureReason != null ||
            (finished && (path.complete || path.reachedFrontier))
        return FollowOutput(
            input = InputState(),
            yawDegrees = 0.0,
            done = done,
            stuck = isStuck,
            arrived = arrived,
            reachedFrontier = path.reachedFrontier,
        )
    }

    private fun abs(value: Double) = kotlin.math.abs(value)

    private companion object {
        /** Distance past the takeoff cell centre at which a gap jump starts (the cell edge is at 0.5). */
        const val JUMP_EDGE = 0.55
    }
}
