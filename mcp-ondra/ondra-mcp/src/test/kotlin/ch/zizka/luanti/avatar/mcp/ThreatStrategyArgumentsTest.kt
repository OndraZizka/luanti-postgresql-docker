package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.impl.ThreatResponse
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThreatStrategyArgumentsTest {
    private class Recording : OfflineAvatar() {
        var strategies: List<String>? = null
        var trigger = 0.0
        var watch = 0.0
        var entityCalls = 0

        override fun entities(radius: Double): Outcome = Outcome.done(mapOf("count" to 0, "entities" to emptyList<Any>())).also { entityCalls++ }

        override suspend fun reactToThreats(strategies: List<String>, triggerDistance: Double, watchSeconds: Double): Outcome {
            this.strategies = strategies
            trigger = triggerDistance
            watch = watchSeconds
            return Outcome.done(mapOf("threat" to true, "strategy" to strategies.first()))
        }
    }

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test
    fun `strategy names are normalised and passed in order with their limits`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        val result = handlers.handle("entities", json("""{"on_threat":["Hit-If-Weapon-Then-Run","call for help","build_a_wall"],"trigger_distance":8,"watch_seconds":30}"""))

        assertTrue(result.isError != true)
        assertEquals(listOf("hit_if_weapon_then_run", "call_for_help", "build_wall"), avatar.strategies)
        assertEquals(8.0, avatar.trigger)
        assertEquals(30.0, avatar.watch)
        val reaction = result.structuredContent!!["reaction"]!!.jsonObject
        assertEquals("hit_if_weapon_then_run", reaction["strategy"]!!.jsonPrimitive.content)
        assertEquals(1, avatar.entityCalls)
    }

    @Test
    fun `without on_threat the tool only lists entities`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        val result = handlers.handle("entities", json("""{"radius":10}"""))

        assertTrue(result.isError != true)
        assertEquals(null, avatar.strategies)
        assertTrue("reaction" !in result.structuredContent!!)
    }

    @Test
    fun `unknown strategies and out of range limits are rejected before anything runs`() = runTest {
        val avatar = Recording()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        for (bad in listOf(
            """{"on_threat":["fly"]}""",
            """{"on_threat":["run_away"],"trigger_distance":100}""",
            """{"on_threat":["run_away"],"watch_seconds":9999}""",
            """{"on_threat":[1]}""",
        )) {
            val result = handlers.handle("entities", json(bad))
            assertTrue(result.isError == true, bad)
            assertEquals("INVALID_ARGUMENT", result.structuredContent!!["reason"]!!.jsonPrimitive.content, bad)
        }
        assertEquals(null, avatar.strategies)
    }

    @Test
    fun `strategy normalisation accepts hyphens spaces and the long forms`() {
        assertEquals("run_away", ThreatResponse.normalize(" Run-Away "))
        assertEquals("build_column", ThreatResponse.normalize("build a column"))
        assertEquals("dig_and_hide", ThreatResponse.normalize("dig_and_hide"))
        assertEquals(6, ThreatResponse.STRATEGIES.size)
    }
}
