package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.AvatarApi
import ch.zizka.luanti.avatar.skills.ConnectRequest
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.MapView
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.skills.impl.ThreatResponse
import ch.zizka.luanti.avatar.world.geometry.NodePos
import io.modelcontextprotocol.kotlin.sdk.server.ClientConnection
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.ProgressNotification
import io.modelcontextprotocol.kotlin.sdk.types.ProgressNotificationParams
import io.modelcontextprotocol.kotlin.sdk.types.RequestId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicReference

/** Single digs leave ragged holes: every dig result reminds to plan the space and use `dig_region` for it. */
private const val DIG_REGION_HINT = "digging node by node? Consider dig_region for the whole space: give the two corners of a cuboid (a tidy room, a 2x1 corridor, a staircase step by step) and it digs it cleanly, with no ragged holes and no single calls. Wiki tools/dig_region."

private fun Outcome.withDigHint(specific: String? = null): Outcome = copy(data = data + ("hint_dig_region" to (specific ?: DIG_REGION_HINT)))

private fun direct(block: suspend () -> Outcome): suspend (Progress) -> Outcome = { block() }

private fun withProgress(block: suspend (Progress) -> Outcome): suspend (Progress) -> Outcome = block

/** Validates arguments, drives [AvatarApi], and wraps long actions in [JobManager]. */
internal class ToolHandlers(
    private val avatar: AvatarApi,
    private val jobs: JobManager,
    private val envelope: Envelope,
) {
    private val logger = LoggerFactory.getLogger(ToolHandlers::class.java)
    private val waits = java.util.concurrent.atomic.AtomicInteger()
    private val patterns = DigPatterns()
    /** Waits since the last tool call that did something (observation calls do not reset it). */
    private val waitsInARow = java.util.concurrent.atomic.AtomicInteger()
    private val lastChat = AtomicReference<JsonElement>(buildJsonObject { put("messages", JsonArray(emptyList())) })

    suspend fun handle(
        name: String,
        args: JsonObject,
        connection: ClientConnection? = null,
        progressToken: RequestId? = null,
    ): CallToolResult {
        return try {
            when (name) {
                "job_status" -> jobStatus(args)
                "job_cancel" -> jobCancel(args)
                "wiki" -> wiki(args)
                "blueprint" -> blueprint(args)
                "notes" -> notes(args)
                else -> handleAction(name, args, connection, progressToken)
            }
        } catch (invalid: InvalidArgumentException) {
            envelope.invalidArgument(invalid.message ?: "Invalid arguments.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            logger.error("Unhandled exception in MCP tool {}", name, error)
            envelope.internal(error)
        }
    }

    /** Refusal text while the operator's minimum session (`ONDRA_MIN_SESSION_SECONDS`) has not elapsed, else null. */
    /** When the first successful connect happened; the status of a dead avatar has no connected_for_seconds. */
    private val connectStartedMillis = java.util.concurrent.atomic.AtomicLong(0)

    private suspend fun tooEarlyToDisconnect(args: JsonObject): Outcome? {
        val min = System.getenv("ONDRA_MIN_SESSION_SECONDS")?.toLongOrNull() ?: return null
        val since = connectStartedMillis.get().takeIf { it > 0 } ?: return null
        val connected = (System.currentTimeMillis() - since) / 1000
        if (connected >= min) return null
        return Outcome.fail(
            FailureReason.NO_EFFECT,
            "too early to disconnect: connected for ${connected}s of the required ${min}s. Keep playing: pick the next sub-goal " +
                "(gather blocks, dig_region a room, fill_region walls) and disconnect only when connected_for_seconds reaches $min.",
            mapOf("connected_for_seconds" to connected, "minimum_session_seconds" to min, "seconds_left" to min - connected),
        )
    }

    /** A tool that needs the game while the avatar is not connected (a resumed session, a dropped link) connects with the LUANTI_* environment first. */
    private suspend fun autoConnect() {
        val status = avatar.status()
        if (status.ok && status.data["connected"] == true) return
        val host = System.getenv("LUANTI_HOST") ?: return
        val port = System.getenv("LUANTI_PORT")?.toIntOrNull()
        val outcome = avatar.connect(ConnectRequest(host, port, System.getenv("LUANTI_USER"), System.getenv("LUANTI_PASSWORD"), 15.0))
        logger.info("Auto-connect before a tool call: {}", if (outcome.ok) "connected" else outcome.detail)
        if (outcome.ok) connectStartedMillis.compareAndSet(0, System.currentTimeMillis())
    }

    private suspend fun handleAction(
        name: String,
        args: JsonObject,
        connection: ClientConnection?,
        progressToken: RequestId?,
    ): CallToolResult {
        if (name == "disconnect") {
            val early = tooEarlyToDisconnect(args)
            if (early != null) return envelope.result(early)
            jobs.cancelAll()
        }
        if (name == "stop") jobs.preemptMovement()
        val operation = prepare(name, args)
        if (name !in NO_CONNECTION_NEEDED) autoConnect()
        if (!isJob(name, args)) {
            val outcome = operation(Progress.NONE)
            if (name == "chat_read" && outcome.ok) {
                lastChat.set(outcome.data.toJsonElement())
            }
            if (name == "connect" && outcome.ok) connectStartedMillis.compareAndSet(0, System.currentTimeMillis())
            return envelope.result(outcome)
        }

        if (name == "goto" && Arguments(args).bool("preempt", false)) jobs.preemptMovement()
        val waitSeconds = jobWaitSeconds(name, args)
        val async = Arguments(args).bool("async", false)
        val open = java.util.concurrent.atomic.AtomicBoolean(true)
        val sink = progressSink(connection, progressToken)?.let { inner -> JobProgressSink { e, m -> if (open.get()) inner.notify(e, m) } }
        val record = jobs.start(name, sink) { progress -> operation(progress) }
        if (async) { open.set(false); return envelope.runningJob(jobs.snapshot(record)) }
        val finished = jobs.await(record, waitSeconds)
        // The client forgets the progress token once the response is out.
        open.set(false)
        if (finished == null) return envelope.runningJob(jobs.snapshot(record))
        return envelope.result(finished.outcome)
    }

    private fun isJob(name: String, args: JsonObject): Boolean {
        if (TOOL_SPEC_BY_NAME[name]?.let { "async" in it.properties } != true) return false
        if (name == "craft") return (Arguments(args).int("times", 1) ?: 1) > 1
        return true
    }

    private fun jobWaitSeconds(name: String, args: JsonObject): Double {
        val reader = Arguments(args)
        val explicit = reader.double("wait")
        if (explicit != null) {
            if (explicit < 0.0) throw InvalidArgumentException("Argument 'wait' must be zero or more seconds.")
            return explicit
        }
        if (name == "chop_tree") return 15.0
        if (name == "goto_tree") return (reader.double("timeout", 60.0) ?: 60.0) + 5.0
        if (!TOOL_SPEC_BY_NAME.getValue(name).compatibility) return DEFAULT_NEW_JOB_WAIT_SECONDS
        if (name == "craft") return DEFAULT_NEW_JOB_WAIT_SECONDS
        val timeoutDefault = when (name) {
            "goto" -> 180.0
            "dig", "dig_batch" -> 30.0
            "smelt" -> 180.0
            "mine_to_depth" -> 900.0
            "defend" -> 60.0
            else -> 0.0
        }
        val targets = if (name == "dig_batch") (args["positions"] as? kotlinx.serialization.json.JsonArray)?.size ?: 1 else 1
        return (reader.double("timeout", timeoutDefault) ?: timeoutDefault) * targets + COMPATIBILITY_WAIT_GRACE_SECONDS
    }

    private fun progressSink(connection: ClientConnection?, progressToken: RequestId?): JobProgressSink? {
        if (connection == null || progressToken == null) return null
        return JobProgressSink { elapsed, message ->
            connection.notification(ProgressNotification(ProgressNotificationParams(
                progressToken = progressToken,
                progress = elapsed,
                message = message,
            )))
        }
    }

    private suspend fun jobStatus(args: JsonObject): CallToolResult {
        val reader = Arguments(args)
        val id = reader.string("id")
        val wait = reader.double("wait", 0.0) ?: 0.0
        if (wait < 0.0) throw InvalidArgumentException("Argument 'wait' must be zero or more seconds.")
        if (id == null) {
            return envelope.result(Outcome.done(mapOf("jobs" to jobs.recent().map(jobs::snapshot))))
        }
        val record = jobs.find(id) ?: return envelope.result(Outcome.fail(
            FailureReason.NO_SUCH_TARGET,
            "No recent job '$id' exists; call job_status without an id to list recent jobs.",
        ))
        jobs.await(record, wait)
        val outcome = record.outcome
        return if (outcome == null) {
            envelope.runningJob(jobs.snapshot(record))
        } else {
            envelope.result(outcome, extra = mapOf("job" to jobs.snapshot(record)))
        }
    }

    private suspend fun jobCancel(args: JsonObject): CallToolResult {
        val reader = Arguments(args)
        val id = reader.string("id")
        val record = if (id == null) {
            jobs.recent().firstOrNull { !it.completion.isCompleted }
        } else {
            jobs.find(id)
        } ?: return envelope.result(Outcome.fail(
            FailureReason.NO_SUCH_TARGET,
            if (id == null) "There is no running job to cancel." else "No recent job '$id' exists.",
        ))
        val completion = jobs.cancel(record)
        return envelope.result(completion.outcome, extra = mapOf("job" to jobs.snapshot(record)))
    }

    private val notesStore = Notes(java.nio.file.Path.of(System.getProperty("user.dir")))

    private fun notes(args: JsonObject): CallToolResult {
        val reader = Arguments(args)
        val player = System.getenv("LUANTI_USER")?.takeIf { it.isNotBlank() } ?: "OndraBot"
        return when (val action = reader.string("action") ?: throw InvalidArgumentException("Argument 'action' is required: append or tail.")) {
            "append" -> {
                val text = reader.string("text") ?: throw InvalidArgumentException("Argument 'text' is required for append.")
                try { envelope.result(Outcome.done(notesStore.append(player, text))) }
                catch (bad: IllegalArgumentException) { envelope.invalidArgument("Argument 'text': ${bad.message}") }
            }
            "tail" -> {
                val count = reader.int("count", 15)!!
                if (count !in 1..Notes.MAX_TAIL) throw InvalidArgumentException("Argument 'count' must be between 1 and ${Notes.MAX_TAIL}.")
                envelope.result(Outcome.done(notesStore.tail(player, count)))
            }
            else -> throw InvalidArgumentException("Argument 'action' must be append or tail, not '$action'.")
        }
    }

    private fun wiki(args: JsonObject): CallToolResult {
        val requested = wikiPageIds(args)
        if (requested.isEmpty()) {
            return envelope.result(Outcome.done(mapOf(
                "topics" to Wiki.topics.map { (name, line) -> "$name: $line" },
                "blueprints" to Blueprints.descriptions.map { (id, purpose) -> "blueprints/$id: $purpose" },
                "tools" to "tools/<tool> for each tool: ${TOOL_SPECS.joinToString(", ") { it.name }}",
                "recipes" to "mineclonia/recipes/index (20 key recipes), mineclonia/recipes/<item-id>, mineclonia/recipes/all, mineclonia/recipes/craftable (needs the carried materials); filter and limit narrow the last two",
            )))
        }
        val reader = Arguments(args)
        val filter = reader.string("filter")
        val limit = reader.int("limit", 60)!!.also { if (it !in 1..300) throw InvalidArgumentException("Argument 'limit' must be between 1 and 300.") }
        val found = linkedMapOf<String, Map<String, Any?>>()
        val missing = mutableListOf<String>()
        for (id in requested.map(Wiki::canonicalId).distinct()) {
            val page = recipeListing(id, filter, limit) ?: Wiki.page(id)?.let { mapOf("id" to id, "text" to it) }
            if (page == null) missing += id else found[id] = page
        }
        if (found.isEmpty()) {
            return envelope.result(Outcome.fail(
                FailureReason.NO_SUCH_TARGET,
                "No wiki page ${missing.joinToString(", ") { "'$it'" }}. Call wiki without pages to list topics, blueprints/<id>, tools/<tool> and recipes.",
            ))
        }
        val data = mutableMapOf<String, Any?>("pages" to found.values.toList())
        if (missing.isNotEmpty()) data["missing"] = missing
        return envelope.result(Outcome.done(data))
    }

    /** The generated pages `mineclonia/recipes/all` and `.../craftable` (null for any other id). */
    private fun recipeListing(id: String, filter: String?, limit: Int): Map<String, Any?>? {
        val craftable = when (id) {
            RecipePages.ALL -> false
            RecipePages.CRAFTABLE -> true
            else -> return null
        }
        val listing = RecipePages.listing(filter, limit, if (craftable) { needs -> (avatar.covers(needs).data["covered"] as? List<*>)?.map { it == true } } else null)
        val title = if (craftable) "Recipes you can make from what you carry now" else "All known recipes"
        val text = if (listing.unavailable) {
            "$title: unavailable, the carried items are not known (not connected to the game)."
        } else {
            "$title" + (filter?.let { " (item ids containing '$it')" } ?: "") + ": ${listing.total}" + (if (listing.truncated) ", first ${listing.lines.size} shown; narrow with filter or raise limit" else "") +
                "\nFormat: item xCOUNT [station] materials*count. Station none = the 2x2 hand grid; a crafting table or furnace must stand nearby" +
                (if (craftable) ". Materials only are checked, not the station." else ".") + "\n" + listing.lines.joinToString("\n")
        }
        return mapOf("id" to id, "text" to text, "count" to listing.total, "truncated" to listing.truncated)
    }

    /** Accepts `pages` as a list of ids, or a single string with ids separated by commas or whitespace. */
    private fun wikiPageIds(args: JsonObject): List<String> {
        val raw = Arguments(args).raw("pages") ?: return emptyList()
        val ids = when (raw) {
            is JsonArray -> raw.map { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content ?: throw InvalidArgumentException("Argument 'pages' must be a list of page id strings.") }
            is JsonPrimitive -> if (raw.isString) raw.content.split(',', ' ', '\n') else emptyList()
            else -> throw InvalidArgumentException("Argument 'pages' must be a list of page id strings.")
        }.filter { it.isNotBlank() }
        if (ids.size > MAX_WIKI_PAGES) throw InvalidArgumentException("Request at most $MAX_WIKI_PAGES wiki pages per call.")
        return ids
    }

    private fun blueprint(args: JsonObject): CallToolResult {
        val id = Arguments(args).string("id")?.takeIf { it.isNotBlank() }
        val blueprints = Blueprints.descriptions
        if (id == null) {
            return envelope.result(Outcome.done(mapOf("blueprints" to blueprints.map { (name, purpose) -> "$name: $purpose" })))
        }
        val text = Blueprints.get(id) ?: return envelope.result(Outcome.fail(
            FailureReason.NO_SUCH_TARGET,
            "No blueprint '$id'. Available ids: ${blueprints.keys.joinToString(", ")}.",
        ))
        return envelope.result(Outcome.done(mapOf("id" to id.trim().lowercase(), "text" to text)))
    }

    /**
     * Parses all arguments before the job is created. This ensures malformed requests are MCP tool errors rather
     * than background jobs that later fail before starting.
     */
    private fun prepare(name: String, args: JsonObject): suspend (Progress) -> Outcome {
        val a = Arguments(args)
        if (name != "wait" && name !in OBSERVATION_TOOLS) waitsInARow.set(0)
        return when (name) {
            "connect" -> {
                val host = a.string("host") ?: System.getenv("LUANTI_HOST")
                val port = a.int("port") ?: System.getenv("LUANTI_PORT")?.toIntOrNull()
                    ?: if (System.getenv("LUANTI_PORT") == null) null else throw InvalidArgumentException("Environment variable LUANTI_PORT must be an integer.")
                val username = a.string("username") ?: System.getenv("LUANTI_USER")
                val password = a.string("password") ?: System.getenv("LUANTI_PASSWORD")
                val wait = a.double("wait_for_map", 15.0)!!
                direct {
                    val r = avatar.connect(ConnectRequest(host, port, username, password, wait))
                    // A short reminder of the rules that matter most (the full prompt is in the system prompt, which gets little attention late in a session).
                    val reminder = WikiResources.read("connect-reminder.md")
                    if (r.ok && reminder != null) r.copy(data = r.data + ("reminder" to reminder)) else r
                }
            }
            "disconnect" -> direct { avatar.disconnect() }
            "status" -> direct { avatar.status() }
            "inventory" -> direct { avatar.inventory() }
            "goto" -> {
                val position = a.position()
                val tolerance = a.double("tolerance", 1.0)!!
                val timeout = a.double("timeout", 180.0)!!
                val preempt = a.bool("preempt", false)
                val dig = a.bool("dig", false)
                withProgress { progress -> avatar.goto(position, tolerance, timeout, preempt, progress, dig) }
            }
            "look_at" -> {
                val entity = a.int("entity")
                val position = if (entity == null) a.position() else null
                direct { avatar.lookAt(position, entity) }
            }
            "dig" -> {
                val position = a.position()
                val timeout = a.double("timeout", 30.0)!!
                val tool = a.string("tool")
                val collect = a.bool("collect", true)
                withProgress { progress -> avatar.dig(position, timeout, tool, collect, progress).withDigHint(patterns.dug(position)) }
            }
            "place" -> {
                val position = a.position()
                val item = a.requiredString("item")
                val against = a.string("against")?.let(::parsePosition)
                val sneak = a.bool("sneak", false)
                val facing = a.double("facing")
                direct { avatar.place(position, item, against, sneak, facing) }
            }
            "dig_batch" -> {
                val positions = a.positions("positions", 2, 4)
                val timeout = a.double("timeout", 30.0)!!
                if (timeout !in 1.0..60.0) throw InvalidArgumentException("Argument 'timeout' must be from 1 to 60 seconds per target.")
                withProgress { progress -> avatar.digBatch(positions, timeout, progress).withDigHint(positions.lastOrNull()?.let { patterns.dug(it) }) }
            }
            "place_batch" -> {
                val positions = a.positions("positions", 2, 48)
                val item = a.requiredString("item")
                withProgress { progress -> avatar.placeBatch(positions, item, progress) }
            }
            "chat" -> {
                val message = a.requiredString("message")
                direct { avatar.chat(message) }
            }
            "chat_read" -> direct { avatar.chatRead() }
            "wait" -> {
                val seconds = a.double("seconds", 10.0)!!
                if (seconds !in 1.0..30.0) throw InvalidArgumentException("Argument 'seconds' must be from 1 to 30 seconds.")
                val count = waits.incrementAndGet()
                val refused = waitsInARow.incrementAndGet() >= 2
                if (refused) direct {
                    Outcome.fail(FailureReason.INVALID_ARGUMENT, "wait refused: this is your second wait in a row (wait call #$count this session), and waiting does nothing for you. Do something else now: dig (dig_region, dig_forward), craft the next tool (craft), chop a tree or build a column to reach one (column), walk somewhere new (goto), place or fill something, or read chat and plan. Any action other than wait lets you wait again later.")
                } else direct {
                    val r = avatar.wait(seconds)
                    if (!r.ok) r else Outcome.done(
                        r.data + ("hint" to "wait call #$count this session. Waiting almost never helps here: dig stone or ore (luantibot_dig_forward, dig_region), craft the next tool, gather wood, or walk to the spawn beds and sleep if it is night."),
                    )
                }
            }
            "find_blocks" -> {
                val nodeName = a.requiredString("name")
                val radius = a.int("radius", 32)!!
                val limit = a.int("limit", 20)!!
                a.bool("nearest_first", true)
                direct { avatar.findBlocks(nodeName, radius, limit) }
            }
            "area_heightmap" -> {
                val diameter = a.int("diameter", 25)!!
                direct { avatar.areaHeightmap(diameter) }
            }
            "combat_policy" -> {
                val policy = a.enum("policy", setOf("attack_on_spot", "attack_enemies", "attack_approaching", "run_away", "default"))
                val distance = a.double("distance")
                if (distance != null && (distance < 1.0 || distance > 40.0)) throw InvalidArgumentException("Argument 'distance' must be between 1 and 40 nodes.")
                val retreat = a.int("retreat_hp")
                if (retreat != null && (retreat < 0 || retreat > 20)) throw InvalidArgumentException("Argument 'retreat_hp' must be between 0 and 20.")
                direct { avatar.combatPolicy(policy, distance, retreat) }
            }
            "set_respawn" -> direct { avatar.setRespawn() }
            "cube_bitmap" -> {
                val diameter = a.int("diameter", 15)!!
                direct { avatar.cubeBitmap(diameter) }
            }
            "node_at" -> {
                val position = a.position()
                direct { avatar.nodeAt(position) }
            }
            "craft" -> {
                val item = a.requiredString("item")
                val times = a.int("times", 1)!!
                withProgress { avatar.craft(item, times) }
            }
            "open_crafting_table" -> {
                val position = a.position()
                direct { avatar.openCraftingTable(position) }
            }
            "smelt" -> {
                val position = a.position()
                val item = a.requiredString("item")
                val fuel = a.requiredString("fuel")
                val count = a.int("count", 1)!!
                val timeout = a.double("timeout", 180.0)!!
                withProgress { progress -> avatar.smelt(position, item, fuel, count, timeout, progress) }
            }
            "mine_to_depth" -> {
                val targetY = a.requiredInt("target_y")
                val timeout = a.double("timeout", 900.0)!!
                a.bool("torches", true)
                withProgress { progress -> avatar.mineToDepth(targetY, timeout, progress) }
            }
            "scan_region" -> direct {
                avatar.scanRegion(
                    NodePos(a.requiredInt("x1"), a.requiredInt("y1"), a.requiredInt("z1")),
                    NodePos(a.requiredInt("x2"), a.requiredInt("y2"), a.requiredInt("z2")),
                    a.strings("ignore").orEmpty(),
                )
            }
            "read_signs" -> direct { avatar.readSigns(a.int("radius", 10)!!) }
            "fill_region" -> {
                val from = NodePos(a.requiredInt("x1"), a.requiredInt("y1"), a.requiredInt("z1"))
                val to = NodePos(a.requiredInt("x2"), a.requiredInt("y2"), a.requiredInt("z2"))
                val mode = a.string("mode") ?: "walls"
                val item = a.string("item")
                val timeout = a.double("timeout", 120.0)!!
                withProgress { progress -> avatar.fillRegion(from, to, mode, item, timeout, progress) }
            }
            "chop_tree" -> {
                val radius = a.int("radius", 6)!!
                withProgress { progress -> avatar.chopTree(radius, 10.0, progress) }
            }
            "goto_tree" -> {
                val radius = a.int("radius", 40)!!
                val timeout = a.double("timeout", 60.0)!!
                withProgress { progress -> avatar.gotoTree(radius, timeout, progress) }
            }
            "column_below" -> {
                val height = a.int("height", 4)!!
                val item = a.string("item")
                withProgress { progress ->
                    val r = avatar.columnBelow(height, item, progress)
                    val s = avatar.state().position
                    val hint = patterns.column(height, NodePos(Math.floor(s.x + 0.5).toInt(), Math.floor(s.y + 0.5).toInt(), Math.floor(s.z + 0.5).toInt()))
                    if (hint == null) r else r.copy(data = r.data + ("hint_shaft" to hint))
                }
            }
            "build_bridge" -> {
                val x = a.int("x") ?: throw InvalidArgumentException("x is required")
                val z = a.int("z") ?: throw InvalidArgumentException("z is required")
                val item = a.string("item")
                withProgress { progress -> avatar.buildBridge(x, z, item, progress) }
            }
            "dig_forward" -> {
                val direction = a.string("direction") ?: "N"
                val length = a.int("length", 16)!!
                val torchEvery = a.int("torch_every", 12)!!
                val timeout = a.double("timeout", 300.0)!!
                withProgress { progress -> avatar.digForward(direction, length, torchEvery, timeout, progress) }
            }
            "dig_region" -> {
                val from = NodePos(a.requiredInt("x1"), a.requiredInt("y1"), a.requiredInt("z1"))
                val to = NodePos(a.requiredInt("x2"), a.requiredInt("y2"), a.requiredInt("z2"))
                val mode = a.string("mode") ?: "solid"
                val timeout = a.double("timeout", 180.0)!!
                withProgress { progress -> avatar.digRegion(from, to, mode, timeout, progress) }
            }
            "find_flat_patch" -> {
                val centre = if (a.has("x") && a.has("z")) NodePos(a.requiredInt("x"), a.int("y") ?: 0, a.requiredInt("z")) else null
                direct {
                    avatar.findFlatPatch(
                        a.int("width", 5)!!, a.int("depth", 5)!!, a.int("height", 2)!!, a.int("radius", 16)!!,
                        centre, a.int("limit", 5)!!, a.int("max_cost"), a.int("y"),
                    )
                }
            }
            "defend" -> {
                val radius = a.double("radius", 8.0)!!
                val timeout = a.double("timeout", 60.0)!!
                val strategies = a.strings("strategies")?.map { n ->
                    ThreatResponse.normalize(n).also {
                        if (it !in ThreatResponse.STRATEGIES) throw InvalidArgumentException("Unknown strategy '$n' in 'strategies'; use ${ThreatResponse.STRATEGIES.joinToString(", ")}.")
                    }
                }
                if (strategies.isNullOrEmpty()) withProgress { progress -> avatar.defend(radius, timeout, progress) }
                else withProgress { progress -> avatar.defendWith(strategies, radius, timeout, progress) }
            }
            "entities" -> {
                val radius = a.double("radius", 24.0)!!
                val kind = a.enum("kind", setOf("mob", "item", "player"))
                val hostile = if (a.has("hostile")) a.bool("hostile") else null
                val strategies = a.strings("on_threat")?.map { name ->
                    ThreatResponse.normalize(name).also {
                        if (it !in ThreatResponse.STRATEGIES) throw InvalidArgumentException("Unknown strategy '$name' in 'on_threat'; use ${ThreatResponse.STRATEGIES.joinToString(", ")}.")
                    }
                }
                val trigger = a.double("trigger_distance", 6.0)!!
                val watch = a.double("watch_seconds", 0.0)!!
                if (trigger <= 0.0 || trigger > 32.0) throw InvalidArgumentException("Argument 'trigger_distance' must be between 0 and 32 nodes.")
                if (watch < 0.0 || watch > 600.0) throw InvalidArgumentException("Argument 'watch_seconds' must be between 0 and 600.")
                if (strategies.isNullOrEmpty()) {
                    direct { filterEntities(avatar.entities(radius), kind, hostile) }
                } else {
                    direct {
                        val reaction = avatar.reactToThreats(strategies, trigger, watch)
                        val listing = filterEntities(avatar.entities(radius), kind, hostile)
                        listing.copy(data = listing.data + ("reaction" to (reaction.data + mapOf("ok" to reaction.ok, "detail" to reaction.detail))))
                    }
                }
            }
            "batch" -> {
                val steps = a.raw("steps") as? JsonArray
                    ?: throw InvalidArgumentException("Argument 'steps' must be an array.")
                if (steps.size > 50) throw InvalidArgumentException("Argument 'steps' must contain at most 50 steps.")
                val stopOn = a.raw("stop_on") as? JsonObject ?: if (a.has("stop_on")) {
                    throw InvalidArgumentException("Argument 'stop_on' must be an object.")
                } else JsonObject(emptyMap())
                stopOn["failure"]?.let {
                    Arguments(JsonObject(mapOf("failure" to it))).bool("failure", true)
                }
                val timeout = a.double("timeout")
                if (timeout != null && timeout <= 0.0) throw InvalidArgumentException("Argument 'timeout' must be positive seconds.")
                steps.forEachIndexed { index, element ->
                    val step = element as? JsonObject
                        ?: throw InvalidArgumentException("Argument 'steps[$index]' must be an object.")
                    val tool = (step["tool"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                        ?: throw InvalidArgumentException("Argument 'steps[$index].tool' must be a string.")
                    if (tool !in BATCH_ALLOWED_TOOLS) {
                        throw InvalidArgumentException("Argument 'steps[$index].tool' must be one of ${BATCH_ALLOWED_TOOLS.joinToString(", ")}.")
                    }
                    val stepArgs = step["args"] as? JsonObject
                        ?: throw InvalidArgumentException("Argument 'steps[$index].args' must be an object.")
                    prepare(tool, stepArgs)
                }
                withProgress { progress -> executeBatch(steps, stopOn, timeout, progress) }
            }
            "interact" -> {
                val position = a.position()
                val sneak = a.bool("sneak", false)
                val item = a.string("item")
                direct { avatar.interact(position, sneak, item) }
            }
            "use_item" -> {
                val item = a.string("item")
                val slot = a.int("slot")
                if (item != null && slot != null) throw InvalidArgumentException("Arguments 'item' and 'slot' cannot both be supplied.")
                val mode = a.requiredEnum("mode", setOf("use", "activate", "hold"))
                val seconds = a.double("seconds", 0.0)!!
                val entity = a.int("entity")
                val position = if (a.has("x") || a.has("y") || a.has("z")) a.position() else null
                if (entity != null && position != null) throw InvalidArgumentException("Arguments 'entity' and 'x, y, z' cannot both be supplied.")
                direct {
                    if (slot != null) {
                    val selected = avatar.selectSlot(slot)
                    if (!selected.ok) selected else avatar.useItem(item, mode, seconds, position, entity)
                    } else avatar.useItem(item, mode, seconds, position, entity)
                }
            }
            "eat" -> {
                val item = a.string("item")
                direct { avatar.eat(item) }
            }
            "drop" -> {
                val item = a.requiredString("item")
                val count = a.int("count")
                val all = a.bool("all", false)
                direct { avatar.drop(item, count, all) }
            }
            "give" -> {
                val player = a.requiredString("player")
                val item = a.requiredString("item")
                val count = a.int("count")
                val timeout = a.double("timeout", 60.0)!!
                withProgress { progress -> avatar.give(player, item, count, timeout, progress) }
            }
            "select_slot" -> {
                val slot = a.requiredInt("slot")
                direct { avatar.selectSlot(slot) }
            }
            "respawn" -> direct { avatar.respawn() }
            "recover_items" -> {
                val timeout = a.double("timeout", 60.0)!!
                withProgress { progress -> avatar.recoverItems(timeout, progress) }
            }
            "move_item" -> {
                val from = a.slotRef("from")
                val to = a.slotRef("to")
                val count = a.int("count")
                val container = a.containerRef("container")
                direct { avatar.moveItem(from, to, count, container) }
            }
            "container" -> {
                val action = a.requiredEnum("action", setOf("list", "sort", "organize", "take", "put", "close"))
                val item = a.string("item")
                val count = a.int("count")
                if (a.has("x") || a.has("y") || a.has("z")) {
                    val position = a.position()
                    if (action == "sort") direct { avatar.containers(listOf(position), 0.0, "sort") }
                    else if (action == "organize") throw InvalidArgumentException("Action 'organize' works on several chests: omit x, y, z and give positions or a radius.")
                    else direct { avatar.container(position, action, item, count) }
                } else {
                    if (action != "list" && action != "sort" && action != "organize") throw InvalidArgumentException("Action '$action' needs x, y and z; without them only list, sort and organize work on several containers.")
                    val positions = if (a.has("positions")) a.positions("positions", 1, 12) else null
                    val radius = a.double("radius", 8.0)!!
                    if (radius < 1.0 || radius > 16.0) throw InvalidArgumentException("Argument 'radius' must be between 1 and 16 nodes.")
                    direct { avatar.containers(positions, radius, action) }
                }
            }
            "equip_armor" -> {
                val item = a.string("item")
                val unequip = a.bool("unequip", false)
                direct { avatar.equipArmor(item, unequip) }
            }
            "recipes" -> {
                val output = a.string("output")
                val ingredient = a.string("ingredient")
                val craftable = a.bool("craftable", false)
                direct { avatar.recipes(output, ingredient, craftable) }
            }
            "describe" -> {
                val item = a.string("item")
                val node = a.string("node")
                if ((item == null) == (node == null)) throw InvalidArgumentException("Provide exactly one of 'item' or 'node'.")
                direct { avatar.describe(item ?: node!!) }
            }
            "use_entity" -> {
                val entity = a.int("entity")
                val nameValue = a.string("name")
                if ((entity == null) == (nameValue == null)) throw InvalidArgumentException("Provide exactly one of 'entity' or 'name'.")
                val item = a.string("item")
                direct { avatar.useEntity(entity, nameValue, item) }
            }
            "attack" -> {
                val entity = a.int("entity")
                val nameValue = a.string("name")
                if ((entity == null) == (nameValue == null)) throw InvalidArgumentException("Provide exactly one of 'entity' or 'name'.")
                val hits = a.int("hits", 20)!!
                a.enum("until", setOf("dead", "gone"))
                val timeout = a.double("timeout", 30.0)!!
                val retreatHp = a.int("retreat_hp", 6)!!
                withProgress { progress -> avatar.attack(entity, nameValue, hits, timeout, retreatHp, progress) }
            }
            "shoot" -> {
                val entity = a.int("entity")
                val position = if (a.has("x") || a.has("y") || a.has("z")) a.position() else null
                if ((entity == null) == (position == null)) throw InvalidArgumentException("Provide either 'entity' or all of 'x', 'y', and 'z'.")
                val weapon = a.string("weapon")
                val charge = a.double("charge", 1.0)!!
                if (charge !in 0.0..1.0) throw InvalidArgumentException("Argument 'charge' must be between 0 and 1.")
                direct { avatar.shoot(entity, position, weapon, charge) }
            }
            "look" -> {
                val yaw = a.requiredDouble("yaw")
                val pitch = a.requiredDouble("pitch")
                direct { avatar.look(yaw, pitch) }
            }
            "hold_keys" -> {
                val allowed = setOf("forward", "back", "left", "right", "jump", "sneak", "sprint", "dig", "place", "zoom")
                val keys = (a.raw("keys") as? JsonArray)?.mapIndexed { index, value ->
                    val primitive = value as? JsonPrimitive ?: throw InvalidArgumentException("Argument 'keys[$index]' must be a string.")
                    if (!primitive.isString) throw InvalidArgumentException("Argument 'keys[$index]' must be a string.")
                    primitive.content
                }?.toSet() ?: throw InvalidArgumentException("Argument 'keys' must be an array of strings.")
                val unknown = keys - allowed
                if (unknown.isNotEmpty()) throw InvalidArgumentException("Argument 'keys' contains unknown key '${unknown.first()}'.")
                val seconds = a.requiredDouble("seconds")
                if (seconds !in 0.0..10.0) throw InvalidArgumentException("Argument 'seconds' must be from 0 to 10.")
                direct { avatar.holdKeys(keys, seconds) }
            }
            "stop" -> direct { avatar.stop() }
            "map" -> {
                val y = a.int("y")
                val radius = a.int("radius", 12)!!
                if (radius !in 0..24) throw InvalidArgumentException("Argument 'radius' must be from 0 to 24 nodes.")
                val view = when (a.enum("view", setOf("top", "slice_x", "slice_z"), "top")) {
                    "slice_x" -> MapView.SLICE_X
                    "slice_z" -> MapView.SLICE_Z
                    else -> MapView.TOP
                }
                direct { avatar.map(y, radius, view) }
            }
            "look_around" -> {
                val radius = a.int("radius", 16)!!
                direct { avatar.lookAround(radius) }
            }
            "path_check" -> {
                val target = a.position()
                direct { avatar.pathCheck(target) }
            }
            else -> throw InvalidArgumentException("Unknown tool '$name'.")
        }
    }

    private suspend fun executeBatch(
        steps: JsonArray,
        stopOn: JsonObject,
        timeoutSeconds: Double?,
        progress: Progress,
    ): Outcome {
        val ignored = stopOn.keys - "failure"
        val stopOnFailure = stopOn["failure"]?.let { Arguments(JsonObject(mapOf("failure" to it))).bool("failure", true) } ?: true
        val results = mutableListOf<JsonObject>()
        var stoppedAt: Int? = null
        var stoppedReason: String? = null
        var finalFailure: Outcome? = null
        val runSteps: suspend () -> Unit = {
            for ((index, element) in steps.withIndex()) {
                val step = element as? JsonObject
                    ?: throw InvalidArgumentException("Argument 'steps[$index]' must be an object.")
                val stepArgs = step["args"] as? JsonObject
                    ?: throw InvalidArgumentException("Argument 'steps[$index].args' must be an object.")
                val toolElement = step["tool"] as? JsonPrimitive
                    ?: throw InvalidArgumentException("Argument 'steps[$index].tool' must be a string.")
                if (!toolElement.isString) throw InvalidArgumentException("Argument 'steps[$index].tool' must be a string.")
                val tool = toolElement.content
                if (tool !in BATCH_ALLOWED_TOOLS) {
                    throw InvalidArgumentException("Argument 'steps[$index].tool' must be one of ${BATCH_ALLOWED_TOOLS.joinToString(", ")}.")
                }
                val result = executeStep(tool, stepArgs, progress)
                results += envelope.toJson(result)
                if (!result.ok) finalFailure = result
                if (!result.ok && stopOnFailure) {
                    stoppedAt = index
                    stoppedReason = result.reason?.name ?: "FAILURE"
                    break
                }
            }
        }
        try {
            if (timeoutSeconds == null) runSteps() else {
                if (timeoutSeconds <= 0.0) throw InvalidArgumentException("Argument 'timeout' must be positive seconds.")
                withTimeout((timeoutSeconds * 1_000).toLong().coerceAtLeast(1)) { runSteps() }
            }
        } catch (timeout: TimeoutCancellationException) {
            stoppedReason = "TIMEOUT"
            finalFailure = Outcome.fail(FailureReason.TIMEOUT, "The batch deadline expired.")
        }
        val allSucceeded = finalFailure == null
        val data = linkedMapOf<String, Any?>(
            "results" to results,
            "completed" to results.size,
            "stopped_at" to stoppedAt,
            "stopped_reason" to stoppedReason,
        )
        if (ignored.isNotEmpty()) data["ignored_stop_on"] = ignored.sorted()
        return if (allSucceeded) Outcome.done(data)
        else Outcome(
            ok = false,
            reason = finalFailure?.reason,
            detail = finalFailure?.detail ?: "The batch stopped after a failed step.",
            data = data,
        )
    }

    private suspend fun executeStep(tool: String, args: JsonObject, progress: Progress): Outcome {
        return try {
            prepare(tool, args)(progress)
        } catch (invalid: InvalidArgumentException) {
            Outcome.fail(FailureReason.INVALID_ARGUMENT, invalid.message ?: "Invalid arguments.")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            logger.error("Unhandled exception in batch step {}", tool, error)
            Outcome.fail(FailureReason.INTERNAL, "${error::class.simpleName ?: "Exception"}: ${error.message ?: "no message"}")
        }
    }

    private fun filterEntities(outcome: Outcome, kind: String?, hostile: Boolean?): Outcome {
        if (!outcome.ok || (kind == null && hostile == null)) return outcome
        val entities = outcome.data["entities"] as? List<*> ?: return outcome
        val filtered = entities.filter { value ->
            val row = value as? Map<*, *> ?: return@filter false
            (kind == null || row["kind"] == kind) && (hostile == null || row["hostile"] == hostile)
        }
        return outcome.copy(data = outcome.data + ("entities" to filtered))
    }

    private fun parsePosition(value: String): NodePos {
        val coords = value.split(',').map(String::trim)
        if (coords.size != 3) throw InvalidArgumentException("Argument 'against' must be 'x,y,z'.")
        val parsed = coords.mapIndexed { index, coordinate ->
            coordinate.toIntOrNull() ?: throw InvalidArgumentException("Argument 'against[$index]' must be an integer node coordinate.")
        }
        return NodePos(parsed[0], parsed[1], parsed[2])
    }

    fun chatResource(): JsonElement = lastChat.get()

    private companion object {
        const val DEFAULT_NEW_JOB_WAIT_SECONDS = 60.0
        const val MAX_WIKI_PAGES = 12
        const val COMPATIBILITY_WAIT_GRACE_SECONDS = 5.0
        /** Calls that only look: they do not count as doing something between two waits. */
        val OBSERVATION_TOOLS = setOf(
            "status", "chat_read", "inventory", "look_around", "map", "entities", "node_at", "cube_bitmap", "area_heightmap", "find_blocks", "describe", "recipes",
            "wiki", "blueprint", "notes", "read_signs", "job_status", "find_flat_patch", "scan_region", "reflex_log",
        )
        val NO_CONNECTION_NEEDED = setOf("connect", "disconnect", "status", "stop", "job_status", "job_cancel", "wiki", "blueprint", "notes", "recipes", "describe")
        val BATCH_ALLOWED_TOOLS = setOf("dig", "place", "goto", "interact", "select_slot", "move_item", "craft", "wait")
    }
}
