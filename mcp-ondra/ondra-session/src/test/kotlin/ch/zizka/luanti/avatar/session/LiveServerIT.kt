package ch.zizka.luanti.avatar.session

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Talks to a real server. Skipped unless ONDRA_IT_HOST is set, e.g.
 * `ONDRA_IT_HOST=luanti.zizka.ch ONDRA_IT_USER=McpTest ONDRA_IT_PASSWORD=McpTest mvn -pl ondra-session test -Dtest=LiveServerIT`.
 */
class LiveServerIT {
    private fun config(): ConnectionConfig? {
        val host = System.getenv("ONDRA_IT_HOST") ?: return null
        return ConnectionConfig(
            host,
            System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000,
            System.getenv("ONDRA_IT_USER") ?: "McpTest",
            System.getenv("ONDRA_IT_PASSWORD") ?: "McpTest",
        )
    }

    @Test
    fun `joins, loads definitions and stays connected`() = runBlocking {
        val cfg = config()
        assumeTrue(cfg != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AvatarSession(cfg!!, scope)
        try {
            val outcome = session.connect(40_000)
            System.err.println("outcome=$outcome")
            assertEquals(ConnectOutcome.Joined, outcome)
            delay(8_000)
            val d = session.data.value
            System.err.println("avatar=${d.avatar} nodes=${d.nodes.size} items=${d.items.items.size} privs=${d.privileges}")
            System.err.println("inventory=${d.inventory.lists.mapValues { (_, l) -> l.slots.count { it != null } to l.slots.size }}")
            System.err.println("blocks=${session.map.blockCount} unhandled=${session.unhandled}")
            assertTrue(d.nodes.size > 100)
            assertTrue(session.isInGame)
        } finally {
            session.close()
            scope.cancel()
        }
    }
}
