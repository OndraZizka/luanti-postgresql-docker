package ch.zizka.luanti.avatar.mcp

/**
 * Markdown pages bundled under `META-INF/wiki/`, addressed by a page id:
 * - `shelter`: a topic note, `META-INF/wiki/shelter.md`, with its one-line summary in `index.txt`
 * - `blueprints/<id>`: `META-INF/wiki/blueprints/<id>.blueprint.md`
 * - `tools/<tool>` (or the full `mcp/luanti/tools/<tool>`): `META-INF/wiki/mcp/luanti/tools/<tool>.md`
 * - `mineclonia/recipes/<item id>` (or `recipes/<item id>`; `:` may be written as `_`): `META-INF/wiki/mineclonia/recipes/<item_id>.md`
 */
internal object Wiki {
    private const val TOOLS = "mcp/luanti/tools"
    private val PAGE_ID = Regex("[a-z0-9][a-z0-9_-]*(/[a-z0-9][a-z0-9_-]*)*")

    /** Topic name to its one-line description, in index order. */
    val topics: Map<String, String> by lazy {
        checkNotNull(WikiResources.read("index.txt")) { "Missing wiki index" }.lineSequence()
            .filter { it.isNotBlank() }
            .associate { line -> line.substringBefore(": ").trim() to line.substringAfter(": ").trim() }
    }

    /** The page text for [id], or null when no such page exists. Ids are matched case-insensitively. */
    fun page(id: String): String? {
        val key = canonicalId(id)
        if (!PAGE_ID.matches(key)) return null
        val path = if (key.startsWith("tools/")) "$TOOLS/${key.removePrefix("tools/")}" else key
        return WikiResources.read("$path.md") ?: WikiResources.read("$path.blueprint.md")
    }

    /**
     * [id] lower-cased, without `.md`, with the aliases applied: `tools/` for the long tools path and
     * `mineclonia/recipes/` for `recipes/`, and `_` for the `:` of an item id.
     */
    fun canonicalId(id: String): String {
        val key = id.trim().lowercase().removeSuffix(".md").replaceFirst("$TOOLS/", "tools/")
        val recipe = when {
            key.startsWith("recipes/") -> "mineclonia/$key"
            else -> key
        }
        return if (recipe.startsWith("${RecipePages.DIRECTORY}/")) recipe.replace(':', '_') else recipe
    }
}
