package ch.zizka.luanti.avatar.game

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path

/** Raw facts of one mob from `mobs.json`. */
data class MobFacts(val type: String?, val attackType: String?, val damage: Double?, val reach: Double?, val arrow: String?)

/** Extra per-item facts from `items.json` that the wire does not carry (food saturation, armor points). */
data class ItemFacts(val saturation: Double?, val armorPoints: Int?, val cookingOutput: String?)

/**
 * Knowledge dumped from a running game by `server-mods/ondra_dump` (recipes.json, fuel.json, items.json, mobs.json).
 * Nothing here is required to be present: a missing pack degrades to what the wire and the built-in rules know.
 */
class KnowledgePack(
    val recipes: RecipeBook,
    val fuel: Map<String, Double>,
    val items: Map<String, ItemFacts>,
    val mobs: Map<String, MobFacts>,
) {
    companion object {
        private val log = LoggerFactory.getLogger(KnowledgePack::class.java)
        val EMPTY = KnowledgePack(RecipeBook.EMPTY, emptyMap(), emptyMap(), emptyMap())

        fun load(dir: Path): KnowledgePack {
            fun open(name: String): InputStream? = dir.resolve(name).takeIf { Files.isRegularFile(it) }?.let { Files.newInputStream(it) }
            return load(open("recipes.json"), open("fuel.json"), open("items.json"), open("mobs.json"))
        }

        fun load(recipes: InputStream?, fuel: InputStream?, items: InputStream?, mobs: InputStream?): KnowledgePack =
            KnowledgePack(
                recipes?.use { parseRecipes(read(it)) } ?: RecipeBook.EMPTY,
                fuel?.use { parseFuel(read(it)) } ?: emptyMap(),
                items?.use { parseItems(read(it)) } ?: emptyMap(),
                mobs?.use { parseMobs(read(it)) } ?: emptyMap(),
            )

        private fun read(stream: InputStream): JsonElement = Json.parseToJsonElement(stream.readBytes().toString(Charsets.UTF_8))

        private fun parseRecipes(root: JsonElement): RecipeBook {
            // An empty Lua table serialises as [] rather than {}, hence the guard.
            val obj = root as? JsonObject ?: return RecipeBook.EMPTY
            val out = ArrayList<Recipe>()
            for ((_, list) in obj) {
                for (r in list as? JsonArray ?: continue) {
                    runCatching { out += parseRecipe(r.jsonObject) }.onFailure { log.debug("skipping recipe: {}", it.message) }
                }
            }
            return RecipeBook(out)
        }

        private fun parseRecipe(r: JsonObject): Recipe {
            val type = when (r["type"]?.jsonPrimitive?.contentOrNull) {
                "normal" -> RecipeType.NORMAL
                "cooking" -> RecipeType.COOKING
                else -> RecipeType.OTHER
            }
            val outText = r["output"]!!.jsonPrimitive.content.trim().split(' ')
            val output = Yield(outText[0], outText.getOrNull(1)?.toIntOrNull() ?: 1)
            val width = r["width"]?.jsonPrimitive?.intOrNull ?: 0
            val entries = (r["items"] as? JsonArray).orEmpty().map { it.jsonObject }
            val maxIndex = entries.maxOfOrNull { it["index"]!!.jsonPrimitive.int() } ?: 0
            val cells = arrayOfNulls<Ingredient>(if (width > 0) ((maxIndex + width - 1) / width) * width else 0)
            val loose = ArrayList<Ingredient>()
            for (e in entries) {
                val index = e["index"]!!.jsonPrimitive.int() - 1
                val ingredient = Ingredient(e["item"]!!.jsonPrimitive.content)
                if (width > 0) cells[index] = ingredient else loose += ingredient
            }
            return Recipe(type, output, width, if (width > 0) cells.toList() else loose)
        }

        private fun JsonPrimitive.int(): Int = intOrNull ?: doubleOrNull?.toInt() ?: error("not a number: $this")

        private fun parseFuel(root: JsonElement): Map<String, Double> =
            (root as? JsonObject).orEmpty().mapNotNull { (k, v) -> v.jsonPrimitive.doubleOrNull?.let { k to it } }.toMap()

        private fun parseItems(root: JsonElement): Map<String, ItemFacts> =
            (root as? JsonObject).orEmpty().mapValues { (_, v) ->
                val o = v as? JsonObject ?: JsonObject(emptyMap())
                ItemFacts(
                    o["_mcl_saturation"]?.jsonPrimitive?.doubleOrNull,
                    o["_mcl_armor_points"]?.jsonPrimitive?.intOrNull,
                    o["_mcl_cooking_output"]?.jsonPrimitive?.contentOrNull,
                )
            }

        private fun parseMobs(root: JsonElement): Map<String, MobFacts> =
            (root as? JsonObject).orEmpty().mapValues { (_, v) ->
                val o = v as? JsonObject ?: JsonObject(emptyMap())
                MobFacts(
                    o["type"]?.jsonPrimitive?.contentOrNull,
                    o["attack_type"]?.jsonPrimitive?.contentOrNull?.takeIf { it != "null" },
                    o["damage"]?.jsonPrimitive?.doubleOrNull,
                    o["reach"]?.jsonPrimitive?.doubleOrNull,
                    o["arrow"]?.jsonPrimitive?.contentOrNull,
                )
            }
    }
}
