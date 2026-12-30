package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.game.KnowledgePack
import ch.zizka.luanti.avatar.game.mineclonia.MinecloniaProfile
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

/** Digs, places and interacts on a real server. Use the throw-away server of scripts/it-server.sh (port 30001). */
class WorldActionsIT {
    @Test
    fun `dig and place a node`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30000, System.getenv("ONDRA_IT_USER") ?: "ItBot", System.getenv("ONDRA_IT_PASSWORD") ?: "itpass", greeting = "")
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val avatar = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            val c = avatar.connect()
            System.err.println("connect: $c")
            assertTrue(c.ok, c.detail ?: "")
            System.err.println("status: ${avatar.status().data}")
            System.err.println("inventory: ${avatar.inventory().data}")
            val found = avatar.findBlocks(System.getenv("ONDRA_IT_NODE") ?: "mcl_core:dirt_with_grass", 10, 5)
            System.err.println("find: ${found.data}")
            @Suppress("UNCHECKED_CAST") val positions = found.data["positions"] as List<List<Int>>
            val me = avatar.state().position.toNodePos()
            val target = positions.map { NodePos(it[0], it[1], it[2]) }.first { it.y < me.y || it.x != me.x || it.z != me.z }
            System.err.println("digging $target from $me")
            val dug = avatar.dig(target, 20.0, null, true)
            System.err.println("dig: ok=${dug.ok} ${dug.reason} ${dug.detail} ${dug.data}")
            System.err.println("inventory after: ${avatar.inventory().data["items"]}")
            val placed = avatar.place(target, System.getenv("ONDRA_IT_PLACE") ?: "mcl_core:dirt", null, false, null)
            System.err.println("place: ok=${placed.ok} ${placed.reason} ${placed.detail} ${placed.data}")
            System.err.println("node now: ${avatar.nodeAt(target).data}")
        } finally {
            avatar.disconnect()
            scope.cancel()
        }
    }
}
