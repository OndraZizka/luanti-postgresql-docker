package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test

/** Prints the body state over time to calibrate physics against a real server. Skipped without ONDRA_IT_HOST. */
class PhysicsProbeIT {
    @Test
    fun probe() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, System.getenv("ONDRA_IT_USER") ?: "McpTest", System.getenv("ONDRA_IT_PASSWORD") ?: "McpTest", greeting = "")
        val avatar = AvatarController(d, { MinecloniaProfile(KnowledgePack.EMPTY) }, scope)
        try {
            avatar.connect()
            fun line(tag: String) {
                val s = avatar.status().data
                System.err.println("$tag pos=${s["exact_position"]} vel=${s["velocity"]} ground=${s["on_ground"]} on=${s["standing_on"]} hp=${s["hp"]}")
            }
            repeat(12) { line("idle  "); delay(250) }
            val job = scope.launch { avatar.holdKeys(setOf("forward"), 2.0) }
            repeat(10) { line("fwd   "); delay(250) }
            job.join()
            repeat(6) { line("after "); delay(250) }
            repeat(3) { avatar.holdKeys(setOf("jump"), 0.2); line("jump  ") }
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }
}
