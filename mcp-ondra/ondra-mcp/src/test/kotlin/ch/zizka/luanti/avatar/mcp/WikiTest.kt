package ch.zizka.luanti.avatar.mcp

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WikiTest {
    @Test
    fun `every indexed topic has a page`() {
        assertTrue(Wiki.topics.isNotEmpty())
        Wiki.topics.forEach { (topic, description) ->
            assertTrue(description.isNotBlank(), "$topic has no description")
            assertNotNull(Wiki.page(topic), "$topic has no page")
        }
    }

    @Test
    fun `every tool has a detail page and a short description pointing to it`() {
        TOOL_SPECS.forEach { spec ->
            val page = assertNotNull(Wiki.page("tools/${spec.name}"), "${spec.name} has no wiki page")
            assertTrue(page.startsWith("# ${spec.name}"), "${spec.name} page has the wrong title")
            assertTrue(spec.description.endsWith("(wiki tools/${spec.name})"), "${spec.name} does not point to its page")
            spec.properties.keys.forEach { argument ->
                assertTrue("`$argument`" in page, "${spec.name} page does not document `$argument`")
            }
        }
        assertEquals(Wiki.page("tools/dig"), Wiki.page("mcp/luanti/tools/dig"))
    }

    @Test
    fun `blueprints are also reachable as pages`() {
        Blueprints.descriptions.keys.forEach { id -> assertNotNull(Wiki.page("blueprints/$id"), "blueprints/$id") }
    }

    @Test
    fun `page lookup ignores case and rejects unknown or path-like ids`() {
        assertEquals(Wiki.page("shelter"), Wiki.page(" Shelter.md "))
        assertNull(Wiki.page("../index"))
        assertNull(Wiki.page("shelter/../index"))
        assertNull(Wiki.page("index.txt"))
        assertNull(Wiki.page("no-such-topic"))
    }
}
