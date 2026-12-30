package ch.zizka.luanti.avatar.control

import ch.zizka.luanti.avatar.protocol.command.KeyBits
import kotlin.test.Test
import kotlin.test.assertEquals

class InputStateTest {
    @Test
    fun `standing still sends no keys`() {
        assertEquals(0, InputState().keyBits())
    }

    @Test
    fun `charging a bow while walking forward`() {
        val input = InputState(moving = true, place = true)
        assertEquals(KeyBits.FORWARD or KeyBits.PLACE, input.keyBits())
    }

    @Test
    fun `action keys combine`() {
        val input = InputState(jump = true, sneak = true, dig = true)
        assertEquals(KeyBits.JUMP or KeyBits.SNEAK or KeyBits.DIG, input.keyBits())
    }
}
