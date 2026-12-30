package ch.zizka.luanti.avatar.protocol.command

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min

/**
 * The `keyPressed` word of PLAYERPOS and INTERACT, as in `PlayerControl::getKeysPressed()`.
 * The server derives `get_player_control()` from it, so a bow only charges while [PLACE] stays set.
 */
object KeyBits {
    const val FORWARD = 1 shl 0
    const val BACKWARD = 1 shl 1
    const val LEFT = 1 shl 2
    const val RIGHT = 1 shl 3
    const val JUMP = 1 shl 4
    const val AUX1 = 1 shl 5
    const val SNEAK = 1 shl 6
    const val DIG = 1 shl 7
    const val PLACE = 1 shl 8
    const val ZOOM = 1 shl 9

    private const val ANGULAR_THRESHOLD = 3.0 / 8.0 * PI

    /**
     * Direction bits for a movement [angle] in radians (0 = forward, +pi/2 = right, as `atan2(right, forward)`).
     * Diagonals set two bits because each direction accepts angles within 3/8 pi.
     */
    fun directions(angle: Float, moving: Boolean): Int {
        if (!moving) return 0
        return bitIf(angle, 0.0, FORWARD) or
            bitIf(angle, PI, BACKWARD) or
            bitIf(angle, -PI / 2, LEFT) or
            bitIf(angle, PI / 2, RIGHT)
    }

    private fun bitIf(angle: Float, direction: Double, bit: Int): Int {
        val diff = abs(angle - direction)
        return if (min(diff, 2 * PI - diff) <= ANGULAR_THRESHOLD) bit else 0
    }
}
