package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.ConnectRequest
import ch.zizka.luanti.avatar.skills.ContainerRef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.OfflineAvatar
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.skills.SlotRef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToolSurfaceTest {
    @Test
    fun `tool names and input schemas cover both documented tiers`() {
        val expected = setOf(
            "connect", "disconnect", "status", "inventory", "goto", "look_at", "dig", "dig_batch", "place",
            "place_batch", "chat", "chat_read", "wait", "find_blocks", "node_at", "craft", "open_crafting_table",
            "smelt", "mine_to_depth", "fill_region", "dig_region", "find_flat_patch", "read_signs", "dig_forward", "scan_region", "notes", "column_below", "build_bridge", "chop_tree", "goto_tree", "cube_bitmap", "area_heightmap", "set_respawn", "combat_policy", "defend", "entities", "batch", "interact", "use_item", "eat", "drop",
            "give", "select_slot", "respawn", "recover_items", "move_item", "container", "equip_armor", "recipes",
            "describe", "use_entity", "attack", "shoot", "look", "hold_keys", "stop", "map", "look_around", "path_check",
            "job_status", "job_cancel", "wiki", "blueprint",
        )
        assertEquals(expected, TOOL_SPEC_BY_NAME.keys)
        assertTrue(TOOL_SPECS.all { it.inputSchema.type == "object" })
        TOOL_SPECS.forEach { spec ->
            spec.required.forEach { required -> assertTrue(required in spec.properties, "${spec.name} missing schema for $required") }
            spec.properties.forEach { (name, schema) ->
                val property = schema.jsonObject
                assertTrue(property.containsKey("type") || property.containsKey("oneOf"), "${spec.name}.$name is not a JSON Schema property")
                assertTrue(property.containsKey("description"), "${spec.name}.$name has no argument description")
            }
        }
        assertTrue(TOOL_SPEC_BY_NAME.getValue("status").annotations.readOnlyHint == true)
        assertTrue(TOOL_SPEC_BY_NAME.getValue("dig").annotations.destructiveHint == true)
        assertTrue(TOOL_SPEC_BY_NAME.getValue("look").annotations.idempotentHint == true)
    }

    @Test
    fun `compatibility arguments parse lenient numbers and map to the right AvatarApi calls`() = runTest {
        val avatar = RecordingAvatar()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        assertCall(handlers, avatar, "connect", """{"host":"localhost","port":"30000","username":"bot","password":"pw","wait_for_map":12.0}""")
        val connect = avatar.lastArgs.single() as ConnectRequest
        assertEquals(30000, connect.port)
        assertEquals(12.0, connect.waitForMap)
        assertCall(handlers, avatar, "disconnect", "{}")
        assertCall(handlers, avatar, "status", "{}")
        assertCall(handlers, avatar, "inventory", "{}")

        assertCall(handlers, avatar, "goto", """{"x":"12.0","y":64.0,"z":-3,"tolerance":"1.5","timeout":22,"wait":1}""")
        assertEquals(NodePos(12, 64, -3), avatar.lastArgs[0])
        assertEquals(1.5, avatar.lastArgs[1])
        assertEquals(22.0, avatar.lastArgs[2])

        assertCall(handlers, avatar, "look_at", """{"x":1,"y":2,"z":3}""")
        assertEquals(NodePos(1, 2, 3), avatar.lastArgs[0])
        assertCall(handlers, avatar, "dig", """{"x":"2","y":3.0,"z":4,"timeout":5,"tool":"pick","collect":false,"wait":1}""")
        assertEquals(listOf(NodePos(2, 3, 4), 5.0, "pick", false), avatar.lastArgs.take(4))
        assertCall(handlers, avatar, "place", """{"x":2,"y":3,"z":4,"item":"stone","against":"1,2,3","sneak":true,"facing":90}""")
        assertEquals(NodePos(1, 2, 3), avatar.lastArgs[2])

        assertCall(handlers, avatar, "dig_batch", """{"positions":[[1,2,3],[4.0,5,6]],"timeout":"9","wait":1}""")
        assertEquals(listOf(NodePos(1, 2, 3), NodePos(4, 5, 6)), avatar.lastArgs[0])
        assertCall(handlers, avatar, "place_batch", """{"positions":[[1,2,3],[4,5,6]],"item":"stone","wait":1}""")
        assertEquals("stone", avatar.lastArgs[1])
        assertCall(handlers, avatar, "chat", """{"message":"hello"}""")
        assertEquals("hello", avatar.lastArgs.single())
        assertCall(handlers, avatar, "chat_read", "{}")
        assertCall(handlers, avatar, "wait", """{"seconds":"4.0"}""")
        assertEquals(4.0, avatar.lastArgs.single())
        assertCall(handlers, avatar, "find_blocks", """{"name":"group:stone","radius":"20.0","limit":3}""")
        assertEquals(listOf("group:stone", 20, 3), avatar.lastArgs)
        assertCall(handlers, avatar, "node_at", """{"x":1,"y":2,"z":3}""")
        assertCall(handlers, avatar, "craft", """{"item":"torch","times":"3","wait":1}""")
        assertEquals(listOf("torch", 3), avatar.lastArgs)
        assertCall(handlers, avatar, "open_crafting_table", """{"x":1,"y":2,"z":3}""")
        assertCall(handlers, avatar, "smelt", """{"x":1,"y":2,"z":3,"item":"ore","fuel":"coal","count":4,"timeout":11,"wait":1}""")
        assertEquals(listOf(NodePos(1, 2, 3), "ore", "coal", 4, 11.0), avatar.lastArgs.take(5))
        assertCall(handlers, avatar, "mine_to_depth", """{"target_y":"-20","timeout":30,"torches":false,"wait":1}""")
        assertEquals(listOf(-20, 30.0), avatar.lastArgs)
        assertCall(handlers, avatar, "defend", """{"radius":"9.0","timeout":8,"wait":1}""")
        assertEquals(listOf(9.0, 8.0), avatar.lastArgs)
        assertCall(handlers, avatar, "entities", """{"radius":15.0}""")
        assertEquals(15.0, avatar.lastArgs.single())
    }

    @Test
    fun `invalid and missing arguments become named INVALID_ARGUMENT results`() = runTest {
        val avatar = RecordingAvatar()
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))

        val missing = handlers.handle("node_at", json("""{"x":1,"z":3}"""))
        assertTrue(missing.isError == true)
        assertEquals("INVALID_ARGUMENT", missing.structuredContent!!["reason"]!!.jsonPrimitive.content)
        assertTrue(missing.structuredContent!!["detail"]!!.jsonPrimitive.content.contains("'y'"))
        assertNull(avatar.lastMethod)

        val fractional = handlers.handle("goto", json("""{"x":1.5,"y":2,"z":3}"""))
        assertTrue(fractional.isError == true)
        assertTrue(fractional.structuredContent!!["detail"]!!.jsonPrimitive.content.contains("'x'"))

        val invalidEnum = handlers.handle("map", json("""{"view":"sideways"}"""))
        assertEquals("INVALID_ARGUMENT", invalidEnum.structuredContent!!["reason"]!!.jsonPrimitive.content)

        val missingMode = handlers.handle("use_item", json("""{}"""))
        assertEquals("INVALID_ARGUMENT", missingMode.structuredContent!!["reason"]!!.jsonPrimitive.content)
        assertTrue(missingMode.structuredContent!!["detail"]!!.jsonPrimitive.content.contains("'mode'"))

        val nonFinite = handlers.handle("look", json("""{"yaw":"NaN","pitch":0}"""))
        assertEquals("INVALID_ARGUMENT", nonFinite.structuredContent!!["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun `batch stops on first failed step and identifies ignored guards`() = runTest {
        val avatar = RecordingAvatar().apply {
            digResult = Outcome.fail(FailureReason.UNREACHABLE, "target blocked")
        }
        val handlers = ToolHandlers(avatar, JobManager(scope = this), Envelope(avatar))
        val result = handlers.handle(
            "batch",
            json("""{"steps":[{"tool":"dig","args":{"x":1,"y":2,"z":3}},{"tool":"place","args":{"x":1,"y":2,"z":3,"item":"stone"}}],"stop_on":{"failure":true,"hp_below":8},"wait":2}"""),
        )
        val content = result.structuredContent!!

        assertFalse(result.isError == true)
        assertEquals(1, content["completed"]!!.jsonPrimitive.int)
        assertEquals(0, content["stopped_at"]!!.jsonPrimitive.int)
        assertEquals("UNREACHABLE", content["stopped_reason"]!!.jsonPrimitive.content)
        assertEquals(listOf("hp_below"), content["ignored_stop_on"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("dig", avatar.lastMethod)
    }

    @Test
    fun `jobs support async status waiting cancellation retention and progress`() = runTest {
        val clock = SchedulerClock(testScheduler)
        val avatar = RecordingAvatar()
        avatar.gotoAction = { progress ->
            progress.report("walking to target")
            delay(4_000)
            Outcome.done(mapOf("arrived" to true))
        }
        val jobs = JobManager(clock, this)
        val handlers = ToolHandlers(avatar, jobs, Envelope(avatar, jobs::activeJobState))
        val start = handlers.handle("goto", json("""{"x":1,"y":2,"z":3,"async":true}"""))
        val id = start.structuredContent!!["job"]!!.jsonObject["id"]!!.jsonPrimitive.content
        assertEquals(true, start.structuredContent!!["ok"] == kotlinx.serialization.json.JsonNull)
        runCurrent()

        val progress = mutableListOf<String?>()
        val standalone = jobs.start(
            "test",
            JobProgressSink { _, message -> progress += message },
        ) { callback ->
            callback.report("progress tick")
            delay(2_500)
            Outcome.done()
        }
        runCurrent()
        advanceTimeBy(2_000)
        runCurrent()
        assertTrue(progress.contains("progress tick"))
        jobs.await(standalone, 2.0)

        val status = handlers.handle("job_status", json("""{"id":"$id","wait":2}"""))
        assertEquals(true, status.structuredContent!!["ok"]!!.jsonPrimitive.content.toBoolean())
        assertEquals(true, status.structuredContent!!["arrived"]!!.jsonPrimitive.content.toBoolean())

        avatar.gotoAction = { delay(10_000); Outcome.done() }
        val second = handlers.handle("goto", json("""{"x":1,"y":2,"z":3,"async":true}"""))
        val secondId = second.structuredContent!!["job"]!!.jsonObject["id"]!!.jsonPrimitive.content
        runCurrent()
        val cancelled = handlers.handle("job_cancel", json("""{"id":"$secondId"}"""))
        assertEquals("CANCELLED", cancelled.structuredContent!!["reason"]!!.jsonPrimitive.content)
        assertFalse(cancelled.isError == true)

        clock.advanceSeconds(11 * 60)
        val expired = handlers.handle("job_status", json("""{"id":"$id"}"""))
        assertEquals("NO_SUCH_TARGET", expired.structuredContent!!["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun `job calls return a running id after wait expires`() = runTest {
        val avatar = RecordingAvatar().apply {
            gotoAction = { delay(4_000); Outcome.done(mapOf("arrived" to true)) }
        }
        val handlers = ToolHandlers(avatar, JobManager(SchedulerClock(testScheduler), this), Envelope(avatar))
        val result = handlers.handle("goto", json("""{"x":4,"y":5,"z":6,"timeout":20,"wait":1}"""))
        val job = result.structuredContent!!["job"]!!.jsonObject

        assertNull(result.isError?.takeIf { it })
        assertEquals(true, job["running"]!!.jsonPrimitive.content.toBoolean())
        assertEquals("goto", avatar.lastMethod)
        val done = handlers.handle("job_status", json("""{"id":"${job["id"]!!.jsonPrimitive.content}","wait":4}"""))
        assertEquals(true, done.structuredContent!!["arrived"]!!.jsonPrimitive.content.toBoolean())
    }

    private suspend fun assertCall(
        handlers: ToolHandlers,
        avatar: RecordingAvatar,
        name: String,
        raw: String,
    ) {
        val result = handlers.handle(name, json(raw))
        assertFalse(result.isError == true, "$name unexpectedly refused: ${result.structuredContent}")
        assertEquals(name, avatar.lastMethod)
    }

    private class SchedulerClock(private val scheduler: TestCoroutineScheduler) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(scheduler.currentTime)
        fun advanceSeconds(seconds: Long) {
            scheduler.advanceTimeBy(seconds * 1_000)
        }
    }

    private class RecordingAvatar : OfflineAvatar() {
        var lastMethod: String? = null
        var lastArgs: List<Any?> = emptyList()
        var digResult: Outcome = Outcome.done()
        var gotoAction: (suspend (Progress) -> Outcome)? = null

        private fun called(name: String, vararg args: Any?) = Outcome.done(
            mapOf("called" to name, "args" to args.toList()),
        ).also {
            lastMethod = name
            lastArgs = args.toList()
        }

        override suspend fun connect(request: ConnectRequest) = called("connect", request)
        override suspend fun disconnect() = called("disconnect")
        override fun status() = called("status")
        override fun inventory() = called("inventory")
        override fun entities(radius: Double) = called("entities", radius)
        override fun nodeAt(pos: NodePos) = called("node_at", pos)
        override fun findBlocks(name: String, radius: Int, limit: Int) = called("find_blocks", name, radius, limit)
        override fun chatRead() = called("chat_read")
        override suspend fun chat(message: String) = called("chat", message)
        override suspend fun wait(seconds: Double) = called("wait", seconds)
        override suspend fun goto(target: NodePos, tolerance: Double, timeoutSeconds: Double, preempt: Boolean, progress: Progress, digThrough: Boolean): Outcome {
            lastMethod = "goto"
            lastArgs = listOf(target, tolerance, timeoutSeconds, preempt, progress)
            return gotoAction?.invoke(progress) ?: called("goto", target, tolerance, timeoutSeconds, preempt)
        }
        override suspend fun lookAt(target: NodePos?, entityId: Int?) = called("look_at", target, entityId)
        override suspend fun dig(pos: NodePos, timeoutSeconds: Double, tool: String?, collect: Boolean, progress: Progress) =
            digResult.also { lastMethod = "dig"; lastArgs = listOf(pos, timeoutSeconds, tool, collect, progress) }
        override suspend fun place(pos: NodePos, item: String?, against: NodePos?, sneak: Boolean, facingYaw: Double?) =
            called("place", pos, item, against, sneak, facingYaw)
        override suspend fun digBatch(positions: List<NodePos>, timeoutSeconds: Double, progress: Progress) =
            called("dig_batch", positions, timeoutSeconds)
        override suspend fun placeBatch(positions: List<NodePos>, item: String?, progress: Progress) =
            called("place_batch", positions, item)
        override suspend fun craft(item: String, times: Int) = called("craft", item, times)
        override suspend fun openCraftingTable(pos: NodePos) = called("open_crafting_table", pos)
        override suspend fun smelt(pos: NodePos, item: String, fuel: String, count: Int, timeoutSeconds: Double, progress: Progress) =
            called("smelt", pos, item, fuel, count, timeoutSeconds)
        override suspend fun mineToDepth(targetY: Int, timeoutSeconds: Double, progress: Progress) =
            called("mine_to_depth", targetY, timeoutSeconds)
        override suspend fun defend(radius: Double, timeoutSeconds: Double, progress: Progress) =
            called("defend", radius, timeoutSeconds)
        override suspend fun reactToThreats(strategies: List<String>, triggerDistance: Double, watchSeconds: Double) =
            called("react_to_threats", strategies, triggerDistance, watchSeconds)
    }

    private companion object {
        fun json(raw: String): JsonObject = Json.parseToJsonElement(raw).jsonObject
    }
}
