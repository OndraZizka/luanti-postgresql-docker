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
 * `fill_region` keeps the solid nodes that already stand in the box and fills around them, except in `replace_type` mode, which digs
 * other types away and replaces them; `dig_region` digs a box although some of its nodes are already air. Runs on the throw-away server
 * of scripts/it-server.sh (ONDRA_IT_HOST=localhost, port 30001). The spot is a perfectly flat 3x3 patch found by `find_flat_patch`.
 */
class RegionsIT {
    private fun name(a: AvatarController, p: NodePos) = a.nodeAt(p).data["name"] as String?

    @Test
    fun `fill keeps existing nodes, replace_type swaps them, dig tolerates air`() = runBlocking {
        val host = System.getenv("ONDRA_IT_HOST")
        assumeTrue(host != null, "ONDRA_IT_HOST not set")
        val user = "ItReg" + (System.currentTimeMillis() % 100000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val d = ConnectionDefaults(host!!, System.getenv("ONDRA_IT_PORT")?.toInt() ?: 30001, user, "McpTest", greeting = "", reflexes = true)
        val packDir = listOf("knowledge/mineclonia", "../knowledge/mineclonia").map { Path.of(it) }.firstOrNull { Files.isDirectory(it) }
        val a = AvatarController(d, { MinecloniaProfile(packDir?.let { KnowledgePack.load(it) } ?: KnowledgePack.EMPTY) }, scope)
        try {
            assertTrue(a.connect().ok)
            delay(6000)
            a.chat("/give $user mcl_core:cobble 99"); delay(1500)
            a.chat("/give $user mcl_core:dirt 99"); delay(1500)
            a.chat("/give $user mcl_tools:pick_iron 1"); delay(2500)
            val patch = a.findFlatPatch(3, 3, 2, 32, null, 1, 6)
            assumeTrue(patch.ok, "no flat 3x3 patch near the spawn: ${patch.detail}")
            @Suppress("UNCHECKED_CAST") val floor = ((patch.data["patches"] as List<Map<String, Any>>)[0]["floor"] as Map<String, List<Int>>)["from"]!!
            val lo = NodePos(floor[0], floor[1], floor[2])                 // the ground layer
            // Level it first if the patch is not perfectly flat: dig the free volume, fill the floor.
            a.goto(NodePos(lo.x - 2, lo.y + 1, lo.z + 1), 2.0, 40.0, false, Progress.NONE)
            a.digRegion(NodePos(lo.x, lo.y + 1, lo.z), NodePos(lo.x + 2, lo.y + 2, lo.z + 2), "solid", 90.0, Progress.NONE)
            a.fillRegion(lo, NodePos(lo.x + 2, lo.y, lo.z + 2), "floor", "mcl_core:dirt", 90.0, Progress.NONE)
            val hi = NodePos(lo.x + 2, lo.y + 2, lo.z + 2)                 // two air layers above it
            val cells = (lo.x..hi.x).flatMap { x -> (lo.y..hi.y).flatMap { y -> (lo.z..hi.z).map { z -> NodePos(x, y, z) } } }
            val stand = NodePos(lo.x - 2, lo.y + 1, lo.z + 1)
            a.goto(stand, 1.5, 40.0, false, Progress.NONE)
            val ground = cells.filter { it.y == lo.y }.associateWith { name(a, it) }
            val centre = NodePos(lo.x + 1, lo.y + 1, lo.z + 1)
            a.digRegion(NodePos(lo.x, lo.y + 1, lo.z), NodePos(lo.x + 2, lo.y + 2, lo.z + 2), "solid", 90.0, Progress.NONE)
            a.goto(stand, 1.5, 20.0, false, Progress.NONE)
            val pre = a.place(centre, "mcl_core:cobble", null, false, null)
            assumeTrue(pre.ok, "could not place the pre-existing cobble: ${pre.detail}")

            // 1. solid fill with dirt: the ground and the cobble stay, every free cell becomes dirt.
            val f1 = a.fillRegion(lo, hi, "solid", "mcl_core:dirt", 120.0, Progress.NONE)
            System.err.println("fill solid: ${f1.ok} ${f1.data}")
            ground.forEach { (p, n) -> assertEquals(n, name(a, p), "the ground node at $p must be kept") }
            assertEquals("mcl_core:cobble", name(a, centre), "the pre-existing cobble must be kept")
            cells.filter { it.y > lo.y && it != centre }.forEach { assertEquals("mcl_core:dirt", name(a, it), "the free cell $it must be filled") }

            // 2. replace_type with cobble: every other type is dug away and replaced, so the whole box is cobble.
            a.goto(stand, 1.5, 20.0, false, Progress.NONE)
            val f2 = a.fillRegion(lo, hi, "replace_type", "mcl_core:cobble", 240.0, Progress.NONE)
            System.err.println("fill replace_type: ${f2.ok} ${f2.data}")
            assertTrue(cells.all { name(a, it) == "mcl_core:cobble" }, "all cells must be cobble: ${cells.map { name(a, it) }}")

            // 3. dig a few cells first, then the whole box: the holes (air) must not stop the dig.
            a.goto(stand, 1.5, 20.0, false, Progress.NONE)
            cells.filter { it.y == hi.y }.take(3).forEach { a.dig(it, 15.0, null, true) }
            delay(500)
            assertTrue(cells.count { name(a, it) == "air" } >= 1, "some cells should already be air before the region dig")
            val dg = a.digRegion(lo, hi, "solid", 240.0, Progress.NONE)
            System.err.println("dig region: ${dg.ok} ${dg.data}")
            delay(500)
            assertTrue(cells.all { name(a, it) == "air" }, "all cells must be air: ${cells.map { name(a, it) }}")
        } finally {
            a.disconnect(); scope.cancel()
        }
    }
}
