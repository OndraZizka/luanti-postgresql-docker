package ch.zizka.luanti.avatar.game.mineclonia

import ch.zizka.luanti.avatar.game.ArmorSlot
import ch.zizka.luanti.avatar.game.Disposition
import ch.zizka.luanti.avatar.game.FurnaceKind
import ch.zizka.luanti.avatar.game.FurnaceLayout
import ch.zizka.luanti.avatar.game.GameProfile
import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.MobInfo
import ch.zizka.luanti.avatar.game.RecipeBook
import ch.zizka.luanti.avatar.protocol.defs.ItemDef

/** Rules of Mineclonia (0.125 and later). Facts come from the wire where it carries them, from [pack] otherwise. */
class MinecloniaProfile(private val pack: KnowledgePack = KnowledgePack.EMPTY) : GameProfile {
    override val id = "mineclonia"

    override val recipes: RecipeBook get() = pack.recipes

    /** The armor list has five slots; Lua index 1 is unused, so head is wire index 1 (mcl_armor/init.lua `elements`). */
    override fun armorIndex(slot: ArmorSlot) = when (slot) {
        ArmorSlot.HEAD -> 1
        ArmorSlot.TORSO -> 2
        ArmorSlot.LEGS -> 3
        ArmorSlot.FEET -> 4
    }

    override fun armorSlot(item: ItemDef): ArmorSlot? = when {
        item.group("armor_head") > 0 -> ArmorSlot.HEAD
        item.group("armor_torso") > 0 -> ArmorSlot.TORSO
        item.group("armor_legs") > 0 -> ArmorSlot.LEGS
        item.group("armor_feet") > 0 -> ArmorSlot.FEET
        else -> null
    }

    override fun armorPoints(item: ItemDef): Int = item.group("mcl_armor_points").takeIf { it > 0 } ?: pack.items[item.name]?.armorPoints ?: 0

    override fun mob(entityName: String): MobInfo? {
        val facts = pack.mobs[entityName]
        if (facts == null) return fallbackMob(entityName)
        val disposition = when {
            entityName in NEUTRAL -> Disposition.NEUTRAL
            facts.type == "monster" -> Disposition.HOSTILE
            facts.attackType == "melee" && facts.damage != null && entityName in NEUTRAL_ANIMALS -> Disposition.NEUTRAL
            else -> Disposition.PASSIVE
        }
        val ranged = facts.attackType in RANGED_ATTACKS || facts.arrow != null
        return MobInfo(entityName, disposition, ranged, "creeper" in entityName, facts.damage, facts.reach)
    }

    private fun fallbackMob(name: String): MobInfo? {
        if (!name.startsWith("mobs_mc:")) return null
        val short = name.removePrefix("mobs_mc:")
        val hostile = HOSTILE_SHORT.any { short.startsWith(it) }
        return MobInfo(name, if (name in NEUTRAL) Disposition.NEUTRAL else if (hostile) Disposition.HOSTILE else Disposition.PASSIVE,
            ranged = short in setOf("skeleton", "stray", "blaze", "ghast", "witch", "pillager"), explodes = short.startsWith("creeper"))
    }

    override fun foodValue(item: ItemDef): Int? = item.group("eatable").takeIf { it > 0 }

    override fun burnTime(item: String): Double? = pack.fuel[item] ?: FALLBACK_FUEL[item]

    override fun isCraftingTable(nodeName: String) = nodeName == "mcl_crafting_table:crafting_table"

    override fun furnace(nodeName: String): FurnaceLayout? = when {
        nodeName.startsWith("mcl_furnaces:furnace") -> FurnaceLayout(FurnaceKind.FURNACE)
        nodeName.startsWith("mcl_blast_furnace:blast_furnace") -> FurnaceLayout(FurnaceKind.BLAST_FURNACE)
        nodeName.startsWith("mcl_smoker:smoker") -> FurnaceLayout(FurnaceKind.SMOKER)
        else -> null
    }

    override fun isContainer(nodeName: String): Boolean =
        CONTAINER_MARKERS.any { it in nodeName } || furnace(nodeName) != null

    override fun isInteractive(nodeName: String, groups: Map<String, Int>): Boolean =
        INTERACTIVE_MARKERS.any { it in nodeName } || groups.keys.any { it in INTERACTIVE_GROUPS }

    override fun isHazard(nodeName: String, groups: Map<String, Int>, damagePerSecond: Int): Boolean =
        damagePerSecond > 0 || HAZARD_MARKERS.any { it in nodeName } || (groups["fire"] ?: 0) > 0 || (groups["lava"] ?: 0) > 0

    override fun weaponScore(item: ItemDef): Double {
        val caps = item.tool ?: return 1.0
        val fleshy = caps.damageGroups["fleshy"]?.toDouble() ?: 1.0
        return fleshy / caps.fullPunchInterval.coerceAtLeast(0.2f)
    }

    private companion object {
        val RANGED_ATTACKS = setOf("bowshoot", "crossbow", "ranged", "dogshoot")
        val NEUTRAL = setOf(
            "mobs_mc:enderman", "mobs_mc:zombified_piglin", "mobs_mc:iron_golem", "mobs_mc:wolf", "mobs_mc:dog",
            "mobs_mc:polar_bear", "mobs_mc:llama", "mobs_mc:trader_llama", "mobs_mc:piglin", "mobs_mc:hoglin",
        )
        val NEUTRAL_ANIMALS = setOf("mobs_mc:dolphin", "mobs_mc:axolotl", "mobs_mc:killer_bunny")
        val HOSTILE_SHORT = listOf(
            "zombie", "baby_zombie", "husk", "baby_husk", "drowned", "baby_drowned", "skeleton", "stray", "witherskeleton",
            "spider", "cave_spider", "creeper", "silverfish", "endermite", "slime", "magma_cube", "witch", "pillager",
            "vindicator", "evoker", "illusioner", "ravager", "vex", "blaze", "ghast", "guardian", "shulker", "zoglin",
            "baby_zoglin", "piglin_brute", "villager_zombie",
        )
        val CONTAINER_MARKERS = listOf("chest", "barrel", "shulker_box", "hopper", "dropper", "dispenser", "brewing_stand", "enchanting_table", "anvil", "grindstone", "loom", "cartography", "smithing", "stonecutter")
        val INTERACTIVE_MARKERS = listOf("door", "gate", "button", "lever", "trapdoor")
        val INTERACTIVE_GROUPS = setOf("door", "trapdoor", "fence_gate", "button", "lever")
        val HAZARD_MARKERS = listOf("lava", "fire", "magma", "cactus", "campfire", "sweet_berry", "wither_rose", "powder_snow", "cobweb")
        val FALLBACK_FUEL = mapOf("mcl_core:coal_lump" to 80.0, "mcl_core:stick" to 5.0, "mcl_core:charcoal_lump" to 80.0)
    }
}
