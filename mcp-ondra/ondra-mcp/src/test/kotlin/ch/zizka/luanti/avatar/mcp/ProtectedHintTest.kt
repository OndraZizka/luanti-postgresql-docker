package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProtectedHintTest {
    @Test
    fun `the areas mod text or an explicit protected refusal counts`() {
        assertTrue(looksProtected(Outcome.fail(FailureReason.SERVER_REJECTED, "server HUD says: Areas:\nSpawnArea [1] (Ondra)")))
        assertTrue(looksProtected(Outcome.fail(FailureReason.SERVER_REJECTED, "x", mapOf("stopped" to "protected_area_suspected: the server refused"))))
    }

    @Test
    fun `the generic could-be-protected text does not`() {
        assertFalse(looksProtected(Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not remove stone (too fast, out of reach, or protected)")))
        assertFalse(looksProtected(Outcome.done(mapOf("dug" to true))))
        // a successful status call that lists the area the avatar stands in
        assertFalse(looksProtected(Outcome.done(mapOf("hud_texts" to listOf("Areas:\nSpawnArea [1] (Ondra)")))))
    }
}
