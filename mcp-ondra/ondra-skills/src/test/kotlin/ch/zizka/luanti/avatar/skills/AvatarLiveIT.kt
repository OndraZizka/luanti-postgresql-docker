package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/** Scenario runner against a real server; skipped unless ONDRA_IT_HOST is set (see LiveServerIT in ondra-session). */
class AvatarLiveIT {
    private fun defaults(): ConnectionDefaults? {
        val host = System.getenv("ONDRA_IT_HOST") ?: return null
        return ConnectionDefaults(
            host, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000,
            System.getenv("ONDRA_IT_USER") ?: "McpTest", System.getenv("ONDRA_IT_PASSWORD") ?: "McpTest", greeting = "",
        )
    }

    private fun controller(scope: CoroutineScope, d: ConnectionDefaults): AvatarController {
        val pack = KnowledgePack.load(Path.of("knowledge/mineclonia").toAbsolutePath().let { if (it.toFile().exists()) it else Path.of("../knowledge/mineclonia") })
        return AvatarController(d, { MinecloniaProfile(pack) }, scope)
    }

    @Test
    fun `walks a short way`() = runBlocking {
        val d = defaults()
        assumeTrue(d != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val avatar = controller(scope, d!!)
        try {
            val c = avatar.connect()
            System.err.println("connect: $c")
            assertTrue(c.ok, c.detail ?: "")
            System.err.println("status: ${avatar.status().data}")
            val here = avatar.state().position.toNodePos()
            for ((dx, dz) in listOf(6 to 0, 6 to 6, 0 to 6, 0 to 0)) {
                val target = NodePos(here.x + dx, here.y, here.z + dz)
                val check = avatar.pathCheck(target)
                System.err.println("pathCheck $target: ${check.data}")
                val r = avatar.goto(target, 1.0, 30.0, false, Progress { System.err.println("  progress: $it") })
                System.err.println("goto $target: ok=${r.ok} ${r.reason} ${r.detail} ${r.data}")
            }
            System.err.println("final status: ${avatar.status().data}")
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }
}
