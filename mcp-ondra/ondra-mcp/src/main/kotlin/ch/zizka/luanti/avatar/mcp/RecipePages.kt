package ch.zizka.luanti.avatar.mcp

/** One way to make an item: what it takes, how many it yields and where it is made (none = the 2x2 hand grid). */
internal data class RecipeVariant(val produces: Int, val station: String, val needs: Map<String, Int>)

/** The parsed header of a `mineclonia/recipes/<item>.md` page. */
internal data class RecipeHeader(val item: String, val variants: List<RecipeVariant>)

/**
 * The Mineclonia recipe pages, `META-INF/wiki/mineclonia/recipes/<item id with ':' as '_'>.md`. Each starts with
 * a header that is both shown to the agent and parsed here to filter recipes:
 *
 *     ---
 *     item: mcl_core:stick
 *     recipes: 2
 *     recipe: produces=4 station=none needs=group:wood*2
 *     recipe: produces=1 station=none needs=mcl_bamboo:bamboo_small*2
 *     ---
 */
internal object RecipePages {
    const val DIRECTORY = "mineclonia/recipes"
    const val ALL = "$DIRECTORY/all"
    const val CRAFTABLE = "$DIRECTORY/craftable"

    /** Items whose recipe page exists; the file name has `_` where the item id has `:`. */
    private val pageNames: List<String> by lazy { WikiResources.names(DIRECTORY, ".md").filter { it != "index" } }

    /** Every parsed recipe header, sorted by item id. */
    val headers: List<RecipeHeader> by lazy {
        pageNames.mapNotNull { name -> WikiResources.read("$DIRECTORY/$name.md")?.let(::parseHeader) }.sortedBy { it.item }
    }

    /** Parses the header of a page, or null when it has none. */
    fun parseHeader(page: String): RecipeHeader? {
        val lines = page.lineSequence().toList()
        if (lines.firstOrNull()?.trim() != "---") return null
        val end = lines.drop(1).indexOfFirst { it.trim() == "---" }.takeIf { it >= 0 }?.plus(1) ?: return null
        val header = lines.subList(1, end)
        val item = header.firstOrNull { it.startsWith("item:") }?.substringAfter(':')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val variants = header.filter { it.startsWith("recipe:") }.map { line ->
            val fields = line.substringAfter(':').trim().split(' ').filter { it.isNotEmpty() }
                .associate { it.substringBefore('=') to it.substringAfter('=', "") }
            RecipeVariant(
                produces = fields["produces"]?.toIntOrNull() ?: return null,
                station = fields["station"] ?: return null,
                needs = (fields["needs"] ?: return null).split(',').filter { it.isNotEmpty() }.associate { part ->
                    part.substringBeforeLast('*') to (part.substringAfterLast('*').toIntOrNull() ?: return null)
                },
            )
        }
        return RecipeHeader(item, variants)
    }

    /** `item xN [station] needs`, one line per recipe variant. */
    fun line(item: String, variant: RecipeVariant): String =
        "$item x${variant.produces} [${variant.station}] " + variant.needs.entries.joinToString(", ") { (name, count) -> "$name*$count" }

    /**
     * The recipe lines whose item id contains [filter] (when given) and, when [covers] is given, whose materials it
     * accepts. [covers] receives the needs of all candidate variants at once and returns one answer for each.
     */
    fun listing(filter: String?, limit: Int, covers: ((List<Map<String, Int>>) -> List<Boolean>?)?): Listing {
        val wanted = filter?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val candidates = headers.filter { wanted == null || wanted in it.item.lowercase() }
            .flatMap { header -> header.variants.map { header.item to it } }
        val chosen = if (covers == null) candidates else {
            val answers = covers(candidates.map { it.second.needs }) ?: return Listing(emptyList(), 0, false, unavailable = true)
            candidates.filterIndexed { index, _ -> answers[index] }
        }
        return Listing(chosen.take(limit).map { (item, variant) -> line(item, variant) }, chosen.size, chosen.size > limit)
    }

    data class Listing(val lines: List<String>, val total: Int, val truncated: Boolean, val unavailable: Boolean = false)
}
