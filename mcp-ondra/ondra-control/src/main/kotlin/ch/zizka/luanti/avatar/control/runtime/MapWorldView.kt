package ch.zizka.luanti.avatar.control.runtime

import ch.zizka.luanti.avatar.control.physics.WorldView
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.map.MapStore
import ch.zizka.luanti.avatar.world.nodes.NodeTable

/** [WorldView] over the live map and node table; null for blocks not loaded yet and for content ids we have no definition of. */
class MapWorldView(private val map: MapStore, private val nodes: () -> NodeTable) : WorldView {
    override fun node(pos: NodePos): NodeDef? {
        val raw = map.node(pos) ?: return null
        return nodes()[raw.content]
    }
}
