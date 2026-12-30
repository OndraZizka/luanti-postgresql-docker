package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.test.Test

/** Test-bed helper: sends the account back to the world spawn (/killme + respawn) so play-tests start from the same place. */
class ResetPositionIT {
    @Test
    fun `send the avatar back to the spawn`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val defaults = ConnectionDefaults(
            host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, System.getenv("ONDRA_IT_USER") ?: "ItBot",
            System.getenv("ONDRA_IT_PASSWORD") ?: "itpass", greeting = "", reflexes = false,
        )
        val avatar = AvatarController(defaults, { MinecloniaProfile(KnowledgePack.EMPTY) }, scope)
        try {
            avatar.connect()
            System.err.println("before: ${avatar.state().position}")
            // No /killme in Mineclonia: climb out by digging a staircase eastwards until open sky is overhead.
            repeat(30) { step ->
                val f = avatar.state().position.toNodePos()
                val open = (2..8).all { avatar.nodeAt(NodePos(f.x, f.y + it, f.z)).data["name"] == "air" }
                if (open) return@repeat
                for (c in listOf(NodePos(f.x, f.y + 2, f.z), NodePos(f.x + 1, f.y + 1, f.z), NodePos(f.x + 1, f.y + 2, f.z))) {
                    if (avatar.nodeAt(c).data["name"] != "air") avatar.dig(c, 15.0, null, false)
                }
                avatar.goto(NodePos(f.x + 1, f.y + 1, f.z), 0.7, 10.0, false, Progress.NONE)
            }
            repeat(4) { val r = avatar.goto(NodePos(100, 12, -105), 4.0, 120.0, false, Progress.NONE, true); System.err.println("goto: ${r.ok} ${r.reason} ${r.detail} ${avatar.state().position}"); if (r.ok) return@repeat }
            if (avatar.state().hp <= 0) System.err.println("respawn: ${avatar.respawn().data}")
            System.err.println("after: ${avatar.state().position}")
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }
}
