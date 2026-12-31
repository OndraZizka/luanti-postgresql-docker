package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.game.Ingredient
import ch.zizka.luanti.avatar.game.Recipe
import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay

/** One grid cell and the inventory item chosen to fill it. */
data class CellFill(val slot: Int, val item: String)

/** A recipe resolved against what the avatar carries. */
data class CraftPlan(val recipe: Recipe, val fills: List<CellFill>, val needsTable: Boolean, val uses: Map<String, Int>)

/** Crafting through the server's own craft grid: fill it, check the preview, craft, move the result out. */
class Crafting(private val live: Live, private val inv: InventoryOps, private val interaction: Interaction, private val movement: Movement) {
    private val profile get() = live.profile
    private val data get() = live.data

    private fun carried(): Map<String, Int> {
        val m = LinkedHashMap<String, Int>()
        data.inventory["main"]?.slots.orEmpty().filterNotNull().forEach { m.merge(it.name, it.count, Int::plus) }
        return m
    }

    /**
     * For each set of materials (`item` or `group:a,b` to count), whether the carried items cover it. Exact items are
     * taken first, then groups from the largest matching stock, so one stack is never counted for two needs.
     */
    fun covers(needs: List<Map<String, Int>>): List<Boolean> {
        val have = carried()
        return needs.map { need ->
            val remaining = HashMap(have)
            need.entries.sortedBy { Ingredient(it.key).isGroup }.all { (spec, count) ->
                val ingredient = Ingredient(spec)
                var left = count
                for ((name, stock) in remaining.filter { (n, c) -> c > 0 && ingredient.matches(n, data.items) }.entries.sortedByDescending { it.value }) {
                    val taken = minOf(left, stock)
                    remaining[name] = stock - taken
                    left -= taken
                    if (left == 0) break
                }
                left == 0
            }
        }
    }

    /** Names of recipes' outputs to try for a user-given name (full name, or a short name like `stick`). */
    private fun resolveOutputs(name: String): List<String> {
        val book = profile.recipes
        if (book.forOutput(name).isNotEmpty()) return listOf(name)
        val full = data.items.resolve(name)
        if (book.forOutput(full).isNotEmpty()) return listOf(full)
        return book.all.map { it.output.name }.distinct().filter { it.endsWith(":$name") }
    }

    fun recipesFor(output: String): List<Recipe> = resolveOutputs(output).flatMap { profile.recipes.crafting(it) }

    /** Picks, for every ingredient, the carried item with the largest stock that matches it, and checks the amounts. */
    fun plan(recipe: Recipe, times: Int, have: Map<String, Int> = carried()): CraftPlan? {
        val remaining = HashMap(have)
        val chosen = HashMap<String, String>()
        val uses = HashMap<String, Int>()
        val cells = if (recipe.shapeless) recipe.grid.mapIndexed { i, ing -> (i to ing) } else recipe.grid.mapIndexed { i, ing -> (i / recipe.width * profile.craftWidth + i % recipe.width) to ing }
        val fills = ArrayList<CellFill>()
        for ((slot, ing) in cells) {
            if (ing == null) continue
            val item = chosen.getOrPut(ing.spec) {
                remaining.filter { (n, c) -> c > 0 && ing.matches(n, data.items) }.maxByOrNull { it.value }?.key ?: return null
            }
            if ((remaining[item] ?: 0) < times) return null
            remaining[item] = remaining.getValue(item) - times
            uses.merge(item, times, Int::plus)
            fills += CellFill(slot, item)
        }
        val shapelessSlots = if (recipe.shapeless) {
            val limit = if (recipe.ingredients.size <= 4) profile.handCraftSlots else (0 until 9).toList()
            fills.mapIndexed { i, f -> f.copy(slot = limit[i]) }
        } else fills
        val needsTable = if (recipe.shapeless) recipe.ingredients.size > 4 else recipe.width > 2 || recipe.height > 2
        return CraftPlan(recipe, shapelessSlots, needsTable, uses)
    }

    suspend fun craft(item: String, times: Int, progress: Progress): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (profile.recipes.all.isEmpty()) {
            return Outcome.fail(FailureReason.NOT_IMPLEMENTED, "no recipe knowledge loaded; run scripts/dump-knowledge.sh or set ONDRA_KNOWLEDGE_DIR")
        }
        val candidates = recipesFor(item)
        if (candidates.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no crafting recipe produces '$item'")
        val n = times.coerceIn(1, 64)
        val have = carried()
        val plans = candidates.mapNotNull { plan(it, 1, have) }
        if (plans.isEmpty()) {
            val best = candidates.minByOrNull { r -> r.ingredients.count { ing -> have.keys.none { ing.matches(it, data.items) } } }!!
            val missing = best.ingredients.groupingBy { it.spec }.eachCount().filter { (spec, k) -> have.filter { (nme, _) -> Ingredient(spec).matches(nme, data.items) }.values.sum() < k }
            return Outcome.fail(
                FailureReason.NO_SUCH_ITEM, "missing ingredients for $item: ${missing.entries.joinToString { "${it.value} x ${it.key}" }}",
                mapOf("crafted" to null, "missing" to missing.keys.toList(), "recipe" to describe(best)),
            )
        }
        // Prefer a recipe that needs no table, then the one using the fewest distinct items.
        val ordered = plans.sortedWith(compareBy({ it.needsTable }, { it.uses.size }))
        var crafted = 0
        var lastName = candidates.first().output.name
        var remaining = n
        while (remaining > 0) {
            val batch = minOf(remaining, 16)
            val plan = ordered.firstNotNullOfOrNull { plan(it.recipe, batch) } ?: ordered.firstNotNullOfOrNull { plan(it.recipe, 1) }
                ?: break
            val chunk = if (plan(plan.recipe, batch) != null) batch else 1
            val result = craftOnce(plan(plan.recipe, chunk)!!, chunk, progress)
            if (!result.ok) {
                return if (crafted > 0) Outcome.done(mapOf("crafted" to mapOf("name" to lastName, "count" to crafted), "stopped" to result.detail)) else result
            }
            crafted += (result.data["count"] as? Int) ?: 0
            lastName = (result.data["name"] as? String) ?: lastName
            remaining -= chunk
        }
        if (crafted == 0) return Outcome.fail(FailureReason.NO_EFFECT, "could not craft $item")
        return Outcome.done(mapOf("crafted" to mapOf("name" to lastName, "count" to crafted)))
    }

