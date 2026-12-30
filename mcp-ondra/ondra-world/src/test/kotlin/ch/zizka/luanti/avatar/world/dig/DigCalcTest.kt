package ch.zizka.luanti.avatar.world.dig

import ch.zizka.luanti.avatar.protocol.defs.GroupCap
import ch.zizka.luanti.avatar.protocol.defs.ToolCapabilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DigCalcTest {
    private fun tool(group: String, maxLevel: Int, times: Map<Int, Float>) =
        ToolCapabilities(1f, 0, mapOf(group to GroupCap(20, maxLevel, times)), emptyMap())

    private val pick = tool("pickaxey", 4, mapOf(1 to 2.0f, 2 to 1.0f))
    private val hand = tool("handy", 1, mapOf(1 to 0.5f))

    @Test
    fun `picks the rating's time`() {
        val p = DigCalc.params(mapOf("pickaxey" to 1), pick)
        assertTrue(p.diggable)
        assertEquals("pickaxey", p.mainGroup)
        // level diff 4 > 1 divides the time
        assertEquals(0.5, p.seconds, 1e-9)
    }

    @Test
    fun `a node above the tool level is not diggable`() {
        assertFalse(DigCalc.params(mapOf("pickaxey" to 1, "level" to 5), pick).diggable)
    }

    @Test
    fun `no matching group means not diggable`() {
        assertFalse(DigCalc.params(mapOf("shovely" to 1), pick).diggable)
        assertFalse(DigCalc.params(mapOf("pickaxey" to 3), pick).diggable)
    }

    @Test
    fun `dig_immediate has fixed times unless the tool declares it`() {
        assertEquals(0.5, DigCalc.params(mapOf("dig_immediate" to 2), pick).seconds)
        assertEquals(0.0, DigCalc.params(mapOf("dig_immediate" to 3), pick).seconds)
    }

    @Test
    fun `falls back to the hand when the tool cannot dig`() {
        val groups = mapOf("handy" to 1)
        val p = DigCalc.best(groups, pick, hand)
        assertTrue(p.diggable)
        assertEquals("handy", p.mainGroup)
        assertFalse(DigCalc.best(mapOf("pickaxey" to 1), null, hand).diggable)
    }
}
