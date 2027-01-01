package ch.zizka.luanti.avatar.skills.impl

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class CubeBitmapTest {
    @Test
    fun `cell width grows with the column height`() {
        assertEquals(1, CubeBitmap.cellWidth(5))
        assertEquals(2, CubeBitmap.cellWidth(6))
        assertEquals(9, CubeBitmap.cellWidth(49))
    }

    @Test
    fun `an empty column is all zeros and a full column round trips`() {
        assertEquals("0000000", CubeBitmap.encodeColumn(BooleanArray(7), 7))
        val bits = BooleanArray(49) { it % 3 != 0 }
        val w = CubeBitmap.cellWidth(49)
        assertContentEquals(bits, CubeBitmap.decodeColumn(CubeBitmap.encodeColumn(bits, w), 49))
    }

    @Test
    fun `digits follow 0-9 a-z A-Z`() {
        assertEquals("1", CubeBitmap.encodeColumn(booleanArrayOf(true), 1))
        assertEquals("a", CubeBitmap.encodeColumn(booleanArrayOf(false, true, false, true), 1))   // 10
        assertEquals("A", CubeBitmap.encodeColumn(BooleanArray(6) { it == 2 || it == 5 }, 1))   // 4 + 32 = 36
    }
}
