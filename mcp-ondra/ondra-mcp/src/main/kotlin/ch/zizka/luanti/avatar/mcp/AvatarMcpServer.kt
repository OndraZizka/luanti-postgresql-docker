package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.AvatarApi
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ReadResourceResult
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextResourceContents
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Clock

private const val SERVER_NAME = "ondra-luanti-avatar"
private const val SERVER_VERSION = "0.1.0"

/**
 * MCP adapter for [AvatarApi]. SDK types and protocol details stay within this module.
 *
 * @param avatar the gameplay port to expose.
 * @param clock time source for job expiry and elapsed-time reporting.
 * @param scope optional coroutine scope, useful for virtual-time tests.
 */
class AvatarMcpServer(
    private val avatar: AvatarApi,
    clock: Clock = Clock.systemUTC(),
    scope: CoroutineScope? = null,
) {
    private val jobs = JobManager(clock, scope)
    private val envelope = Envelope(avatar, jobs::activeJobState)
    private val handlers = ToolHandlers(avatar, jobs, envelope)

    /** Creates an SDK server with every documented tool and the cheap read-only avatar resources. */
    fun create(): Server {
        val server = Server(
            serverInfo = Implementation(name = SERVER_NAME, version = SERVER_VERSION),
            options = ServerOptions(
                capabilities = ServerCapabilities(
                    tools = ServerCapabilities.Tools(listChanged = false),
                    resources = ServerCapabilities.Resources(listChanged = false, subscribe = false),
                ),
            ),
            instructions = SERVER_INSTRUCTIONS,
        )

        TOOL_SPECS.forEach { spec ->
            server.addTool(
                name = spec.name,
                description = spec.description,
                inputSchema = spec.inputSchema,
                outputSchema = OUTPUT_SCHEMA,
                toolAnnotations = spec.annotations,
            ) { request ->
                handlers.handle(
                    spec.name,
                    request.arguments ?: JsonObject(emptyMap()),
                    this,
                    request.meta?.progressToken,
                )
            }
        }

        addResource(server, "avatar://state", "Avatar state", "Latest avatar snapshot") {
            avatar.state().toJson()
        }
        addResource(server, "avatar://inventory", "Avatar inventory", "Player inventory and equipment") {
            observationJson(avatar.inventory())
        }
        addResource(server, "avatar://entities", "Nearby entities", "Visible entities around the avatar") {
            observationJson(avatar.entities())
        }
        addResource(server, "avatar://chat", "Recent chat", "Cached chat observation; reading this resource does not drain chat") {
            handlers.chatResource()
        }
        return server
    }

    private fun addResource(
        server: Server,
        uri: String,
        name: String,
        description: String,
        read: suspend () -> kotlinx.serialization.json.JsonElement,
    ) {
        server.addResource(uri, name, description, "application/json") {
            ReadResourceResult(
                contents = listOf(TextResourceContents(uri = uri, text = read().toString(), mimeType = "application/json")),
            )
        }
    }

    private fun observationJson(outcome: ch.zizka.luanti.avatar.skills.Outcome) =
        if (outcome.ok) outcome.data.toJsonElement() else envelope.toJson(outcome)

    private companion object {
        val OUTPUT_SCHEMA = ToolSchema(
            properties = buildJsonObject {
                put("ok", buildJsonObject {
                    put("type", JsonArray(listOf(JsonPrimitive("boolean"), JsonPrimitive("null"))))
                })
                put("reason", buildJsonObject { put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("null")))) })
                put("detail", buildJsonObject { put("type", JsonArray(listOf(JsonPrimitive("string"), JsonPrimitive("null")))) })
                put("state", buildJsonObject { put("type", "object") })
            },
        )
    }
}
