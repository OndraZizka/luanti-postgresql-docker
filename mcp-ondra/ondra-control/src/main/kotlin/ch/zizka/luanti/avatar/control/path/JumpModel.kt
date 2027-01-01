package ch.zizka.luanti.avatar.control.path

import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.math.sqrt

/** A planned jump over a gap: take off at [takeoff], leave it in direction ([dirX], [dirZ]) and land on the waypoint this plan belongs to. */
data class JumpPlan(
    val takeoff: NodePos,
    val dirX: Int,
    val dirZ: Int,
    /** Missing nodes between the takeoff and the landing cell. */
    val gap: Int,
    /** Expected success, 0 to 100 (see [JumpModel.successPercent]). */
    val successPercent: Int,
    /** Something deadly or hard to leave (lava, water, a fall deeper than the planner's drop limit) lies under the gap. */
    val hazard: Boolean,
)

/**
 * Reach of a standing or running jump with the stock movement constants (walk 4 nodes/s, jump 6.5, gravity 9.81), measured with
 * [ch.zizka.luanti.avatar.control.physics.PlayerPhysics]: the horizontal distance the body flies from leaving the ground until its feet come down
 * to the level of the landing node top, for a landing [-3..+1] nodes from the takeoff level. A jump up by 2 is beyond the apex (about 1.25).
 */
object JumpModel {
    const val MAX_GAP = 4
    const val MAX_UP = 1
    const val MAX_DOWN = 3
    private const val WALK_SPEED = 4.0
    private const val ACCELERATION = 3.0

    /** Flight distance at full walking speed by landing height difference. */
    private fun flight(dy: Int): Double = when (dy) {
        1 -> 1.80
        0 -> 2.72
        -1 -> 3.24
        -2 -> 3.60
        else -> 3.96
    }

    /** The body leaves the ground when its centre is this far past the takeoff cell centre (the cell edge is at 0.5, and support lasts a bit beyond). */
    private const val TAKEOFF_OFFSET = 0.6

    /** The feet must overlap the landing node: the centre has to come within 0.3 of its near edge. */
    private const val LANDING_REACH = 0.3

    /** Speed after [runway] straight walkable cells behind the takeoff, from a standing start. */
    fun speed(runway: Int): Double = minOf(WALK_SPEED, sqrt(2.0 * ACCELERATION * (runway + 0.5)))

    /** Nodes of slack the jump over [gap] missing nodes to a landing [dy] above the takeoff level has; negative means it falls short. */
    fun marginNodes(gap: Int, dy: Int, runway: Int): Double {
        if (dy > MAX_UP || dy < -MAX_DOWN) return -10.0
        // Tiny gaps at the speed of a standing start need no more than the model says; flight time does not depend on the speed, the distance does.
        val reach = flight(dy) * speed(runway) / WALK_SPEED
        return TAKEOFF_OFFSET + reach - (gap + 0.5 - LANDING_REACH)
    }

    /** 0 (falls short) to 100 (a comfortable margin of 0.6 nodes or more); 50 at a margin of 0.15, 75 at 0.375. */
    fun successPercent(gap: Int, dy: Int, runway: Int): Int =
        (100.0 * (marginNodes(gap, dy, runway) + 0.3) / 0.9).toInt().coerceIn(0, 100)
}
