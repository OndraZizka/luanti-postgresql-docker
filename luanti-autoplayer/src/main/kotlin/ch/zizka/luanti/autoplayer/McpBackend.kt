package ch.zizka.luanti.autoplayer

import java.nio.file.Files
import java.nio.file.Path

/**
 * The game-control MCP server an autoplayer run talks to. Both backends are exposed to the agent under the same
 * server name (`luantibot`), so the shared prompts keep working; what differs is described per backend:
 * a tool guide mapping game actions to tool calls, and `{{#id}}...{{/id}}` blocks in the prompts that only apply
 * to one backend.
 */
enum class McpBackend(val id: String, val toolPrefix: String) {
    /** The upstream Python luantibot server (the `mcp-server/` submodule), configured by `opencode.json`. */
    PYTHON("python", "luantibot_"),

    /** The Kotlin `mcp-ondra` server, injected over `opencode.json` through `OPENCODE_CONFIG_CONTENT`. */
    ONDRA("ondra", "luantimcp_"),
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
    fun configOverlay(projectDir: Path, extraSystem: String? = null): String? = when (this) {
        PYTHON -> null
        ONDRA -> resource("/backends/ondra.json")
            .replace("@ONDRA_MCP@", launcher(projectDir).toString())
            .replace("@SYSTEM@", systemPromptLiteral(projectDir, extraSystem))
    }

    /** The agent's system prompt from `opencode.json` (already a JSON string literal), renamed to this backend's tools. */
    private fun systemPromptLiteral(projectDir: Path, extraSystem: String?): String {
        val text = Files.readString(projectDir.resolve("opencode.json"))
        val literal = Regex("\"system\"\\s*:\\s*(\"(?:[^\"\\\\]++|\\\\.)*+\")").find(text)?.groupValues?.get(1)
            ?: error("opencode.json has no agents.autoplayer.system string")
        val base = literal.replace("luantibot", "luantimcp")
        // The system prompt survives compaction verbatim (OpenCode summarizes only the conversation), so the long prompt goes after it.
        return if (extraSystem == null) base else base.dropLast(1) + jsonEscape("\n\n---\n\n" + extraSystem) + "\""
    }

    private fun jsonEscape(text: String): String = buildString {
        for (c in text) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }

    /**
     * The MCP's own wiki index (page ids with their one-line summaries, the blueprints and the tool pages), read from the built MCP jar, so the
     * prompt lists exactly the pages that exist. Null for backends without one or when the jar cannot be read.
     */
    fun wikiIndex(projectDir: Path): String? {
        if (this != ONDRA) return null
        val lib = projectDir.resolve("../mcp-ondra/ondra-app/target/lib").normalize()
        val jar = runCatching { Files.list(lib).use { s -> s.filter { it.fileName.toString().startsWith("ondra-mcp-") }.findFirst().orElse(null) } }.getOrNull() ?: return null
        return runCatching {
            java.util.zip.ZipFile(jar.toFile()).use { zip ->
                val root = "META-INF/wiki/"
                val index = zip.getEntry(root + "index.txt")?.let { zip.getInputStream(it).bufferedReader().readText() } ?: return null
                fun names(dir: String, suffix: String) = zip.entries().asSequence().map { it.name }
                    .filter { it.startsWith(root + dir) && it.endsWith(suffix) && it.removePrefix(root + dir).count { c -> c == '/' } == 0 }
                    .map { it.removePrefix(root + dir).removeSuffix(suffix) }.sorted().toList()
                buildString {
                    appendLine("## Wiki pages (the complete list, generated from the MCP): `luantibot_wiki` with `pages=[\"<id>\"]`, at most 12 per call")
                    appendLine()
                    index.lines().filter { it.isNotBlank() }.forEach { appendLine("- `" + it.substringBefore(':') + "`:" + it.substringAfter(':')) }
                    appendLine("- Blueprints `blueprints/<id>`: " + names("blueprints/", ".blueprint.md").joinToString(", "))
                    appendLine("- Tool pages `tools/<name>` (arguments and failures of each tool): " + names("mcp/luanti/tools/", ".md").joinToString(", "))
                }.trim()
            }
        }.getOrNull()
    }

    fun guide(): String = resource("/backends/$id.md").trim()

    /** Keeps `{{#id}}...{{/id}}` blocks of this backend (without the markers) and drops those of the others. */
    fun render(text: String): String =
        BLOCK.replace(text) { m -> if (m.groupValues[1] == id) m.groupValues[2].trim('\n') else "" }
            .replace(Regex("\n{3,}"), "\n\n")
            .replace("luantibot_", toolPrefix)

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
