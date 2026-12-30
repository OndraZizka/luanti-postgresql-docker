package ch.zizka.luanti.avatar.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConnectionConfigTest {
    @Test
    fun `defaults match the autoplayer`() {
        val config = ConnectionConfig("localhost")
        assertEquals("OndraBot", config.playerName)
        assertEquals(30000, config.port)
    }

    @Test
    fun `names the server would reject are refused early`() {
        assertFailsWith<IllegalArgumentException> { ConnectionConfig("h", playerName = "") }
        assertFailsWith<IllegalArgumentException> { ConnectionConfig("h", playerName = "a".repeat(21)) }
        assertFailsWith<IllegalArgumentException> { ConnectionConfig("h", playerName = "bad name") }
        assertFailsWith<IllegalArgumentException> { ConnectionConfig("h", port = 0) }
    }
}
