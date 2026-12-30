package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.AvatarState
import ch.zizka.luanti.avatar.world.state.LinkState
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ToolResultTest {
    @Test
    fun `successful result has one identical structured and pretty text envelope`() {
        val result = Envelope(StatefulOfflineAvatar()).result(Outcome.done(mapOf("sent" to true)))
        val structured = assertNotNull(result.structuredContent)

        assertEquals(false, result.isError)
        assertEquals(true, structured["ok"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("null", structured["reason"]!!.jsonPrimitive.content)
        assertEquals(true, structured["sent"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(2, structured["state"]!!.jsonObject["position"]!!.jsonArray[1].jsonPrimitive.int)
        assertEquals(structured, Json.parseToJsonElement((result.content.single() as TextContent).text).jsonObject)
    }

    @Test
    fun `action failure is data and refusal is an MCP tool error`() {
        val envelope = Envelope(OfflineAvatar())
        val actionFailure = envelope.result(Outcome.fail(FailureReason.UNREACHABLE, "No route; choose a closer target."))
        val refusal = envelope.result(Outcome.fail(FailureReason.NOT_CONNECTED, "Call connect first."))

        assertFalse(actionFailure.isError == true)
        assertEquals("UNREACHABLE", actionFailure.structuredContent!!["reason"]!!.jsonPrimitive.content)
        assertTrue(refusal.isError == true)
        assertEquals("NOT_CONNECTED", refusal.structuredContent!!["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun `exception becomes INTERNAL envelope and a tool error`() {
        val handlers = ToolHandlers(
            ThrowingChatAvatar(),
            JobManager(),
            Envelope(OfflineAvatar()),
        )
        val result = kotlinx.coroutines.runBlocking {
            handlers.handle("chat", jsonObjectOf("message" to "\"hello\""))
        }

        assertTrue(result.isError == true)
        assertEquals("INTERNAL", result.structuredContent!!["reason"]!!.jsonPrimitive.content)
        assertTrue(result.structuredContent!!["detail"]!!.jsonPrimitive.content.contains("IllegalStateException"))
    }

    @Test
    fun `state json carries coarse connection and health`() {
        val json = AvatarState(
            link = LinkState.IN_GAME,
            name = "OndraBot",
            position = Vec3d(1.0, 2.0, 3.0),
            hp = 17,
        ).toJson()
        assertEquals("IN_GAME", json["link"]!!.jsonPrimitive.content)
        assertEquals(17, json["hp"]!!.jsonPrimitive.int)
        assertEquals(2.0, json["position"]!!.jsonObject["y"]!!.jsonPrimitive.content.toDouble())
    }

    private class StatefulOfflineAvatar : OfflineAvatar() {
        override fun state() = AvatarState(
            link = LinkState.IN_GAME,
            position = Vec3d(1.4, 1.6, -2.2),
            hp = 17,
        )
    }

    private class ThrowingChatAvatar : OfflineAvatar() {
        override suspend fun chat(message: String): Outcome = error("scripted failure")
    }
}

internal fun jsonObjectOf(vararg entries: Pair<String, String>) =
    Json.parseToJsonElement(entries.joinToString(",", "{", "}") { (key, raw) -> "\"$key\":$raw" }).jsonObject
