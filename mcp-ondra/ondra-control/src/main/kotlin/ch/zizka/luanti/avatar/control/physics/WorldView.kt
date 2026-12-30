package ch.zizka.luanti.avatar.control.physics

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.world.geometry.NodePos

/**
 * Read-only view of the nodes currently known to the avatar.
 *
 * A null result means that the node is not loaded, not that it is air. Physics treats unknown nodes as solid;
 * planners may treat them as unexplored frontiers.
 */
interface WorldView {
    fun node(pos: NodePos): NodeDef?
}
