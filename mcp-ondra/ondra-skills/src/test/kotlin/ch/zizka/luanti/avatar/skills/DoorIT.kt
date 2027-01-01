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
import kotlin.test.assertTrue

/**
 * Walks into and out of a closed room through its door, with the door closed and then open. Runs on the throw-away server of
 * scripts/it-server.sh (ONDRA_IT_HOST=localhost, port 30001).
 */
class DoorIT {
    @Test
    fun `goto passes a closed and an open door`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, "ItDoor", "McpTest", greeting = "", reflexes = false)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            a.chat("/give ItDoor mcl_core:cobble 99"); delay(1500)
            a.chat("/give ItDoor mcl_doors:door_oak 2"); delay(2500)
            val me = a.state().position.toNodePos()
            // A 5x5 ring of two-high cobble walls east of the avatar, a one-wide doorway in its west wall, a door in it.
            val x0 = me.x + 4; val z0 = me.z - 2; val y = me.y
            System.err.println("room at x=$x0..${x0 + 4} z=$z0..${z0 + 4} y=$y; avatar at $me")
            val ring = a.fillRegion(NodePos(x0, y, z0), NodePos(x0 + 4, y + 1, z0 + 4), "walls", "mcl_core:cobble", 120.0, Progress.NONE)
            System.err.println("ring: ${ring.ok} ${ring.data}")
            val doorway = NodePos(x0, y, z0 + 2)
            System.err.println("doorway dig: ${a.digRegion(doorway, doorway.offset(0, 1, 0), "solid", 30.0, Progress.NONE).data}")
            val placed = a.place(doorway, "mcl_doors:door_oak", null, false, null)
            System.err.println("door placed: ${placed.ok} ${placed.detail}")
            val inside = NodePos(x0 + 2, y, z0 + 2)
            val outside = NodePos(x0 - 3, y, z0 + 2)

            val closedIn = a.goto(inside, 1.0, 60.0, false, Progress.NONE)
            System.err.println("closed door, in: ${closedIn.ok} ${closedIn.detail} ${closedIn.data}")
            assertTrue(a.state().position.toNodePos().let { kotlin.math.abs(it.x - inside.x) <= 1 && kotlin.math.abs(it.z - inside.z) <= 1 }, "must be inside after goto through the closed door")

            // Make sure the door is open now, then leave and come back.
            System.err.println("door node: ${a.nodeAt(doorway).data["name"]}")
            val outOpen = a.goto(outside, 1.0, 60.0, false, Progress.NONE)
            System.err.println("out through the door: ${outOpen.ok} ${outOpen.detail} ${outOpen.data}")
            assertTrue(a.state().position.toNodePos().let { kotlin.math.abs(it.x - outside.x) <= 1 && kotlin.math.abs(it.z - outside.z) <= 1 }, "must be outside after goto through the door")
            val inAgain = a.goto(inside, 1.0, 60.0, false, Progress.NONE)
            System.err.println("in again: ${inAgain.ok} ${inAgain.detail} ${inAgain.data}")
            assertTrue(a.state().position.toNodePos().let { kotlin.math.abs(it.x - inside.x) <= 1 && kotlin.math.abs(it.z - inside.z) <= 1 }, "must be inside again")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
