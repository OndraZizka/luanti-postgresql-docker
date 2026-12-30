package ch.zizka.luanti.autoplayer

import java.nio.file.Files
import java.nio.file.Path

/**
 * The game-control MCP server an autoplayer run talks to. Both backends are exposed to the agent under the same
 * server name (`luantibot`), so the shared prompts keep working; what differs is described per backend:
 * a tool guide mapping game actions to tool calls, and `{{#id}}...{{/id}}` blocks in the prompts that only apply
 * to one backend.
 */
enum class McpBackend(val id: String) {
    /** The upstream Python luantibot server (the `mcp-server/` submodule), configured by `opencode.json`. */
    PYTHON("python"),

    /** The Kotlin `mcp-ondra` server, injected over `opencode.json` through `OPENCODE_CONFIG_CONTENT`. */
    ONDRA("ondra"),
    ;

    fun requireInstalled(projectDir: Path) {
        when (this) {
            PYTHON -> require(Files.isDirectory(projectDir.resolve("mcp-server/luantibot"))) {
                "luanti-bot checkout not found under ${projectDir.resolve("mcp-server")}"
            }
            ONDRA -> require(Files.isExecutable(launcher(projectDir))) {
                "ondra-mcp launcher not found at ${launcher(projectDir)}; build it with: " +
                    "cd mcp-ondra && mvn -q -pl ondra-app -am package -DskipTests"
            }
        }
    }

    private fun launcher(projectDir: Path): Path = projectDir.resolve("../mcp-ondra/bin/ondra-mcp").normalize()

    /** JSON that replaces the `luantibot` server entry of `opencode.json`, or null to keep the file as it is. */
    fun configOverlay(projectDir: Path): String? = when (this) {
        PYTHON -> null
        ONDRA -> resource("/backends/ondra.json").replace("@ONDRA_MCP@", launcher(projectDir).toString())
    }

    fun guide(): String = resource("/backends/$id.md").trim()

    /** Keeps `{{#id}}...{{/id}}` blocks of this backend (without the markers) and drops those of the others. */
    fun render(text: String): String =
        BLOCK.replace(text) { m -> if (m.groupValues[1] == id) m.groupValues[2].trim('\n') else "" }
            .replace(Regex("\n{3,}"), "\n\n")

    companion object {
        private val BLOCK = Regex("\\{\\{#(\\w+)}}(.*?)\\{\\{/\\1}}", RegexOption.DOT_MATCHES_ALL)

        fun fromId(id: String): McpBackend =
            entries.firstOrNull { it.id == id.lowercase() }
                ?: throw IllegalArgumentException("--mcp must be one of ${entries.joinToString { it.id }}: $id")

        private fun resource(path: String): String = checkNotNull(McpBackend::class.java.getResourceAsStream(path)) {
            "backend resource $path is missing"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
