package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.defs.ItemStack

/** Move [count] items from slot [from] to slot [to] of the same inventory list. */
data class SlotMove(val from: Int, val to: Int, val count: Int)

/**
 * The moves that tidy one inventory list: first partial stacks of the same item are merged (the earliest slot is
 * filled from the latest), then the remaining stacks are packed towards the front so that no gap is left.
 * Tools (stack size 1) and stacks with wear or metadata are never merged, only packed. Pure: the list is not changed.
 */
fun planStacking(slots: List<ItemStack?>, stackMax: (String) -> Int): List<SlotMove> {
    val sim = slots.toMutableList()
    val moves = ArrayList<SlotMove>()
    fun mergeable(s: ItemStack?) = s != null && s.wear == 0 && s.meta.isEmpty() && stackMax(s.name) > 1

    for (name in sim.filter(::mergeable).map { it!!.name }.distinct()) {
        val max = stackMax(name)
        val at = sim.indices.filter { sim[it].let { s -> mergeable(s) && s!!.name == name } }
        var i = 0
        var j = at.lastIndex
        while (i < j) {
            val target = sim[at[i]]!!
            val source = sim[at[j]]!!
            if (target.count >= max) {
                i++
                continue
            }
            val n = minOf(max - target.count, source.count)
            moves += SlotMove(at[j], at[i], n)
            sim[at[i]] = target.copy(count = target.count + n)
            if (source.count == n) {
                sim[at[j]] = null
                j--
            } else {
                sim[at[j]] = source.copy(count = source.count - n)
            }
        }
    }

    var gap = sim.indexOfFirst { it == null }
    var last = sim.indexOfLast { it != null }
    while (gap in 0 until last) {
        moves += SlotMove(last, gap, sim[last]!!.count)
        sim[gap] = sim[last]
        sim[last] = null
        gap = sim.indexOfFirst { it == null }
        last = sim.indexOfLast { it != null }
    }
    return moves
}

/** Move [count] items from [fromSlot] of chest [from] to [toSlot] of chest [to] (indices into the chests passed to [planConsolidation]). */
data class ChestMove(val from: Int, val fromSlot: Int, val to: Int, val toSlot: Int, val count: Int)

/**
 * The moves that gather every item type into one chest. The home of an item is the chest that already holds most of
 * it (the lowest index on a tie); items with the most stock choose first. Stacks elsewhere are merged into a partial
 * stack at home or put into a free slot there; when home is full they stay where they are. The same stacking rules
 * as [planStacking] apply: tools and stacks with wear or metadata are moved whole, never merged. Pure.
 */
fun planConsolidation(chests: List<List<ItemStack?>>, stackMax: (String) -> Int): List<ChestMove> {
    val sim = chests.map { it.toMutableList() }
    val moves = ArrayList<ChestMove>()
    fun mergeable(s: ItemStack?) = s != null && s.wear == 0 && s.meta.isEmpty() && stackMax(s.name) > 1
    fun stock(c: Int, name: String) = sim[c].sumOf { if (it?.name == name) it.count else 0 }

    val totals = sim.flatten().filterNotNull().groupBy { it.name }.mapValues { (_, stacks) -> stacks.sumOf { it.count } }
    for (name in totals.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key }) {
        val home = sim.indices.maxByOrNull { stock(it, name) }!!
        val max = stackMax(name)
        for (c in sim.indices) {
            if (c == home) continue
            for (slot in sim[c].indices) {
                var source = sim[c][slot]?.takeIf { it.name == name } ?: continue
                if (mergeable(source)) {
                    for (t in sim[home].indices) {
                        val target = sim[home][t]
                        if (target == null || target.name != name || !mergeable(target) || target.count >= max) continue
                        val n = minOf(max - target.count, source.count)
                        moves += ChestMove(c, slot, home, t, n)
                        sim[home][t] = target.copy(count = target.count + n)
                        source = source.copy(count = source.count - n)
                        if (source.count == 0) break
                    }
                    if (source.count == 0) {
                        sim[c][slot] = null
                        continue
                    }
                    sim[c][slot] = source
                }
                val free = sim[home].indexOfFirst { it == null }
                if (free < 0) continue
                moves += ChestMove(c, slot, home, free, source.count)
                sim[home][free] = source
                sim[c][slot] = null
            }
        }
    }
    return moves
}
