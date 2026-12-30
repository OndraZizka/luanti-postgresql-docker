package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OfflineAvatarTest {
    @Test
    fun `reports offline and refuses every action`() = runTest {
        val avatar = OfflineAvatar()
        assertEquals(LinkState.OFFLINE, avatar.state().link)

        val results = listOf(
            avatar.chat("hi"),
            avatar.goto(NodePos(0, 0, 0)),
            avatar.dig(NodePos(0, 0, 0)),
            avatar.interact(NodePos(0, 0, 0)),
            avatar.attack(1),
            avatar.craft("mcl_core:stick"),
            avatar.status(),
        )
        for (result in results) {
            assertFalse(result.ok)
            assertEquals(FailureReason.NOT_CONNECTED, result.reason)
        }
    }

    @Test
    fun `disconnect is harmless when offline`() = runTest {
        assertEquals(false, OfflineAvatar().disconnect().data["connected"])
    }
}
