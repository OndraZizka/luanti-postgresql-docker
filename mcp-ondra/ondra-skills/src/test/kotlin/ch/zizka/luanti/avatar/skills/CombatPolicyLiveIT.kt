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

/** Watches the combat policies on a real server for a few minutes (ONDRA_LIVE_HOST, account ONDRA_LIVE_USER / McpTest); only prints what happened. */
class CombatPolicyLiveIT {
    @Test
    fun `policies on the live server`() = runBlocking {
        val host = System.getenv("ONDRA_LIVE_HOST")
        assumeTrue(host != null, "ONDRA_LIVE_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, 30000, System.getenv("ONDRA_LIVE_USER") ?: "Mcp-polTest", "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            System.err.println("LIVE connect ${a.connect().ok}")
            delay(5000)
            for ((policy, dist) in listOf("ATTACK_ENEMIES" to 30.0, "RUN_AWAY" to 20.0, "ATTACK_APPROACHING" to 8.0)) {
                System.err.println("LIVE set $policy ${a.combatPolicy(policy, dist, null).ok}")
                repeat(8) {
                    delay(10_000)
                    val s = a.status().data
                    System.err.println("LIVE $policy hp=${s["hp"]} pos=${s["position"]} hostile=${(s["hostiles_nearby"] as? List<*>)?.take(3)} t=${s["time_of_day"]}")
                }
                System.err.println("LIVE log ${a.combatPolicy(null, null, null).data["reflex_log"]}")
            }
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
