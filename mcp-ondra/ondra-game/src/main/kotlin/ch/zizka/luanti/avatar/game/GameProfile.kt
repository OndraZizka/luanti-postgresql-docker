package ch.zizka.luanti.avatar.game

import ch.zizka.luanti.avatar.protocol.defs.ItemDef
import ch.zizka.luanti.avatar.protocol.defs.ItemDefs
import ch.zizka.luanti.avatar.world.entities.Entity

enum class ArmorSlot { HEAD, TORSO, LEGS, FEET }

enum class Disposition { HOSTILE, NEUTRAL, PASSIVE }

/** What a game's data says about one kind of mob. Health is absent: Mineclonia keeps it out of the engine. */
data class MobInfo(
    val name: String,
    val disposition: Disposition,
    val ranged: Boolean = false,
    val explodes: Boolean = false,
    val meleeDamage: Double? = null,
    /** Melee reach in nodes, when the game declares one. */
    val reach: Double? = null,
)

enum class FurnaceKind { FURNACE, BLAST_FURNACE, SMOKER }

/** Where the three furnace inventories live in a node's metadata, and what the game calls them. */
data class FurnaceLayout(val kind: FurnaceKind, val src: String = "src", val fuel: String = "fuel", val dst: String = "dst")

/**
 * Everything the avatar must know about a game that the protocol does not tell it. The wire carries node and item
 * definitions, inventories and entities for any game; recipes, mob behaviour and inventory layout are per game.
 * Add a game by implementing this interface and registering it in [GameProfiles].
 */
interface GameProfile {
    val id: String

    val recipes: RecipeBook

    /** Name of the 3x3 (or 2x2) crafting input list in the player's inventory. */
    val craftList: String get() = "craft"

    /** Width of [craftList] as the server reports it; the slots a no-table recipe may use are [handCraftSlots]. */
    val craftWidth: Int get() = 3

    /** Wire indices of [craftList] usable without a crafting table. */
    val handCraftSlots: List<Int> get() = listOf(0, 1, 3, 4)

    val armorList: String get() = "armor"

    /** Wire index in [armorList] for a slot. */
    fun armorIndex(slot: ArmorSlot): Int

    fun armorSlot(item: ItemDef): ArmorSlot?

    /** Armor points of a piece, when the game exposes them in the item definition. */
    fun armorPoints(item: ItemDef): Int = 0

    fun mob(entityName: String): MobInfo?

    fun disposition(entity: Entity): Disposition =
        mob(entity.name)?.disposition ?: if (entity.isPlayer || entity.isItem) Disposition.PASSIVE else Disposition.NEUTRAL

    fun isHostile(entity: Entity): Boolean = disposition(entity) == Disposition.HOSTILE

    /** Hunger points restored by eating [item], or null when it is not food. */
    fun foodValue(item: ItemDef): Int?

    /** Seconds the item burns in a furnace, or null. */
    fun burnTime(item: String): Double?

    fun isCraftingTable(nodeName: String): Boolean

    fun furnace(nodeName: String): FurnaceLayout?

    /** True for nodes that open a container inventory on right-click. */
    fun isContainer(nodeName: String): Boolean

    /** Node whose right-click toggles state (doors, trapdoors, gates, levers, buttons). */
    fun isInteractive(nodeName: String, groups: Map<String, Int>): Boolean

    /** Nodes that hurt or kill and must never be stood in or dug beside (lava, fire, magma, cactus...). */
    fun isHazard(nodeName: String, groups: Map<String, Int>, damagePerSecond: Int): Boolean

    /** Names of items to prefer for each job, e.g. weapons by group. */
    fun weaponScore(item: ItemDef): Double

    /** The sprint mechanism: true when sprinting needs the `fast` privilege (the engine rule, Mineclonia has it). */
    val sprintNeedsFastPrivilege: Boolean get() = true

    /** Name of the death formspec the server shows. */
    val deathForm: String get() = "__builtin:death"

    fun matchingItems(ingredient: Ingredient, defs: ItemDefs, available: Collection<String>): List<String> =
        available.filter { ingredient.matches(it, defs) }
}
