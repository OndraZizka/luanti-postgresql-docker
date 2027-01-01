package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * goto over a trench two nodes wide and deep (ONDRA_IT_HOST=localhost, scripts/it-server.sh): the way round is long, the jump is short, so the planner
 * must jump it and the follower must make it.
 */
class JumpGotoIT {
    @Test
    fun `goto jumps a trench instead of walking round`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItJmp" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            val p = a.state().position
            val base = NodePos(Math.floor(p.x + 0.5).toInt(), Math.floor(p.y + 0.5).toInt(), Math.floor(p.z + 0.5).toInt())
            val dug = a.digRegion(NodePos(base.x + 2, base.y - 2, base.z - 4), NodePos(base.x + 3, base.y - 1, base.z + 4), "solid", 240.0, Progress.NONE)
            System.err.println("JUMPIT trench: ${dug.ok} ${dug.detail}")
            assumeTrue(dug.ok, "the trench could not be dug here")
            val back = a.goto(NodePos(base.x, base.y, base.z), 0.6, 30.0, false, Progress.NONE)
            assumeTrue(back.ok, "could not get back to the start side: ${back.detail}")
            val started = System.currentTimeMillis()
            var sideways = 0.0
            val watcher = scope.launch { while (true) { sideways = maxOf(sideways, Math.abs(a.state().position.z - base.z)); delay(100) } }
            val r = a.goto(NodePos(base.x + 5, base.y, base.z), 0.8, 40.0, false, Progress.NONE)
            watcher.cancel()
            System.err.println("JUMPIT sideways excursion %.1f nodes (trench reaches 4)".format(sideways))
            assertTrue(sideways < 2.5, "the avatar walked round the trench instead of jumping it ($sideways nodes sideways)")
            System.err.println("JUMPIT goto: ${r.ok} ${r.detail} in ${System.currentTimeMillis() - started} ms, now ${a.state().position}")
            assertTrue(r.ok, r.detail ?: "")
            assertTrue(a.state().position.x > base.x + 4.0, "the avatar must be across the trench: ${a.state().position}")
            assertTrue(System.currentTimeMillis() - started < 12_000, "a jump takes seconds, walking round the trench much longer")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
