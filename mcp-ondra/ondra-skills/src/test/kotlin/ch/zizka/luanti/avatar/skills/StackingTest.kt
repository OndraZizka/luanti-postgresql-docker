package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import ch.zizka.luanti.avatar.skills.impl.ChestMove
import ch.zizka.luanti.avatar.skills.impl.planConsolidation
import ch.zizka.luanti.avatar.skills.impl.planStacking
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StackingTest {
    private val max = { name: String -> if (name.contains("pick")) 1 else 64 }

    private fun apply(slots: List<ItemStack?>, moves: List<ch.zizka.luanti.avatar.skills.impl.SlotMove>): List<ItemStack?> {
        val sim = slots.toMutableList()
        for (m in moves) {
            val from = sim[m.from]!!
            val to = sim[m.to]
            sim[m.to] = if (to == null) from.copy(count = m.count) else to.copy(count = to.count + m.count)
            sim[m.from] = if (from.count == m.count) null else from.copy(count = from.count - m.count)
        }
        return sim
    }

    @Test
    fun `partial stacks merge and gaps close`() {
        val slots = listOf(ItemStack("a", 30), null, ItemStack("b", 5), ItemStack("a", 50), null, ItemStack("a", 20))
        val result = apply(slots, planStacking(slots, max))
        assertEquals(listOf(ItemStack("a", 64), ItemStack("a", 36), ItemStack("b", 5)), result.filterNotNull())
        assertTrue(result.dropWhile { it != null }.all { it == null })
    }

    @Test
    fun `tools are packed but never merged`() {
        val slots = listOf(null, ItemStack("pick", 1), ItemStack("pick", 1))
        val result = apply(slots, planStacking(slots, max))
        assertEquals(listOf(ItemStack("pick", 1), ItemStack("pick", 1), null), result)
    }

    @Test
    fun `a tidy list needs no moves`() {
        assertEquals(emptyList(), planStacking(listOf(ItemStack("a", 64), ItemStack("b", 1), null), max))
    }
}

class ConsolidationTest {
    private val max = { name: String -> if (name.contains("pick")) 1 else 64 }

    @Test
    fun `an item type ends up in the chest that holds most of it`() {
        val chests = listOf(
            listOf(ItemStack("a", 40), ItemStack("b", 5), null),
            listOf(ItemStack("b", 50), ItemStack("a", 30), null),
        )
        val moves = planConsolidation(chests, max)
        // a: home 0 (40 > 30): 30 into the 40 stack fills 24, the rest 6 goes to the free slot. b: home 1 (50 > 5).
        assertEquals(
            listOf(ChestMove(1, 1, 0, 0, 24), ChestMove(1, 1, 0, 2, 6), ChestMove(0, 1, 1, 0, 5)),
            moves,
        )
    }

    @Test
    fun `a full home chest leaves the stack where it is`() {
        val chests = listOf(listOf(ItemStack("a", 64), ItemStack("b", 64)), listOf(ItemStack("a", 3), null))
        assertEquals(emptyList(), planConsolidation(chests, max))
    }

    @Test
    fun `tools move whole into a free slot`() {
        val chests = listOf(listOf(ItemStack("pick", 1), null), listOf(ItemStack("pick", 1), null, ItemStack("pick", 1)))
        assertEquals(listOf(ChestMove(0, 0, 1, 1, 1)), planConsolidation(chests, max))
    }
}
