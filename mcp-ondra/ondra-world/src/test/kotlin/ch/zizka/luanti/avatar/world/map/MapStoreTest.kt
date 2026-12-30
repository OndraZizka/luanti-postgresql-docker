package ch.zizka.luanti.avatar.world.map

import ch.zizka.luanti.avatar.world.geometry.BlockPos
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MapStoreTest {
    private fun block(pos: BlockPos, fill: Int = 0): MapBlock = MapBlock(
        pos,
        ShortArray(NODES_PER_BLOCK) { fill.toShort() },
        ByteArray(NODES_PER_BLOCK),
        ByteArray(NODES_PER_BLOCK),
    )

    @Test
    fun `node index is z times 256 plus y times 16 plus x`() {
        assertEquals(0, NodePos(0, 0, 0).indexInBlock)
        assertEquals(1, NodePos(1, 0, 0).indexInBlock)
        assertEquals(16, NodePos(0, 1, 0).indexInBlock)
        assertEquals(256, NodePos(0, 0, 1).indexInBlock)
        assertEquals(4095, NodePos(15, 15, 15).indexInBlock)
    }

    @Test
    fun `negative coordinates floor towards the lower block`() {
        val pos = NodePos(-1, -16, -17)
        assertEquals(BlockPos(-1, -1, -2), pos.block)
        assertEquals((15 * 16 + 0) * 16 + 15, pos.indexInBlock)
    }

    @Test
    fun `positions from the wire are divided by BS and rounded to node centres`() {
        val p = Vec3d.fromWire(105f, -4f, 0f)
        assertEquals(10.5, p.x)
        assertEquals(NodePos(11, 0, 0), p.toNodePos())
        assertEquals(NodePos(-11, 0, 0), Vec3d(-10.5, 0.0, 0.0).toNodePos()) // half away from zero
    }

    @Test
    fun `missing block means unknown, not air`() {
        val store = MapStore()
        assertNull(store.node(NodePos(0, 0, 0)))
        assertFalse(store.setNode(NodePos(0, 0, 0), MapNode(1, 0, 0)))
        assertEquals(0, store.blockCount)
    }

    @Test
    fun `setNode replaces only the touched node`() {
        val store = MapStore()
        val before = block(BlockPos(0, 0, 0), fill = 7)
        store.put(before)

        assertTrue(store.setNode(NodePos(3, 2, 1), MapNode(content = 300, param1 = 15, param2 = 4)))

        assertEquals(MapNode(300, 15, 4), store.node(NodePos(3, 2, 1)))
        assertEquals(MapNode(7, 0, 0), store.node(NodePos(4, 2, 1)))
        assertEquals(MapNode(7, 0, 0), before.node(NodePos(3, 2, 1).indexInBlock)) // old snapshot untouched
    }
}
