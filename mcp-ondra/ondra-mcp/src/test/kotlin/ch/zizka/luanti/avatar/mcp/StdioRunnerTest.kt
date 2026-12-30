package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.AvatarApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Real time on purpose: the bug these tests guard against is a hang, which virtual time would hide. */
class StdioRunnerTest {
    private val initialize =
        """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"0"}}}"""
    private val initialized = """{"jsonrpc":"2.0","method":"notifications/initialized"}"""
    private val listTools = """{"jsonrpc":"2.0","id":2,"method":"tools/list"}"""

    private fun serve(input: String, avatar: AvatarApi = OfflineAvatar()): List<String> {
        val out = ByteArrayOutputStream()
        runBlocking {
            withTimeout(15_000) {
                serveStdio(AvatarMcpServer(avatar).create(), ByteArrayInputStream(input.toByteArray()), out)
            }
        }
        return out.toString(Charsets.UTF_8).lines().filter { it.isNotBlank() }
    }

    @Test
    fun `returns instead of hanging when stdin is already closed`() {
        assertEquals(emptyList(), serve(""))
    }

    @Test
    fun `answers every request when stdin closes right after the last one`() {
        val lines = serve(listOf(initialize, initialized, listTools).joinToString("\n", postfix = "\n"))

        val ids = lines.map { Json.parseToJsonElement(it).jsonObject["id"]!!.jsonPrimitive.int }
        assertEquals(setOf(1, 2), ids.toSet())
    }

    @Test
    fun `stdio initializes lists documented tools calls chat and reports unknown tools`() {
        val callChat =
            """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"chat","arguments":{"message":"hello"}}}"""
        val unknown =
            """{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"unknown_tool","arguments":{}}}"""
        val lines = serve(listOf(initialize, initialized, listTools, callChat, unknown).joinToString("\n", postfix = "\n"), ChatAvatar())
            .map { Json.parseToJsonElement(it).jsonObject }
        val listResponse = lines.single { it["id"]?.jsonPrimitive?.int == 2 }
        val listedNames = listResponse["result"]!!.jsonObject["tools"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }

        assertEquals(TOOL_SPEC_BY_NAME.keys, listedNames.toSet())
        val chatResponse = lines.single { it["id"]?.jsonPrimitive?.int == 3 }["result"]!!.jsonObject
        assertEquals(true, chatResponse["structuredContent"]!!.jsonObject["ok"]!!.jsonPrimitive.content.toBoolean())
        assertTrue(chatResponse["content"]!!.jsonArray.single().jsonObject["text"]!!.jsonPrimitive.content.contains("\"sent\": true"))
        val unknownResponse = lines.single { it["id"]?.jsonPrimitive?.int == 4 }
        assertNotNull(unknownResponse["error"])
    }

    private class ChatAvatar : OfflineAvatar() {
        override suspend fun chat(message: String): Outcome = Outcome.done(mapOf("sent" to true))
    }
}
