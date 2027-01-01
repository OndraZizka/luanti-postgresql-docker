package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DigPatternsTest {
    @Test
    fun `three digs up in a line suggest a dig_region above with the coordinates`() {
        val p = DigPatterns()
        assertNull(p.dug(NodePos(5, 10, 5)))
        assertNull(p.dug(NodePos(5, 11, 5)))
        val hint = p.dug(NodePos(5, 12, 5))
        assertNotNull(hint)
        assertTrue("dig_region x1=5 y1=13 z1=5 x2=5 y2=16 z2=5" in hint, hint)
        assertTrue("column_below" in hint)
    }

    @Test
    fun `scattered digs give no suggestion`() {
        val p = DigPatterns()
        p.dug(NodePos(0, 0, 0)); p.dug(NodePos(3, 0, 0))
        assertNull(p.dug(NodePos(3, 5, 1)))
    }

    @Test
    fun `short columns in a row suggest a shaft`() {
        var t = 0L
        val p = DigPatterns { t }
        assertNull(p.column(1, NodePos(1, 2, 3))); t += 1000
        assertNull(p.column(2, NodePos(1, 2, 3))); t += 1000
        val hint = p.column(1, NodePos(1, 2, 3))
        assertNotNull(hint)
        assertTrue("y1=4" in hint && "y2=7" in hint, hint)
        assertNull(p.column(4, NodePos(1, 2, 3)))
    }
}
