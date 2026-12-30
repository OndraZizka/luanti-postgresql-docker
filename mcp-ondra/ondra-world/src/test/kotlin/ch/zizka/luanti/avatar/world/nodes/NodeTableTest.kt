package ch.zizka.luanti.avatar.world.nodes

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.protocol.defs.NodeDefParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class NodeTableTest {
    @Test
    fun `indexes definitions by id and name and includes builtins`() {
        val table = NodeTable(listOf(NodeDef(42, "mcl_core:stone", walkable = true)))
        assertEquals("mcl_core:stone", table[42]!!.name)
        assertEquals(42, table.idOf("mcl_core:stone"))
        assertEquals(42, table.byName("mcl_core:stone")!!.id)
        assertEquals("air", table[NodeDefParser.AIR]!!.name)
        assertEquals("ignore", table[NodeDefParser.IGNORE]!!.name)
        assertNotNull(table[NodeDefParser.UNKNOWN])
    }
}
