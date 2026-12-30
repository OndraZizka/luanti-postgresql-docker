package ch.zizka.luanti.autoplayer

/** Player names derived from model ids, so each model plays under its own account. */
object PlayerNames {
    /** Luanti rejects names longer than this. */
    const val MAX_LENGTH = 20

    /**
     * `opencode/deepseek-v4.1-flash#high` becomes `Mcp-deepseekv41flash`: the provider and variant are dropped, dots and
     * dashes removed, and the result is cut to Luanti's 20-character limit.
     */
    fun fromModel(model: String, prefix: String = "Mcp-"): String {
        val id = model.substringAfterLast('/').substringBefore('#').lowercase()
            .removePrefix("claude-").removePrefix("gpt-")
            .filter { it.isLetterOrDigit() }
        require(id.isNotEmpty()) { "cannot derive a player name from model '$model'" }
        return (prefix + id).take(MAX_LENGTH)
    }
}
