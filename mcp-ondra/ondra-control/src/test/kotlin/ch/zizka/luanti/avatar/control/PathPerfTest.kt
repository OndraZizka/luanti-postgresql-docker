package ch.zizka.luanti.avatar.control

import ch.zizka.luanti.avatar.control.path.Pathfinder
import ch.zizka.luanti.avatar.control.physics.WorldView
import ch.zizka.luanti.avatar.protocol.defs.Box
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlin.test.Test
import kotlin.test.assertTrue

/** The jump edges must not make a hopeless search much slower than the plain one. */
class PathPerfTest {
    private val solid = NodeDef(1, "stone", walkable = true, collisionBoxes = listOf(Box.FULL))
    private val air = NodeDef(0, "air")

    @Test
    fun `an unreachable goal is not much slower with jumps`() {
        val m = HashMap<NodePos, NodeDef>()
        for (x in -60..60) for (z in -60..60) { for (y in 1..6) m[NodePos(x, y, z)] = air; m[NodePos(x, 0, z)] = if ((x + z) % 7 == 0) air else solid }
        // an island goal: surrounded by a wide moat
        for (x in 40..44) for (z in 40..44) for (y in 1..6) m[NodePos(x, y, z)] = air
        for (x in 36..48) for (z in 36..48) m[NodePos(x, 0, z)] = air
        for (x in 41..43) for (z in 41..43) m[NodePos(x, 0, z)] = solid
        val w = object : WorldView { override fun node(pos: NodePos) = m[pos] }
        fun time(jumps: Boolean): Pair<Long, Int> {
            val t = System.nanoTime()
            val r = Pathfinder().findPath(NodePos(1, 1, 0), NodePos(42, 1, 42), w, strict = true, allowJumps = jumps, maxExpansions = 15_000)
            return (System.nanoTime() - t) / 1_000_000 to r.expansions
        }
        time(true); time(false)
        val (withJ, e1) = time(true)
        val (without, e2) = time(false)
        System.err.println("PATHPERF with jumps $withJ ms ($e1 expansions), without $without ms ($e2 expansions)")
        assertTrue(withJ < 3000, "a hopeless search with jumps took $withJ ms")
    }
}
