package ch.zizka.luanti.avatar.protocol.defs

import ch.zizka.luanti.avatar.protocol.wire.WireReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemInventoryTest {
    @Test
    fun `itemdef v6 reads tool capabilities groups aliases and range`() {
        val defs = ItemDefParser.parse(WireReader(ProtocolFixtures.itemDefPayload()))
        assertEquals("test:pick", defs.resolve("test:older_pick"))
        val pick = defs["test:old_pick"]!!
        assertEquals(ItemType.TOOL, pick.type)
        assertEquals("Test pick", pick.description)
        assertEquals(1, pick.stackMax)
        assertEquals(1, pick.group("pickaxe"))
        assertEquals(5.5f, pick.range)
        assertEquals(1.25f, pick.tool!!.fullPunchInterval)
        assertEquals(2, pick.tool.maxDropLevel)
        assertEquals(30, pick.tool.groupCaps["cracky"]!!.uses)
        assertEquals(mapOf(1 to 2.5f, 2 to 1.25f), pick.tool.groupCaps["cracky"]!!.times)
        assertEquals(4, pick.tool.damageGroups["fleshy"])
        assertNull(defs["missing:item"])
    }

    @Test
    fun `inventory updates merge KeepList and parse width empty quoted name wear and metadata`() {
        val previous = InventoryData.parse(
            "List armor 2\nWidth 1\nItem test:helmet\nEmpty\nEndInventoryList\n" +
                "List main 1\nItem test:old\nEndInventoryList\nEndInventory\n",
        )
        val update = InventoryData.parse(
            "List main 3\nWidth 3\nItem \"test:quoted name\" 4 1234 {label=\"rare\"}\n" +
                "Empty\nItem test:plain\nEndInventoryList\nKeepList armor\nEndInventory\n",
            previous,
        )
        assertEquals(2, update.lists.size)
        assertEquals(1, update["armor"]!!.width)
        assertEquals("test:helmet", update["armor"]!!.slots[0]!!.name)
        assertEquals(3, update["main"]!!.width)
        assertEquals(ItemStack("test:quoted name", 4, 1234, "{label=\"rare\"}"), update["main"]!!.slots[0])
        assertEquals(null, update["main"]!!.slots[1])
        assertEquals(ItemStack("test:plain"), update["main"]!!.slots[2])
    }

    @Test
    fun `lists missing from an inventory update are removed`() {
        val previous = InventoryData.parse("List old 1\nEmpty\nEndInventoryList\nEndInventory\n")
        assertEquals(emptyMap(), InventoryData.parse("KeepList absent\nEndInventory\n", previous).lists)
        assertEquals(ItemStack("test:thing"), ItemStack.parse("test:thing"))
    }
}
