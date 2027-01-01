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
import kotlin.test.assertTrue

/** Holding forward makes the avatar sprint on its own: faster than the walking speed of 4 nodes/s (ONDRA_IT_HOST=localhost). */
class SprintIT {
    @Test
    fun `moving forward sprints without being asked`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItSpr" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            var best = 0.0
            for (yaw in listOf(0.0, 90.0, 180.0, 270.0)) {
                a.look(yaw, 0.0)
                val p0 = a.state().position
                a.holdKeys(setOf("forward"), 2.0)   // run-up
                val p1 = a.state().position
                a.holdKeys(setOf("forward"), 2.0)
                val p2 = a.state().position
                val speed = Math.hypot(p2.x - p1.x, p2.z - p1.z) / 2.0
                System.err.println("SPRINT yaw=$yaw run-up ${"%.1f".format(Math.hypot(p1.x - p0.x, p1.z - p0.z))} nodes, then ${"%.2f".format(speed)} nodes/s")
                best = maxOf(best, speed)
            }
            assertTrue(best > 4.6, "the avatar walked at most $best nodes/s: no sprint")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
