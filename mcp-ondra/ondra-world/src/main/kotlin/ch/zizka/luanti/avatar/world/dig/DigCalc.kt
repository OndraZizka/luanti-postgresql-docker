package ch.zizka.luanti.avatar.world.dig

import ch.zizka.luanti.avatar.protocol.defs.ToolCapabilities

/** How long digging a node takes with one tool, as `getDigParams` in the engine computes it. */
data class DigParams(val diggable: Boolean, val seconds: Double, val mainGroup: String) {
    companion object {
        val NOT_DIGGABLE = DigParams(false, 0.0, "")
    }
}

/** The engine's dig-time rule (`tool.cpp getDigParams`), the same one the server uses to validate DIGGING_COMPLETED. */
object DigCalc {
    /** Time to dig a node with [nodeGroups] using [caps]. */
    fun params(nodeGroups: Map<String, Int>, caps: ToolCapabilities): DigParams {
        if ("dig_immediate" !in caps.groupCaps) {
            when (nodeGroups["dig_immediate"] ?: 0) {
                2 -> return DigParams(true, 0.5, "dig_immediate")
                3 -> return DigParams(true, 0.0, "dig_immediate")
            }
        }
        var best = DigParams.NOT_DIGGABLE
        val level = nodeGroups["level"] ?: 0
        for ((group, cap) in caps.groupCaps) {
            val levelDiff = cap.maxLevel - level
            if (levelDiff < 0) continue
            val rating = nodeGroups[group] ?: 0
            var time = cap.times[rating]?.toDouble() ?: continue
            if (levelDiff > 1) time /= levelDiff
            if (!best.diggable || time < best.seconds) best = DigParams(true, time, group)
        }
        return best
    }

    /**
     * What happens when a node is dug while [wielded] is in hand: the wielded item's capabilities, then the hand's if
     * those cannot dig it. A null [wielded] means an empty hand. Items with no capabilities fall back to the hand's.
     */
    fun best(nodeGroups: Map<String, Int>, wielded: ToolCapabilities?, hand: ToolCapabilities?): DigParams {
        val primary = wielded ?: hand
        val first = primary?.let { params(nodeGroups, it) } ?: DigParams.NOT_DIGGABLE
        if (first.diggable) return first
        return hand?.let { params(nodeGroups, it) } ?: DigParams.NOT_DIGGABLE
    }
}
