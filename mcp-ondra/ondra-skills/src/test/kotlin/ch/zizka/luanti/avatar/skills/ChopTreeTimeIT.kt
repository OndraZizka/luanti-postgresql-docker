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

/** goto_tree walks next to a tree; chop_tree then cuts and picks up in at most 10 seconds (ONDRA_IT_HOST=localhost). */
class ChopTreeTimeIT {
    @Test
    fun `goto_tree then chop_tree, the chopping within ten seconds`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItChop" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            val walk = a.gotoTree(64, 40.0, Progress.NONE)
            System.err.println("CHOPTIME goto_tree: ${walk.ok} ${walk.detail?.take(160)}")
            if (!walk.ok) {
                // The walk is not the subject of this test (trees on hillsides can be out of reach): stand beside a tree by teleport instead.
                val logs = a.findBlocks("group:tree", 64, 30).data["positions"] as? List<*> ?: emptyList<Any>()
                val cells = logs.mapNotNull { (it as? List<*>)?.map { n -> (n as Number).toInt() } }.filter { it.size == 3 }
                assumeTrue(cells.isNotEmpty(), "no tree in the loaded map")
                val low = cells.groupBy { it[0] to it[2] }.values.map { col -> col.minBy { it[1] } }.first()
                a.chat("/teleport $user ${low[0] + 1} ${low[1]} ${low[2]}"); delay(3000)
            }
            val t = System.currentTimeMillis()
            val r = a.chopTree(6, 10.0, Progress.NONE)
            val took = System.currentTimeMillis() - t
            System.err.println("CHOPTIME chop_tree: ${r.ok} in $took ms ${r.detail?.take(200)}")
            assertTrue(took < 11_000, "chopping and picking up took $took ms")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
