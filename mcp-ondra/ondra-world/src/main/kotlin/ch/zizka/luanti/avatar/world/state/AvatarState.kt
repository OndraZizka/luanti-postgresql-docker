package ch.zizka.luanti.avatar.world.state

import ch.zizka.luanti.avatar.world.geometry.Vec3d

/** Coarse connection status that front-ends care about; the handshake sub-states stay inside the session. */
enum class LinkState { OFFLINE, CONNECTING, LOADING, IN_GAME, DEAD }

/** Immutable snapshot of the avatar itself, cheap to copy and safe to hand to any thread. */
data class AvatarState(
    val link: LinkState = LinkState.OFFLINE,
    val name: String = "",
    val position: Vec3d = Vec3d.ZERO,
    val yawDegrees: Double = 0.0,
    val pitchDegrees: Double = 0.0,
    val hp: Int = 0,
    val breath: Int = 0,
    val selectedSlot: Int = 0,
    val timeOfDay: Int = 0,
)
