package ch.zizka.luanti.avatar.world.nodes

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.protocol.defs.NodeDefParser

/** Node definitions by content id and by name, with the three ids the server never sends pre-registered. */
class NodeTable(defs: Collection<NodeDef>) {
    private val byId = HashMap<Int, NodeDef>()
    private val byName = HashMap<String, NodeDef>()

    init {
        (NodeDefParser.builtins() + defs).forEach {
            byId[it.id] = it
            byName[it.name] = it
        }
    }

    val size: Int get() = byId.size

    operator fun get(id: Int): NodeDef? = byId[id]

    fun byName(name: String): NodeDef? = byName[name]

    val all: Collection<NodeDef> get() = byId.values

    fun idOf(name: String): Int? = byName[name]?.id

    companion object {
        val EMPTY = NodeTable(emptyList())
    }
}
