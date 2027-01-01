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
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** build_bridge on the throw-away server of scripts/it-server.sh (ONDRA_IT_HOST=localhost): a column up, then a bridge over the air at its top. */
class BridgeIT {
    @Test
    fun `a bridge crosses open air at the top of a column`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItBri" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            a.chat("/give $user mcl_core:cobble 40"); delay(2000)
            val up = a.columnBelow(4, null)
            System.err.println("BRIDGE column: ${up.ok} ${up.detail}")
            assumeTrue(up.ok, "the column did not work here")
            val p = a.state().position
            val tx = p.x.toInt() + 5
            val r = a.buildBridge(tx, p.z.toInt(), null)
            System.err.println("BRIDGE result: ${r.ok} ${r.detail} ${r.data}")
            assertTrue(r.ok, r.detail ?: "")
            assertEquals(tx, a.state().position.x.toInt(), "the avatar must stand at the far end")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
