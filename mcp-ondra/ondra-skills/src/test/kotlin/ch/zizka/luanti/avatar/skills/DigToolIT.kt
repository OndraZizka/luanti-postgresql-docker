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
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** dig_region does not dig by hand: without a shovel the ground is refused with needs_tools; with one it is dug (ONDRA_IT_HOST=localhost). */
class DigToolIT {
    @Test
    fun `dig_region refuses to dig dirt by hand and digs it with a shovel`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItDig" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            val p = a.state().position
            val b = NodePos(Math.floor(p.x + 0.5).toInt(), Math.floor(p.y + 0.5).toInt(), Math.floor(p.z + 0.5).toInt())
            val from = NodePos(b.x + 1, b.y - 1, b.z)
            val to = NodePos(b.x + 2, b.y - 1, b.z)
            val refused = a.digRegion(from, to, "solid", 60.0, Progress.NONE)
            System.err.println("DIGTOOL by hand: ${refused.ok} ${refused.reason} ${refused.detail}")
            assertTrue(!refused.ok && refused.data["needs_tools"] != null, "must be refused: ${refused.detail}")
            a.chat("/give $user mcl_tools:shovel_wood 1"); delay(2500)
            val done = a.digRegion(from, to, "solid", 90.0, Progress.NONE)
            System.err.println("DIGTOOL with shovel: ${done.ok} ${done.detail} ${done.data}")
            assertTrue(done.ok, done.detail ?: "")
            assertEquals(2, (done.data["dug"] as? Number)?.toInt(), "both nodes dug")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