    private suspend fun craftOnce(plan: CraftPlan, times: Int, progress: Progress): Outcome {
        if (plan.needsTable) {
            val moved = reachTable()
            if (!moved.ok) return moved
        }
        clearGrid()
        val craftList = profile.craftList
        for (fill in plan.fills) {
            var need = times
            while (need > 0) {
                val main = data.inventory["main"]?.slots.orEmpty()
                val idx = main.indices.firstOrNull { main[it]?.name == fill.item && main[it]!!.count > 0 } ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "ran out of ${fill.item}")
                val take = minOf(need, main[idx]!!.count)
                val before = data.inventory
                inv.move("main", idx, craftList, fill.slot, take)
                if (!inv.awaitChange(before)) return Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not accept ${fill.item} into the craft grid")
                need -= take
            }
        }
        val expected = plan.recipe.output.name
        if (!awaitPreview(expected)) {
            val seen = data.inventory["craftpreview"]?.slots?.firstOrNull()?.name
            val grid = data.inventory[craftList]?.slots?.mapIndexedNotNull { i, st -> st?.let { "$i=${it.name}x${it.count}" } }.orEmpty()
            clearGrid()
            return Outcome.fail(FailureReason.NO_EFFECT, "the grid (${grid.joinToString(" ")}) did not produce $expected (preview: ${seen ?: "nothing"})${if (plan.needsTable) "; a crafting table must be within reach" else ""}")
        }
        val before = data.inventory
        val beforeCount = inv.count(expected)
        inv.craft(times)
        inv.awaitChange(before)
        delay(150)
        // The result lands in craftresult; move it into the main list.
        val res = data.inventory["craftresult"]?.slots?.firstOrNull()
        if (res != null) {
            val b2 = data.inventory
            live.session.send(ch.zizka.luanti.avatar.protocol.command.InventoryAction("MoveSomewhere ${res.count} current_player craftresult 0 current_player main"))
            inv.awaitChange(b2)
        }
        clearGrid()
        delay(100)
        val gained = inv.count(expected) - beforeCount
        return if (gained > 0) Outcome.done(mapOf("name" to expected, "count" to gained))
        else Outcome.fail(FailureReason.SERVER_REJECTED, "crafting $expected produced nothing")
    }

    private suspend fun awaitPreview(name: String): Boolean {
        // The server answers slowly when it lags (peaks of 2 s and more were seen), and the preview only appears after that.
        val end = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < end) {
            val p = data.inventory["craftpreview"]?.slots?.firstOrNull() ?: data.inventory["craftresult"]?.slots?.firstOrNull()
            if (p != null && live.data.items.resolve(p.name) == live.data.items.resolve(name)) return true
            delay(50)
        }
        return false
    }

    /** Puts whatever is in the craft grid back into the main inventory. */
    suspend fun clearGrid() {
        val list = data.inventory[profile.craftList] ?: return
        for ((i, s) in list.slots.withIndex()) {
            if (s == null) continue
            val before = data.inventory
            live.session.send(ch.zizka.luanti.avatar.protocol.command.InventoryAction("MoveSomewhere ${s.count} current_player ${profile.craftList} $i current_player main"))
            inv.awaitChange(before, 800)
        }
    }

    private fun tableIds(): Set<Int> = data.nodes.all.filter { profile.isCraftingTable(it.name) }.map { it.id }.toSet()

    /** A 3x3 recipe needs a crafting table in reach; walks to the nearest one known. */
    private suspend fun reachTable(): Outcome {
        val ids = tableIds()
        if (ids.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "this game has no known crafting table node")
        val near = live.session.map.find(ids, live.feetCell(), 3, 1)
        if (near.positions.isNotEmpty()) return Outcome.done()
        val far = live.session.map.find(ids, live.feetCell(), 32, 1)
        val table = far.positions.firstOrNull() ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "this recipe needs a crafting table within 3 nodes and none is known within 32; craft and place one first")
        return approachNode(table)
    }

    suspend fun approachNode(pos: NodePos): Outcome {
        val r = movement.goto(pos, 2.5, 40.0, false, Progress.NONE)
        if (r.ok) return r
        // goto wants standable ground at the goal; a table is solid, so try its neighbours
        for (d in listOf(pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1))) {
            val r2 = movement.goto(d, 1.0, 30.0, false, Progress.NONE)
            if (r2.ok) return r2
        }
        return r
    }

    fun describe(r: Recipe): Map<String, Any?> = mapOf(
        "output" to r.output.name,
        "count" to r.output.count,
        "shaped" to !r.shapeless,
        "width" to r.width,
        "grid" to if (r.shapeless) r.ingredients.map { it.spec } else r.grid.chunked(r.width).map { row -> row.map { it?.spec } },
        "needs_table" to if (r.shapeless) r.ingredients.size > 4 else (r.width > 2 || r.height > 2),
    )

    @Suppress("unused")
    private fun unused(s: ItemStack) = s
}
