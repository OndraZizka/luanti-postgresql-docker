package ch.zizka.luanti.avatar.game

import ch.zizka.luanti.avatar.protocol.defs.ItemDefs

/** A recipe slot's requirement: an exact item name, or `group:a,b` meaning an item in all listed groups. */
data class Ingredient(val spec: String) {
    val isGroup: Boolean get() = spec.startsWith("group:")
    private val groups: List<String> = if (isGroup) spec.removePrefix("group:").split(',') else emptyList()

    fun matches(itemName: String, defs: ItemDefs): Boolean {
        if (!isGroup) return defs.resolve(itemName) == defs.resolve(spec)
        val def = defs[itemName] ?: return false
        return groups.all { def.group(it) > 0 }
    }

    override fun toString() = spec
}

enum class RecipeType { NORMAL, COOKING, OTHER }

/** One output of a recipe: item name and count. */
data class Yield(val name: String, val count: Int)

/**
 * A crafting recipe. A shaped recipe has [width] > 0 and [grid] is row-major with `null` for empty cells;
 * a shapeless recipe has `width == 0` and [grid] lists its ingredients in any order.
 */
data class Recipe(val type: RecipeType, val output: Yield, val width: Int, val grid: List<Ingredient?>) {
    val shapeless: Boolean get() = width == 0
    val height: Int get() = if (width == 0) 0 else (grid.size + width - 1) / width
    val ingredients: List<Ingredient> get() = grid.filterNotNull()
}

/** All known recipes, indexed by output name. */
class RecipeBook(recipes: List<Recipe>) {
    private val byOutput = recipes.groupBy { it.output.name }
    val all: List<Recipe> = recipes

    fun forOutput(name: String): List<Recipe> = byOutput[name].orEmpty()

    fun crafting(name: String): List<Recipe> = forOutput(name).filter { it.type == RecipeType.NORMAL }

    /** Cooking recipes whose input is [input] (exact name, or an item in the recipe's group). */
    fun cookingOf(input: String, defs: ItemDefs): Recipe? =
        all.firstOrNull { it.type == RecipeType.COOKING && it.ingredients.firstOrNull()?.matches(input, defs) == true }

    fun using(ingredient: String, defs: ItemDefs): List<Recipe> =
        all.filter { r -> r.ingredients.any { it.matches(ingredient, defs) } }

    companion object {
        val EMPTY = RecipeBook(emptyList())
    }
}
