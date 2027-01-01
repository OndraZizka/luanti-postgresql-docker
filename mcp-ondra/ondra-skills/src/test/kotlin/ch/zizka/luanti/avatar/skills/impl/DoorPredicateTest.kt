package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.defs.Box
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DoorPredicateTest {
    private fun door(name: String, vararg groups: Pair<String, Int>) =
        NodeDef(9, name, groups = mapOf(*groups), walkable = true, collisionBoxes = listOf(Box.FULL))

    @Test
    fun `a wooden door is a route step, an iron or copper door is a wall`() {
        assertTrue(Movement.IS_DOOR(door("mcl_doors:door_oak_b_1", "door" to 1)))
        assertTrue(Movement.IS_DOOR(door("mcl_fences:oak_fence_gate", "fence_gate" to 1)))
        assertFalse(Movement.IS_DOOR(door("mcl_copper:door_oxidized_b_1", "door" to 1, "door_iron" to 1)))
        assertFalse(Movement.IS_DOOR(door("mcl_doors:door_iron_b_1", "door" to 1, "door_iron" to 1)))
    }
}
