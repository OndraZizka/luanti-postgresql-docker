package ch.zizka.luanti.avatar.skills.impl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HeightMapTest {
    @Test
    fun `zero, uppercase above and lowercase below`() {
        assertEquals('0', HeightMap.char(0))
        assertEquals('A', HeightMap.char(1))
        assertEquals('C', HeightMap.char(3))
        assertEquals('Z', HeightMap.char(26))
        assertEquals('a', HeightMap.char(-1))
        assertEquals('b', HeightMap.char(-2))
        assertEquals('z', HeightMap.char(-26))
    }

    @Test
    fun `big differences are clamped and every delta round trips`() {
        assertEquals('Z', HeightMap.char(200))
        assertEquals('z', HeightMap.char(-200))
        for (d in -26..26) assertEquals(d, HeightMap.delta(HeightMap.char(d)))
        assertNull(HeightMap.delta(HeightMap.UNKNOWN))
    }
}
