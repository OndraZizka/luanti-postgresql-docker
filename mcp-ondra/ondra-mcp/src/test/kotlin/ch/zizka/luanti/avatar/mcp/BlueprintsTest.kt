package ch.zizka.luanti.avatar.mcp

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlueprintsTest {
    @Test
    fun `every blueprint is listed with a purpose and can be read`() {
        assertTrue(Blueprints.descriptions.isNotEmpty())
        Blueprints.descriptions.forEach { (id, purpose) ->
            assertTrue(purpose.isNotBlank() && !purpose.startsWith("#"), "$id has no Purpose line")
            assertTrue(assertNotNull(Blueprints.get(id), "$id unreadable").startsWith("#"))
        }
        assertTrue("shelter-ring-5x5" in Blueprints.descriptions)
    }

    @Test
    fun `lookup ignores case and rejects unknown or path-like ids`() {
        assertEquals(Blueprints.get("shelter-ring-5x5"), Blueprints.get(" Shelter-Ring-5x5 "))
        assertEquals(Blueprints.get("shelter-ring-5x5"), Blueprints.get("blueprints/shelter-ring-5x5"))
        assertNull(Blueprints.get("../wiki/index"))
        assertNull(Blueprints.get("nope"))
    }
}
