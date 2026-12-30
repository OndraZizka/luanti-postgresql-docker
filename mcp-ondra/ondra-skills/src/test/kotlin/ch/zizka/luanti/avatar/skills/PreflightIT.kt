package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test

/**
 * Test-bed helper: connects one account and reports whether it starts somewhere usable (not buried, open sky above),
 * so the play-test driver can drop accounts that are stuck in rock. Env: ONDRA_IT_HOST, ONDRA_IT_USER, ONDRA_IT_PASSWORD.
 */
class PreflightIT {
    @Test
    fun `report whether the account starts on open ground`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null && System.getenv("ONDRA_IT_USER") != null, "ONDRA_IT_HOST / ONDRA_IT_USER not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val name = System.getenv("ONDRA_IT_USER")
        val defaults = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, name, System.getenv("ONDRA_IT_PASSWORD") ?: "McpTest", greeting = "", reflexes = false)
        val avatar = AvatarController(defaults, { MinecloniaProfile(KnowledgePack.EMPTY) }, scope)
        try {
            val r = avatar.connect()
            if (!r.ok) { System.err.println("PREFLIGHT $name usable=false connect=${r.detail}"); return@runBlocking }
            delay(4000)
            val f = avatar.state().position.toNodePos()
            fun solid(p: NodePos) = avatar.nodeAt(p).data["walkable"] == true
            val buried = solid(f) || solid(f.offset(0, 1, 0))
            val sky = (2..10).all { !solid(f.offset(0, it, 0)) }
            System.err.println("PREFLIGHT $name usable=${!buried && sky} y=${f.y} buried=$buried sky=$sky registered=${r.data["registered_new_account"]}")
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }
}
