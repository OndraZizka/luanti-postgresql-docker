package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecipePagesTest {
    private val stations = setOf("none", "crafting_table", "furnace")

    @Test
    fun `every recipe page has a parsable header that matches its file`() {
        assertTrue(RecipePages.headers.size > 1000)
        RecipePages.headers.forEach { header ->
            val page = assertNotNull(Wiki.page("mineclonia/recipes/${header.item}"), "no page for ${header.item}")
            assertEquals(header, RecipePages.parseHeader(page))
            assertTrue(header.variants.isNotEmpty(), header.item)
            assertEquals("recipes: ${header.variants.size}", page.lines().first { it.startsWith("recipes:") })
            header.variants.forEach { variant ->
                assertTrue(variant.produces >= 1 && variant.station in stations, "${header.item}: $variant")
                assertTrue(variant.needs.isNotEmpty() && variant.needs.values.all { it >= 1 }, "${header.item}: $variant")
            }
        }
    }

    @Test
    fun `headers state materials counts yield and station`() {
        val stick = assertNotNull(RecipePages.headers.firstOrNull { it.item == "mcl_core:stick" })
        assertTrue(RecipeVariant(4, "none", mapOf("group:wood" to 2)) in stick.variants)
        val pickaxe = assertNotNull(RecipePages.headers.firstOrNull { it.item == "mcl_tools:pick_wood" })
        assertEquals(listOf(RecipeVariant(1, "crafting_table", mapOf("group:wood" to 3, "mcl_core:stick" to 2))), pickaxe.variants)
        assertTrue(RecipePages.headers.first { it.item == "mcl_furnaces:furnace" }.variants.all { it.station == "crafting_table" })
        assertTrue(RecipePages.headers.first { it.item == "mcl_core:iron_ingot" }.variants.any { it.station == "furnace" })
        assertTrue(RecipePages.headers.first { it.item == "mcl_torches:torch" }.variants.all { it.station == "none" })
    }

    @Test
    fun `the index lists forty item ids with descriptions and each has a page`() {
        val entries = Wiki.page("mineclonia/recipes/index")!!.lines().filter { Regex("[a-z0-9_]+:[a-z0-9_]+: .+").matches(it) }
        assertEquals(40, entries.size)
        assertEquals(entries.size, entries.map { it.substringBefore(": ") }.toSet().size)
        val wanted = listOf("pick_wood", "shovel_stone", "hoe_iron", "axe_wood", "sword_iron", "torch", "helmet_iron", "chestplate_iron", "wood_oak", "stick")
        wanted.forEach { part -> assertTrue(entries.any { part in it.substringBefore(": ") }, "index lacks $part") }
        entries.forEach { entry ->
            val item = entry.substringBefore(": ")
            assertNotNull(Wiki.page("recipes/$item"), "index item $item has no page")
        }
    }

    @Test
    fun `item ids work with a colon or an underscore and under the short alias`() {
        val page = Wiki.page("mineclonia/recipes/mcl_tools_pick_wood")
        assertNotNull(page)
        assertEquals(page, Wiki.page("mineclonia/recipes/mcl_tools:pick_wood"))
        assertEquals(page, Wiki.page("recipes/MCL_TOOLS:pick_wood"))
        assertNull(Wiki.page("recipes/../index"))
        assertNull(Wiki.page("recipes/mcl_tools:no_such_tool"))
    }

    @Test
    fun `listing filters by item id and cuts at the limit`() {
        val picks = RecipePages.listing("pick_", 500, null)
        assertTrue(picks.lines.isNotEmpty() && picks.lines.all { "pick_" in it.substringBefore(' ') })
        assertTrue(picks.lines.any { it.startsWith("mcl_tools:pick_wood x1 [crafting_table] group:wood*3, mcl_core:stick*2") })
        val cut = RecipePages.listing(null, 10, null)
        assertEquals(10, cut.lines.size)
        assertTrue(cut.truncated && cut.total > 1000)
    }

    @Test
    fun `craftable listing keeps only what the materials check accepts`() {
        val onlySticksAndWood = { needs: List<Map<String, Int>> ->
            needs.map { need -> need.keys.all { it == "mcl_core:stick" || it == "group:wood" } && need.getOrDefault("group:wood", 0) <= 3 }
        }
        val listing = RecipePages.listing("pick_wood", 50, onlySticksAndWood)
        assertEquals(listOf("mcl_tools:pick_wood x1 [crafting_table] group:wood*3, mcl_core:stick*2"), listing.lines)
        assertTrue(RecipePages.listing(null, 50) { null }.unavailable)
    }

    private class Carrying : OfflineAvatar() {
        override fun covers(needs: List<Map<String, Int>>) =
            Outcome.done(mapOf("covered" to needs.map { need -> need.keys.all { it == "mcl_core:stick" || it == "group:wood" } }))
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun pageText(result: io.modelcontextprotocol.kotlin.sdk.types.CallToolResult, id: String): String =
        result.structuredContent!!["pages"]!!.jsonArray.map { it.jsonObject }.first { it["id"]!!.jsonPrimitive.content == id }["text"]!!.jsonPrimitive.content

    @Test
    fun `wiki tool serves the recipe lists using the carried items`() = runTest {
        val handlers = ToolHandlers(Carrying(), JobManager(scope = this), Envelope(Carrying()))

        val result = handlers.handle("wiki", json("""{"pages":["recipes/craftable","recipes/all","recipes/index","recipes/mcl_core:stick"],"filter":"pick_wood","limit":5}"""))

        assertTrue(result.isError != true)
        val craftable = pageText(result, "mineclonia/recipes/craftable")
        assertTrue(craftable.contains("mcl_tools:pick_wood x1 [crafting_table] group:wood*3, mcl_core:stick*2"), craftable)
        assertTrue(pageText(result, "mineclonia/recipes/all").contains("All known recipes"))
        assertTrue(pageText(result, "mineclonia/recipes/index").contains("mcl_core:stick: "))
        assertTrue(pageText(result, "mineclonia/recipes/mcl_core_stick").startsWith("---\nitem: mcl_core:stick"))
    }

    @Test
    fun `craftable list says so when the carried items are unknown`() = runTest {
        val offline = OfflineAvatar()
        val handlers = ToolHandlers(offline, JobManager(scope = this), Envelope(offline))

        val result = handlers.handle("wiki", json("""{"pages":["recipes/craftable"]}"""))

        assertTrue(result.isError != true)
        assertTrue(pageText(result, "mineclonia/recipes/craftable").contains("unavailable"))
    }

    @Test
    fun `an out of range limit is rejected`() = runTest {
        val handlers = ToolHandlers(OfflineAvatar(), JobManager(scope = this), Envelope(OfflineAvatar()))

        val result = handlers.handle("wiki", json("""{"pages":["recipes/all"],"limit":1000}"""))

        assertTrue(result.isError == true)
        assertEquals("INVALID_ARGUMENT", result.structuredContent!!["reason"]!!.jsonPrimitive.content)
    }
}
