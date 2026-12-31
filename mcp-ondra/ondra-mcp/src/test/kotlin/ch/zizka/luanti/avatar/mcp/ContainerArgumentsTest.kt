package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContainerArgumentsTest {
    private class Recording : OfflineAvatar() {
        var single: List<Any?>? = null
        var several: List<Any?>? = null

        override suspend fun container(pos: NodePos, action: String, item: String?, count: Int?): Outcome {
            single = listOf(pos, action, item, count)
            return Outcome.done(emptyMap())
        }

        override suspend fun containers(positions: List<NodePos>?, radius: Double, action: String): Outcome {
            several = listOf(positions, radius, action)
            return Outcome.done(emptyMap())
        }
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private fun reason(result: CallToolResult) = result.structuredContent!!["reason"]!!.jsonPrimitive.content

    @Test
    fun `coordinates address a single container`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        handlers.handle("container", json("""{"x":1,"y":2,"z":3,"action":"take","item":"mcl_core:stick","count":4}"""))
        assertEquals(listOf(NodePos(1, 2, 3), "take", "mcl_core:stick", 4), avatar.single)

        handlers.handle("container", json("""{"x":1,"y":2,"z":3,"action":"sort"}"""))
        assertEquals(listOf(listOf(NodePos(1, 2, 3)), 0.0, "sort"), avatar.several)
    }

    @Test
    fun `without coordinates list sort and organize cover several containers`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        handlers.handle("container", json("""{"action":"list"}"""))
        assertEquals(listOf(null, 8.0, "list"), avatar.several)

        handlers.handle("container", json("""{"action":"organize","radius":5}"""))
        assertEquals(listOf(null, 5.0, "organize"), avatar.several)

        handlers.handle("container", json("""{"action":"sort","positions":[[1,2,3],[4,5,6]]}"""))
        assertEquals(listOf(listOf(NodePos(1, 2, 3), NodePos(4, 5, 6)), 8.0, "sort"), avatar.several)
        assertNull(avatar.single)
    }

    @Test
    fun `bad combinations are rejected before reaching the avatar`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        val take = handlers.handle("container", json("""{"action":"take","item":"x"}"""))
        assertTrue(take.isError == true)
        assertEquals("INVALID_ARGUMENT", reason(take))

        val organizeOne = handlers.handle("container", json("""{"x":1,"y":2,"z":3,"action":"organize"}"""))
        assertTrue(organizeOne.isError == true)
        assertEquals("INVALID_ARGUMENT", reason(organizeOne))

        val far = handlers.handle("container", json("""{"action":"list","radius":40}"""))
        assertTrue(far.isError == true)

        val tooMany = handlers.handle("container", json("""{"action":"list","positions":${(1..13).map { "[$it,0,0]" }}}"""))
        assertTrue(tooMany.isError == true)

        val unknown = handlers.handle("container", json("""{"action":"shuffle"}"""))
        assertTrue(unknown.isError == true)

        assertNull(avatar.single)
        assertNull(avatar.several)
    }
}
