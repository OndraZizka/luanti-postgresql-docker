package ch.zizka.luanti.avatar.control

import ch.zizka.luanti.avatar.protocol.command.KeyBits

/**
 * What the avatar is holding down right now. The tick loop repeats it in every PLAYERPOS, because the server
 * derives `get_player_control()` from it: a bow charges only while [place] stays true across packets.
 */
data class InputState(
    val moving: Boolean = false,
    /** Movement heading relative to yaw in radians: 0 forward, +pi/2 right. */
    val moveAngle: Float = 0f,
    val jump: Boolean = false,
    val sneak: Boolean = false,
    val aux1: Boolean = false,
    val dig: Boolean = false,
    val place: Boolean = false,
    val zoom: Boolean = false,
) {
    fun keyBits(): Int = KeyBits.directions(moveAngle, moving) or
        bit(jump, KeyBits.JUMP) or
        bit(sneak, KeyBits.SNEAK) or
        bit(aux1, KeyBits.AUX1) or
        bit(dig, KeyBits.DIG) or
        bit(place, KeyBits.PLACE) or
        bit(zoom, KeyBits.ZOOM)

    private fun bit(pressed: Boolean, mask: Int) = if (pressed) mask else 0
}
