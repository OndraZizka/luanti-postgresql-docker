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

/**
 * Fills three chests with mixed items on a throw-away server (scripts/it-server.sh, port 30001; the user must be the
 * server admin so that /give works, ONDRA_IT_USER=Ondra) and checks that `containers organize` gathers every item
 * type into one chest and stacks it.
 */
class ContainerOrganizeIT {
    @Test
    fun `organize gathers each item type into one chest and stacks it`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val user = System.getenv("ONDRA_IT_USER") ?: "Ondra"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, user, System.getenv("ONDRA_IT_PASSWORD") ?: "itpass", greeting = "")
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val avatar = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(avatar.connect().ok)
            for (give in listOf("mcl_chests:chest 3", "mcl_core:stick 120", "mcl_core:cobble 100", "mcl_core:coal_lump 30")) {
                avatar.chat("/give $user $give")
                delay(600)
            }
            delay(1000)
            System.err.println("chat: ${avatar.chatRead().data}")
            System.err.println("inventory: ${avatar.inventory().data["items"]}")

            val me = avatar.state().position.toNodePos()
            val spots = listOf(NodePos(me.x + 2, me.y, me.z), NodePos(me.x + 2, me.y, me.z + 2), NodePos(me.x, me.y, me.z + 2))
            for (spot in spots) {
                val placed = avatar.place(spot, "mcl_chests:chest", null, false, null)
                System.err.println("place chest $spot: ${placed.ok} ${placed.detail}")
                assertTrue(placed.ok, placed.detail ?: "")
            }
            val fill = listOf(
                listOf("mcl_core:stick" to 30, "mcl_core:cobble" to 20, "mcl_core:coal_lump" to 10),
                listOf("mcl_core:stick" to 60, "mcl_core:coal_lump" to 10),
                listOf("mcl_core:stick" to 30, "mcl_core:cobble" to 80, "mcl_core:coal_lump" to 10),
            )
            for ((spot, items) in spots.zip(fill)) {
                for ((item, count) in items) {
                    val put = avatar.container(spot, "put", item, count)
                    System.err.println("put $item $count into $spot: ${put.ok} ${put.detail}")
                    assertTrue(put.ok, put.detail ?: "")
                }
                avatar.container(spot, "close")
            }

            val before = avatar.containers(spots, 8.0, "list")
            System.err.println("before: ${before.data["totals"]}")
            val result = avatar.containers(null, 8.0, "organize")
            System.err.println("organize: ${result.ok} ${result.detail} ${result.data["organized"]}")
            assertTrue(result.ok, result.detail ?: "")
            val data = result.data
            @Suppress("UNCHECKED_CAST") val containers = data["containers"] as List<Map<String, Any?>>
            containers.forEach { System.err.println("  ${it["position"]} stacks=${it["stacks"]} ${contentsOf(it)}") }
            assertEquals(mapOf("mcl_core:stick" to 120, "mcl_core:cobble" to 100, "mcl_core:coal_lump" to 30), data["totals"])

            val holders = containers.flatMap { c -> contentsOf(c).keys.map { it to c["position"] } }.groupBy({ it.first }, { it.second })
            holders.forEach { (item, where) -> assertEquals(1, where.distinct().size, "$item is still spread over $where") }
            assertEquals(2 + 2 + 1, containers.sumOf { (it["stacks"] as Int) }, "120 sticks, 100 cobble and 30 coal make 5 stacks")
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }

    /** Item name to the number carried, from one container entry of the listing. */
    @Suppress("UNCHECKED_CAST")
    private fun contentsOf(entry: Map<String, Any?>): Map<String, Int> {
        val lists = entry["lists"] as? Map<String, List<Map<String, Any?>>> ?: return emptyMap()
        val main = lists["main"] ?: return emptyMap()
        return main.groupBy { it["name"] as String }.mapValues { (_, stacks) -> stacks.sumOf { it["count"] as Int } }
    }
}
