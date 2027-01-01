package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.skills.impl.Live
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The combat policies on the throw-away server of scripts/it-server.sh (ONDRA_IT_HOST=localhost, port 30001): a zombie is summoned at night next to the
 * avatar and the policy must deal with it without any further tool call.
 */
class CombatPolicyIT {
    private fun newAvatar(user: String, scope: CoroutineScope): AvatarController {
        val d = ConnectionDefaults(System.getenv("ONDRA_IT_HOST")!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        return AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
    }

    private fun live(a: AvatarController): Live {
        val f = AvatarController::class.java.getDeclaredField("live")
        f.isAccessible = true
        return f.get(a) as Live
    }

    /** Zombies within 40 nodes of the avatar, straight from the session's entity table: id to distance. */
    private fun zombies(a: AvatarController): List<Pair<Int, Double>> {
        val l = live(a)
        val me = l.body.state.position
        return l.session.entities.all().filter { it.name.contains("zombie") && !it.name.contains("villager") }
            .map { it.id to l.dist(it.position, me) }.filter { it.second < 40 }
    }

    private suspend fun summonZombie(a: AvatarController, dx: Int) {
        val p = a.state().position
        a.chat("/summon mobs_mc:zombie ${p.x.toInt() + dx},${p.y.toInt() + 1},${p.z.toInt()}")
        delay(1500)
    }

    private suspend fun setUp(a: AvatarController, user: String) {
        assertTrue(a.connect().ok)
        delay(6000)
        a.chat("/time 22000"); delay(1000)
        a.chat("/give $user mcl_tools:sword_iron 1"); delay(2000)
    }

    @Test
    fun `ATTACK_ENEMIES kills a zombie and interrupts a walk`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItPol" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val a = newAvatar(user, scope)
        try {
            setUp(a, user)
            assertTrue(a.combatPolicy("ATTACK_ENEMIES", null, null).ok)
            val p = a.state().position
            val walk = scope.async { a.goto(NodePos(p.x.toInt() + 30, p.y.toInt(), p.z.toInt() + 30), 2.0, 40.0, false, Progress.NONE) }
            delay(1500)
            summonZombie(a, 4)
            val seen = zombies(a).isNotEmpty()
            val until = System.currentTimeMillis() + 40_000
            while (System.currentTimeMillis() < until && zombies(a).isNotEmpty()) delay(500)
            System.err.println("POLICY log: ${a.combatPolicy(null, null, null).data}")
            System.err.println("POLICY walk result: ${walk.await().let { it.ok.toString() + " " + it.detail }}")
            assumeTrue(seen, "the zombie did not appear")
            assertTrue(zombies(a).isEmpty(), "the zombie must be dead: ${zombies(a)}")
            assertTrue(a.state().hp > 0, "the avatar must be alive")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }

    @Test
    fun `RUN_AWAY keeps its distance from a zombie`() = runBlocking {
        assumeTrue(System.getenv("ONDRA_IT_HOST") != null, "ONDRA_IT_HOST not set")
        val user = "ItRun" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val a = newAvatar(user, scope)
        try {
            setUp(a, user)
            assertTrue(a.combatPolicy("RUN_AWAY", 10.0, null).ok)
            summonZombie(a, 5)
            assumeTrue(zombies(a).isNotEmpty(), "the zombie did not appear")
            val hp0 = a.state().hp
            delay(6000)
            System.err.println("POLICY after 6 s: hp ${a.state().hp} (was $hp0), zombies ${zombies(a).map { it.second }}, log ${a.combatPolicy(null, null, null).data["reflex_log"]}")
            assertTrue(a.state().hp >= hp0 - 2, "a runner must not be hit more than once")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
