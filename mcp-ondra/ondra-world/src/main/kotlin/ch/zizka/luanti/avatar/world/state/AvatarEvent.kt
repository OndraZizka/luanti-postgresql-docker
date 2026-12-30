package ch.zizka.luanti.avatar.world.state

import ch.zizka.luanti.avatar.world.geometry.Vec3d

/**
 * What happened, pushed as it happens. Every front-end (MCP notifications, the fast stream, in-process reflexes)
 * consumes this one feed, so a new packet handler adds an event here rather than a new callback somewhere.
 */
sealed interface AvatarEvent {
    data class LinkChanged(val link: LinkState) : AvatarEvent

    data class Chat(val sender: String, val message: String) : AvatarEvent

    /** HP went down by [amount] to [hp]. */
    data class Damaged(val amount: Int, val hp: Int) : AvatarEvent

    data object Died : AvatarEvent

    /** The server moved us (MOVE_PLAYER), so any plan that assumed our old position is void. */
    data class Teleported(val position: Vec3d) : AvatarEvent

    data class EntityAppeared(val id: Int, val name: String, val position: Vec3d) : AvatarEvent

    data class EntityGone(val id: Int) : AvatarEvent
}
