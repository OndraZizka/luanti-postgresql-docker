package ch.zizka.luanti.avatar.game

import ch.zizka.luanti.avatar.protocol.defs.ItemDef
import ch.zizka.luanti.avatar.protocol.defs.ItemDefs
import ch.zizka.luanti.avatar.protocol.defs.ItemType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KnowledgePackTest {
    @Test
    fun `loads the dump-shaped json fixtures and supports recipe lookups`() {
        val pack = KnowledgePack.load(
            resource("recipes.json"), resource("fuel.json"), resource("items.json"), resource("mobs.json"),
        )
        val shaped = pack.recipes.crafting("mcl_tools:wooden_pick").single()
        assertEquals(2, shaped.width)
        assertEquals(2, shaped.height)
        assertEquals("group:wood", shaped.grid[0]!!.spec)
        assertNull(shaped.grid[1])
        assertEquals("group:wood", shaped.grid[3]!!.spec)
        assertTrue(shaped.shapeless.not())
        assertEquals("mcl_core:stick", pack.recipes.forOutput("mcl_core:stick").single().output.name)

        val defs = ItemDefs(
            mapOf(
                "mcl_core:oak_planks" to item("mcl_core:oak_planks", mapOf("wood" to 1, "flammable" to 1)),
                "mcl_core:iron_ore" to item("mcl_core:iron_ore", mapOf("stone" to 1)),
            ),
            mapOf("test:planks" to "mcl_core:oak_planks"),
        )
        assertEquals("mcl_core:iron_ingot", pack.recipes.cookingOf("mcl_core:iron_ore", defs)!!.output.name)
        assertEquals(
            listOf("mcl_core:stick", "mcl_tools:wooden_pick"),
            pack.recipes.using("test:planks", defs).map { it.output.name }.sorted(),
        )
        assertEquals(15.0, pack.fuel["mcl_core:oak_planks"])
        assertEquals(80.0, pack.fuel["mcl_core:coal_lump"])
        assertEquals(6.0, pack.items["mcl_food:bread"]!!.saturation)
        assertEquals(2, pack.items["mcl_armor:iron_helmet"]!!.armorPoints)
        assertEquals("mcl_core:iron_ingot", pack.items["mcl_core:iron_ore"]!!.cookingOutput)
        assertEquals("monster", pack.mobs["mobs_mc:zombie"]!!.type)
        assertEquals(1.5, pack.mobs["mobs_mc:zombie"]!!.reach)
    }

    @Test
    fun `ingredient groups require every requested group and aliases resolve`() {
        val defs = ItemDefs(
            mapOf(
                "test:oak" to item("test:oak", mapOf("wood" to 1, "flammable" to 1)),
                "test:stone" to item("test:stone", mapOf("stone" to 1)),
            ),
            mapOf("test:old_oak" to "test:oak"),
        )
        assertTrue(Ingredient("test:oak").matches("test:old_oak", defs))
        assertFalse(Ingredient("test:oak").matches("test:stone", defs))
        assertTrue(Ingredient("group:wood,flammable").matches("test:oak", defs))
        assertFalse(Ingredient("group:wood,flammable").matches("test:stone", defs))
        assertFalse(Ingredient("group:wood").matches("missing:item", defs))
    }

    private fun resource(name: String) = javaClass.getResourceAsStream("/knowledge/$name")
        ?: error("missing test fixture $name")

    private fun item(name: String, groups: Map<String, Int>) =
        ItemDef(name, ItemType.CRAFT, 99, groups, null, null)
}
