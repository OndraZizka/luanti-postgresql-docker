package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay

/**
 * A one-wide column under the feet: jump, place a block where the feet were, repeat. Gets out of pits, reaches something above
 * or puts the avatar out of reach of ground mobs. The column stays standing; the result lists the cells to dig away afterwards.
 */
class Columns(private val live: Live) {
    /** The cheapest sensible building material in the main inventory: [preferred] order first, else the biggest stack. */
    fun chooseItem(requested: String?): String? {
        val blocks = live.regions.blockCount().filterKeys { name -> GRAVITY.none { name.contains(it) } }
        if (requested != null) return requested
        for (cheap in CHEAP) blocks.keys.firstOrNull { it.endsWith(cheap) }?.let { return it }
        return blocks.maxByOrNull { it.value }?.key
    }

    suspend fun build(height: Int, requested: String?, progress: Progress): Outcome {
        if (live.data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (height !in 1..MAX_HEIGHT) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "height must be 1 to $MAX_HEIGHT")
        val item = chooseItem(requested) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no placeable blocks in the inventory; dig some cobblestone or dirt first")
        val have = live.inventory.count(item)
        if (have < height) {
            return Outcome.fail(FailureReason.NO_SUCH_ITEM, "a column of $height needs $height $item and you carry $have; short_by ${height - have}: dig more (dig_region); underground carry a stack of stone (64) for columns and bridges, or ask for a smaller height", mapOf("item" to item, "have" to have, "short_by" to height - have))
        }
        // Prepare the hotbar: wield moves the stack into a hotbar slot if it is not in one.
        live.inventory.wield(item) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "could not put $item into the hotbar")
        delay(250) // let the server confirm the hotbar change before the first jump
        val start = live.feetCell()
        // Headroom: the head (feet + 1) must stay under the ceiling, so the top feet cell is at most 2 below the lowest solid node above.
        val ceiling = ceilingAbove(start, height + 3)
        if (ceiling != null) {
            val maxHeight = ceiling - start.y - 2
            if (height > maxHeight) {
                return Outcome.fail(
                    FailureReason.NO_EFFECT,
                    "a column of $height does not fit: a solid node ${ceiling - start.y} above the feet at ${cell(NodePos(start.x, ceiling, start.z))} leaves room for $maxHeight. Ask for height $maxHeight or less, or dig the blocks above away first (dig_region, or open a trapdoor with interact), then build the next column",
                    mapOf("ceiling_y" to ceiling, "max_height" to maxHeight.coerceAtLeast(0), "feet_y" to start.y),
                )
            }
        }
        var built = 0
        for (level in 1..height) {
            if (live.data.avatar.hp <= 0) return stopped("dead", built, start, item)
            val base = live.feetCell()
            clearLeavesAbove(base)
            val lease = live.body.acquire("column") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with another action (stop it first)", resultOf(built, start, item))
            var risen = false
            try {
                lease.input = InputState(jump = true)
                val until = System.nanoTime() + 900_000_000L
                while (System.nanoTime() < until) {
                    if (live.body.state.position.y >= base.y + 0.5) { risen = true; break }
                    delay(15)
                }
            } finally {
                lease.release("jumped")
            }
            if (!risen) {
                val above = (1..3).joinToString(", ") { d -> live.nodeName(base.offset(0, d, 0)) ?: "unknown" }
                return Outcome.fail(FailureReason.NO_EFFECT, "could not jump higher at level $level; the 3 cells above your feet are: $above (dig what is solid, or you are standing in something that holds you: water, a cobweb, a fence)", resultOf(built, start, item))
            }
            var placed = live.interaction.place(base, item, null, false, null)
            if (!placed.ok && placed.detail?.contains("is occupied by") == true) {
                // A flower or grass plant in the feet cell: clear it, then place again.
                live.interaction.dig(base, 6.0, null, true)
                delay(250)
                placed = live.interaction.place(base, item, null, false, null)
            }
            if (!placed.ok) return Outcome.fail(FailureReason.NO_EFFECT, "could not place $item under the feet at level $level: ${placed.detail}", resultOf(built, start, item))
            built++
            if (level % 4 == 0) progress.report("column $level of $height")
            val until = System.nanoTime() + 1_500_000_000L
            while (live.feetCell().y <= base.y && System.nanoTime() < until) delay(50)
            delay(150)
        }
        return Outcome.done(resultOf(built, start, item))
    }

    /** The y of the lowest walkable (solid or closed trapdoor) node in the column above the feet within [reach] nodes, or null. */
    private fun ceilingAbove(start: NodePos, reach: Int): Int? {
        for (dy in 2..reach) {
            val p = NodePos(start.x, start.y + dy, start.z)
            val def = live.session.map.node(p)?.let { live.data.nodes[it.content] } ?: continue
            if (def.walkable && !def.isLiquid && def.group("leaves") == 0) return p.y
        }
        return null
    }

    /** Leaves of a canopy overhead stop the jump: dig the ones in the two cells above the head first. */
    private suspend fun clearLeavesAbove(base: NodePos) {
        for (dy in 1..2) {
            val p = base.offset(0, dy, 0)
            val def = live.session.map.node(p)?.let { live.data.nodes[it.content] } ?: continue
            if (def.group("leaves") > 0) {
                live.interaction.dig(p, 6.0, null, true)
                delay(150)
            }
        }
    }

    private fun stopped(why: String, built: Int, start: NodePos, item: String) = Outcome.done(resultOf(built, start, item) + ("stopped_reason" to why))

    private fun resultOf(built: Int, start: NodePos, item: String): Map<String, Any?> = buildMap {
        put("height", built)
        put("item", item)
        put("base", cell(start))
        put("top", cell(live.feetCell()))
        if (built > 0) {
            put("column_cells", mapOf("from" to cell(start), "to" to listOf(start.x, start.y + built - 1, start.z)))
            put("see_also", "still too far from the surface to jump? build_bridge crosses a gap (sneaking, blocks placed by coordinates); area_heightmap shows the terrain and gaps around you; carry a stack of stone when you go underground")
            put("note", "the column stays: when you no longer need it, stand beside it and dig it away from the top with dig_region on column_cells (a tidy world is a welcome one)")
        }
    }

    companion object {
        const val MAX_HEIGHT = 32
        /** Cheap, plentiful building blocks in order of preference. */
        private val CHEAP = listOf(":cobble", ":dirt", ":cobbled_deepslate", ":netherrack", ":andesite", ":diorite", ":granite", ":stone")
        /** Blocks that fall when the support goes. */
        private val GRAVITY = listOf("sand", "gravel", "concrete_powder")
    }
}
