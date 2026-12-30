package ch.zizka.luanti.avatar.app

import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigTest {
    @Test
    fun `environment overrides the defaults`() {
        val config = connectionFromEnvironment(
            mapOf("LUANTI_HOST" to "mc.example", "LUANTI_PORT" to "30001", "LUANTI_USER" to "Guard_1", "LUANTI_PASSWORD" to "pw", "ONDRA_GREETING" to ""),
        )
        assertEquals("mc.example", config.host)
        assertEquals(30001, config.port)
        assertEquals("Guard_1", config.username)
        assertEquals("pw", config.password)
        assertEquals("", config.greeting)
    }

    @Test
    fun `an empty environment gives the local defaults`() {
        val config = connectionFromEnvironment(emptyMap())
        assertEquals("localhost", config.host)
        assertEquals(30000, config.port)
        assertEquals("OndraBot", config.username)
    }

    @Test
    fun `blank variables fall back to the defaults`() {
        val config = connectionFromEnvironment(mapOf("LUANTI_HOST" to "", "LUANTI_PORT" to " "))
        assertEquals("localhost", config.host)
        assertEquals(30000, config.port)
    }
}
