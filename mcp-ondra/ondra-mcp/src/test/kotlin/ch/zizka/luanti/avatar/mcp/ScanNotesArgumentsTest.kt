package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.world.geometry.NodePos
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScanNotesArgumentsTest {
    private class Recording : OfflineAvatar() {
        var scan: List<Any?>? = null

        override fun scanRegion(from: NodePos, to: NodePos, ignore: List<String>): Outcome {
            scan = listOf(from, to, ignore)
            return Outcome.done(emptyMap())
        }
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun reason(result: CallToolResult) = result.structuredContent!!["reason"]!!.jsonPrimitive.content

    @Test
    fun `scan_region maps the corners and the ignore list, a comma string works too`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        handlers.handle("scan_region", json("""{"x1":230,"y1":19,"z1":125,"x2":240,"y2":25,"z2":132,"ignore":["dirt","grass"]}"""))
        assertEquals(listOf(NodePos(230, 19, 125), NodePos(240, 25, 132), listOf("dirt", "grass")), avatar.scan)

        handlers.handle("scan_region", json("""{"x1":1,"y1":2,"z1":3,"x2":4,"y2":5,"z2":6,"ignore":"leaves, flowers"}"""))
        assertEquals(listOf(NodePos(1, 2, 3), NodePos(4, 5, 6), listOf("leaves", "flowers")), avatar.scan)

        handlers.handle("scan_region", json("""{"x1":1,"y1":2,"z1":3,"x2":4,"y2":5,"z2":6}"""))
        assertEquals(emptyList<String>(), avatar.scan!![2])
    }

    @Test
    fun `scan_region needs all six coordinates`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        val result = handlers.handle("scan_region", json("""{"x1":1,"y1":2,"z1":3}"""))
        assertEquals("INVALID_ARGUMENT", reason(result))
        assertNull(avatar.scan)
    }

    @Test
    fun `notes rejects a missing or unknown action and an empty or long text before touching any file`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{}"""))))
        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{"action":"delete"}"""))))
        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{"action":"append"}"""))))
        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{"action":"append","text":"   "}"""))))
        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{"action":"append","text":"${"a".repeat(201)}"}"""))))
        assertEquals("INVALID_ARGUMENT", reason(handlers.handle("notes", json("""{"action":"tail","count":0}"""))))
    }
}
