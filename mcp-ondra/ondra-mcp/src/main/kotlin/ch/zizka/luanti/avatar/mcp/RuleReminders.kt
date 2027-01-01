package ch.zizka.luanti.avatar.mcp

/**
 * A slow rotation of short rule reminders: every [intervalNanos] one line from `rule-reminders.md` is attached to the next tool result as
 * `rule_reminder`, each with the wiki page to read if the model decides to. One rule at a time, so it stays informative instead of noise.
 */
internal class RuleReminders(
    private val lines: List<String>,
    private val intervalNanos: Long = DEFAULT_INTERVAL_NANOS,
    private val now: () -> Long = System::nanoTime,
) {
    private var last = now()
    private var next = 0

    /** The reminder that is due now, or null. */
    @Synchronized
    fun due(): String? {
        if (lines.isEmpty()) return null
        val t = now()
        if (t - last < intervalNanos) return null
        last = t
        return lines[next++ % lines.size]
    }

    companion object {
        const val DEFAULT_INTERVAL_NANOS = 240_000_000_000L

        fun load(): RuleReminders {
            val lines = WikiResources.read("rule-reminders.md").orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            val seconds = System.getenv("ONDRA_REMINDER_SECONDS")?.toLongOrNull() ?: (DEFAULT_INTERVAL_NANOS / 1_000_000_000L)
            return RuleReminders(lines, seconds * 1_000_000_000L)
        }
    }
}
