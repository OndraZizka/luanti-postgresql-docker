package ch.zizka.luanti.avatar.world.map

import ch.zizka.luanti.avatar.world.geometry.BlockPos
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.test.Test
import kotlin.test.assertEquals

class MapStoreFindTest {
    @Test
    fun `find searches the node box orders nearest first and applies limit`() {
        val store = MapStore()
        val content = ShortArray(NODES_PER_BLOCK)
        val positions = listOf(NodePos(8, 8, 8), NodePos(9, 8, 8), NodePos(8, 10, 8), NodePos(11, 8, 8), NodePos(12, 8, 8))
        positions.forEach { content[it.indexInBlock] = 5 }
        store.put(MapBlock(BlockPos(0, 0, 0), content, ByteArray(NODES_PER_BLOCK), ByteArray(NODES_PER_BLOCK)))

        val found = store.find(setOf(5), NodePos(8, 8, 8), radius = 3, limit = 2)
        assertEquals(4, found.total) // the node one past radius is excluded
        assertEquals(listOf(NodePos(8, 8, 8), NodePos(9, 8, 8)), found.positions)
        assertEquals(0.0, found.unknownFraction)
    }

    @Test
    fun `find reports the fraction of unreceived blocks in its box`() {
        val store = MapStore()
        store.put(MapBlock(BlockPos(0, 0, 0), ShortArray(NODES_PER_BLOCK), ByteArray(NODES_PER_BLOCK), ByteArray(NODES_PER_BLOCK)))

        val result = store.find(setOf(1), NodePos(0, 0, 0), radius = 16, limit = 10)
        assertEquals(0, result.total)
        assertEquals(emptyList(), result.positions)
        assertEquals(26.0 / 27.0, result.unknownFraction)
    }
}
