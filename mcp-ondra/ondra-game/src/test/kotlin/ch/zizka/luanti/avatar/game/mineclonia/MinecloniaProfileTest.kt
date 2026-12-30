package ch.zizka.luanti.avatar.game.mineclonia

import ch.zizka.luanti.avatar.game.ArmorSlot
import ch.zizka.luanti.avatar.game.Disposition
import ch.zizka.luanti.avatar.game.FurnaceKind
import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.MobFacts
import ch.zizka.luanti.avatar.protocol.defs.ItemDef
import ch.zizka.luanti.avatar.protocol.defs.ItemType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MinecloniaProfileTest {
    private val pack = KnowledgePack.load(
        javaClass.getResourceAsStream("/knowledge/recipes.json"),
        javaClass.getResourceAsStream("/knowledge/fuel.json"),
        javaClass.getResourceAsStream("/knowledge/items.json"),
        javaClass.getResourceAsStream("/knowledge/mobs.json"),
    )
    private val profile = MinecloniaProfile(pack)

    @Test
    fun `armor indices are zero-based protocol slots and item groups identify armor`() {
        assertEquals(1, profile.armorIndex(ArmorSlot.HEAD))
        assertEquals(2, profile.armorIndex(ArmorSlot.TORSO))
        assertEquals(3, profile.armorIndex(ArmorSlot.LEGS))
        assertEquals(4, profile.armorIndex(ArmorSlot.FEET))
        val helmet = item("mcl_armor:iron_helmet", mapOf("armor_head" to 1, "mcl_armor_points" to 2))
        assertEquals(ArmorSlot.HEAD, profile.armorSlot(helmet))
        assertEquals(2, profile.armorPoints(helmet))
        assertEquals(0, profile.armorPoints(item("test:unknown", emptyMap())))
    }

    @Test
    fun `mob facts and fallback names determine disposition`() {
        val zombie = profile.mob("mobs_mc:zombie")!!
        assertEquals(Disposition.HOSTILE, zombie.disposition)
        assertEquals(3.0, zombie.meleeDamage)
        assertEquals(1.5, zombie.reach)
        assertEquals(Disposition.PASSIVE, profile.mob("mobs_mc:cow")!!.disposition)
        assertEquals(Disposition.NEUTRAL, profile.mob("mobs_mc:wolf")!!.disposition)
        assertEquals(Disposition.HOSTILE, profile.mob("mobs_mc:skeleton")!!.disposition)
        assertTrue(profile.mob("mobs_mc:skeleton")!!.ranged)
        assertTrue(profile.mob("mobs_mc:creeper")!!.explodes)
        assertEquals(Disposition.NEUTRAL, profile.mob("mobs_mc:iron_golem")!!.disposition)
        assertNull(profile.mob("othermod:thing"))

        val factsOverride = MinecloniaProfile(KnowledgePack(
            pack.recipes, pack.fuel, pack.items,
            pack.mobs + ("mobs_mc:sample" to MobFacts("monster", "ranged", 6.0, 8.0, "arrow")),
        )).mob("mobs_mc:sample")!!
        assertEquals(Disposition.HOSTILE, factsOverride.disposition)
        assertTrue(factsOverride.ranged)
        assertEquals(6.0, factsOverride.meleeDamage)
    }

    @Test
    fun `food furnace and fuel rules use facts and builtins`() {
        assertEquals(5, profile.foodValue(item("mcl_food:bread", mapOf("eatable" to 5))))
        assertNull(profile.foodValue(item("mcl_core:stone", emptyMap())))
        assertEquals(15.0, profile.burnTime("mcl_core:oak_planks"))
        assertEquals(5.0, profile.burnTime("mcl_core:stick"))
        assertEquals(FurnaceKind.FURNACE, profile.furnace("mcl_furnaces:furnace_active")!!.kind)
        assertEquals(FurnaceKind.BLAST_FURNACE, profile.furnace("mcl_blast_furnace:blast_furnace")!!.kind)
        assertEquals(FurnaceKind.SMOKER, profile.furnace("mcl_smoker:smoker")!!.kind)
        assertNull(profile.furnace("mcl_core:stone"))
        assertTrue(profile.isContainer("mcl_chests:chest"))
        assertTrue(profile.isContainer("mcl_furnaces:furnace"))
        assertTrue(profile.isCraftingTable("mcl_crafting_table:crafting_table"))
    }

    @Test
    fun `hazards and interactive nodes use names groups and damage`() {
        assertTrue(profile.isHazard("mcl_core:stone", emptyMap(), damagePerSecond = 1))
        assertTrue(profile.isHazard("mcl_core:lava_source", emptyMap(), damagePerSecond = 0))
        assertTrue(profile.isHazard("mcl_core:stone", mapOf("fire" to 1), damagePerSecond = 0))
        assertTrue(profile.isHazard("mcl_core:stone", mapOf("lava" to 1), damagePerSecond = 0))
        assertFalse(profile.isHazard("mcl_core:stone", emptyMap(), damagePerSecond = 0))
        assertTrue(profile.isInteractive("mcl_doors:oak_door", emptyMap()))
        assertTrue(profile.isInteractive("mcl_core:stone", mapOf("lever" to 1)))
        assertFalse(profile.isInteractive("mcl_core:stone", emptyMap()))
    }

    private fun item(name: String, groups: Map<String, Int>) =
        ItemDef(name, ItemType.CRAFT, 99, groups, null, null)
}
