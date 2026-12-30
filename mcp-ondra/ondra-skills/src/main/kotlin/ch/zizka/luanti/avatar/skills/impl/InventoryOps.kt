package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.command.InventoryAction
import ch.zizka.luanti.avatar.protocol.defs.InventoryData
import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import kotlinx.coroutines.delay

/** Inventory actions as the server understands them, plus the wait for the server's answer (a fresh INVENTORY). */
class InventoryOps(private val live: Live) {
    private val inv get() = live.data.inventory

    suspend fun move(
        fromList: String, fromIndex: Int, toList: String, toIndex: Int, count: Int,
        fromInv: String = PLAYER, toInv: String = PLAYER,
    ) {
        live.session.send(InventoryAction("Move $count $fromInv $fromList $fromIndex $toInv $toList $toIndex"))
    }

    suspend fun drop(list: String, index: Int, count: Int) {
        live.session.send(InventoryAction("Drop $count $PLAYER $list $index"))
    }

    /** Crafts [count] times from the current contents of the craft grid into the main inventory. */
    suspend fun craft(count: Int = 1) {
        live.session.send(InventoryAction("Craft $count $PLAYER"))
    }

    /** Suspends until the inventory differs from [before] or [timeoutMillis] pass; true if it changed. */
    suspend fun awaitChange(before: InventoryData, timeoutMillis: Long = 1500): Boolean {
        val end = System.nanoTime() + timeoutMillis * 1_000_000
        while (System.nanoTime() < end) {
            if (inv !== before && inv != before) return true
            delay(25)
        }
        return false
    }

    /** Total count of [name] in the main list and the hotbar. */
    fun count(name: String): Int = inv["main"]?.slots.orEmpty().filterNotNull().filter { sameItem(it.name, name) }.sumOf { it.count }

    fun sameItem(a: String, b: String): Boolean = live.data.items.resolve(a) == live.data.items.resolve(b)

    /** Index in `main` of the first stack of [name], preferring hotbar slots. */
    fun find(name: String): Int? {
        val slots = inv["main"]?.slots ?: return null
        return slots.indices.firstOrNull { slots[it]?.let { s -> sameItem(s.name, name) } == true }
    }

    fun stack(list: String, index: Int): ItemStack? = inv[list]?.slots?.getOrNull(index)

    /** Selected hotbar stack, or null for an empty hand. */
    fun wielded(): ItemStack? = stack("main", live.data.avatar.selectedSlot)

    /**
     * Makes [name] the wielded item: selects its hotbar slot, or first moves it from the backpack into the selected
     * (or first empty) hotbar slot. Returns the hotbar slot, or null when the avatar has none.
     */
    suspend fun wield(name: String): Int? {
        val index = find(name) ?: return null
        val hotbar = live.hotbarSize
        if (index < hotbar) {
            if (live.data.avatar.selectedSlot != index) live.session.selectSlot(index)
            return index
        }
        val main = inv["main"]?.slots.orEmpty()
        val target = (0 until hotbar).firstOrNull { main.getOrNull(it) == null } ?: live.data.avatar.selectedSlot
        val before = inv
        move("main", index, "main", target, main[index]!!.count)
        awaitChange(before)
        live.session.selectSlot(target)
        return target
    }

    companion object {
        const val PLAYER = "current_player"
    }
}
