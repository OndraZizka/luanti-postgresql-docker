package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.AvatarApi
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.refusal
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Builds the single structured-and-text result shape promised by the MCP surface. */
internal class Envelope(private val avatar: AvatarApi, private val currentJob: () -> Any? = { null }, private val reminders: RuleReminders = RuleReminders.load()) {
    fun result(
        outcome: Outcome,
        extra: Map<String, Any?> = emptyMap(),
        okOverride: JsonElement? = null,
    ): CallToolResult {
        val reminder = reminders.due()
        var more = if (reminder == null) extra else extra + ("rule_reminder" to reminder)
        if (looksProtected(outcome)) more = more + ("protected_hint" to PROTECTED_HINT)
        val content = toJson(outcome, more, okOverride)
        val error = outcome.reason?.refusal == true
        return callResult(content, error)
    }

    fun runningJob(snapshot: Map<String, Any?>, detail: String = "The action is still running; poll job_status or cancel it with job_cancel."): CallToolResult {
        val result = buildJsonObject {
            put("ok", JsonNull)
            put("reason", JsonNull)
            put("detail", detail)
            put("state", compactState())
            put("job", snapshot.toJsonElement())
        }
        return callResult(result, false)
    }

    fun callResult(content: JsonObject, isError: Boolean): CallToolResult =
        CallToolResult(
            content = listOf(TextContent(PRETTY_JSON.encodeToString(JsonObject.serializer(), content))),
            isError = isError,
            structuredContent = content,
        )

    fun toJson(
        outcome: Outcome,
        extra: Map<String, Any?> = emptyMap(),
        okOverride: JsonElement? = null,
    ): JsonObject = buildJsonObject {
        put("ok", okOverride ?: JsonPrimitive(outcome.ok))
        put("reason", outcome.reason?.name?.let(::JsonPrimitive) ?: JsonNull)
        put("detail", outcome.detail?.let(::JsonPrimitive) ?: JsonNull)
        put("state", compactState())
        outcome.data.forEach { (key, value) ->
            if (key !in ENVELOPE_KEYS) put(key, value.toJsonElement())
        }
        extra.forEach { (key, value) ->
            if (key !in ENVELOPE_KEYS) put(key, value.toJsonElement())
        }
    }

    fun invalidArgument(detail: String): CallToolResult =
        result(Outcome.fail(FailureReason.INVALID_ARGUMENT, detail))

    fun internal(error: Throwable): CallToolResult =
        result(Outcome.fail(
            FailureReason.INTERNAL,
            "${error::class.simpleName ?: "Exception"}: ${error.message ?: "no message"}",
        ))

    fun compactState(): JsonObject {
        val state = avatar.state()
        val position = state.position.toNodePos()
        return buildJsonObject {
            put("position", JsonArray(listOf(
                JsonPrimitive(position.x),
                JsonPrimitive(position.y),
                JsonPrimitive(position.z),
            )))
            put("hp", state.hp)
            put("link", state.link.name)
            put("job", currentJob()?.toJsonElement() ?: JsonNull)
        }
    }
}

internal fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is String -> JsonPrimitive(this)
    is Boolean -> JsonPrimitive(this)
    is Byte -> JsonPrimitive(toInt())
    is Short -> JsonPrimitive(toInt())
    is Int -> JsonPrimitive(this)
    is Long -> JsonPrimitive(this)
    is Float -> if (isFinite()) JsonPrimitive(toDouble()) else JsonNull
    is Double -> if (isFinite()) JsonPrimitive(this) else JsonNull
    is Number -> JsonPrimitive(toDouble())
    is Enum<*> -> JsonPrimitive(name)
    is NodePos -> JsonArray(listOf(JsonPrimitive(x), JsonPrimitive(y), JsonPrimitive(z)))
    is Vec3d -> JsonArray(listOf(JsonPrimitive(x), JsonPrimitive(y), JsonPrimitive(z)))
    is Map<*, *> -> buildJsonObject {
        entries.forEach { (key, value) -> if (key is String) put(key, value.toJsonElement()) }
    }
    is Iterable<*> -> JsonArray(map { it.toJsonElement() })
    is Array<*> -> JsonArray(map { it.toJsonElement() })
    else -> JsonPrimitive(toString())
}

private val PRETTY_JSON = Json { prettyPrint = true }
private val ENVELOPE_KEYS = setOf("ok", "reason", "detail", "state")

private val PROTECTED_PATTERN = Regex("Areas:|SpawnArea|protected_area|is protected|protected by|protected area|protected land", RegexOption.IGNORE_CASE)

/** Only failed results count (a status call lists the HUD area the bot merely stands in). The server's areas mod names a protected area in the HUD text, or the refusal text itself says so; the generic "(too fast, out of reach, or protected)" does not count. */
internal fun looksProtected(outcome: Outcome): Boolean =
    !outcome.ok && (PROTECTED_PATTERN.containsMatchIn(outcome.detail.orEmpty()) || PROTECTED_PATTERN.containsMatchIn(outcome.data.values.joinToString(" ") { it.toString() }))

internal const val PROTECTED_HINT = "blocked by a protected area: the spawn area reaches far beyond the plaza (trees and stone near (0, 0) are mostly protected). " +
    "Walk further away from the spawn (70+ nodes from (0, 0), any direction) and work there: there are enough trees and stone outside. Do not retry here."
