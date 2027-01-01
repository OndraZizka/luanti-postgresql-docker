package ch.zizka.luanti.avatar.mcp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RuleRemindersTest {
    @Test
    fun `one reminder per interval, in rotation`() {
        var t = 0L
        val r = RuleReminders(listOf("a", "b"), 100, { t })
        assertNull(r.due())
        t = 99; assertNull(r.due())
        t = 100; assertEquals("a", r.due())
        t = 150; assertNull(r.due())
        t = 200; assertEquals("b", r.due())
        t = 300; assertEquals("a", r.due())
    }

    @Test
    fun `the shipped reminders all name a wiki page`() {
        val lines = WikiResources.read("rule-reminders.md")!!.lines().filter { it.isNotBlank() && !it.startsWith("#") }
        assert(lines.size >= 6)
        assert(lines.all { it.contains("iki `") }) { lines.filterNot { it.contains("iki `") }.toString() }
    }
}
