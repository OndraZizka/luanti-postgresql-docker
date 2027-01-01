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

/** chop_tree is over within 10 seconds (plus a little slack), whether or not a tree is in reach (ONDRA_IT_HOST=localhost). */
class ChopTreeTimeIT {
    @Test
    fun `chop_tree never takes longer than ten seconds`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItChop" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            for (radius in listOf(64, 20)) {
                val t = System.currentTimeMillis()
                val r = a.chopTree(radius, 120.0, Progress.NONE)
                val took = System.currentTimeMillis() - t
                System.err.println("CHOPTIME radius=$radius: ${r.ok} in $took ms ${r.detail?.take(200)}")
                assertTrue(took < 12_500, "chop_tree took $took ms")
            }
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
