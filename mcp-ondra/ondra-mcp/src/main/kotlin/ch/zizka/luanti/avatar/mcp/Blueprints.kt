package ch.zizka.luanti.avatar.mcp

/**
 * Static building plans bundled as `META-INF/wiki/blueprints/<id>.blueprint.md`.
 * The line starting with `Purpose:` in each file is its one-line listing.
 */
internal object Blueprints {
    private const val DIRECTORY = "blueprints"
    private const val SUFFIX = ".blueprint.md"
    private val ID = Regex("[a-z0-9][a-z0-9-]*")

    /** Blueprint id to its one-line description, sorted by id. */
    val descriptions: Map<String, String> by lazy {
        WikiResources.names(DIRECTORY, SUFFIX).filter { ID.matches(it) }.associateWith { id -> describe(read(id)) }
    }

    fun get(id: String): String? {
        val key = id.trim().lowercase().removePrefix("blueprints/")
        return if (key in descriptions) read(key) else null
    }

    private fun describe(content: String): String =
        content.lineSequence().firstOrNull { it.startsWith("Purpose:") }?.substringAfter(':')?.trim()
            ?: content.lineSequence().first().removePrefix("#").trim()

    private fun read(id: String): String = checkNotNull(WikiResources.read("$DIRECTORY/$id$SUFFIX")) { "Missing blueprint resource $id" }
}
