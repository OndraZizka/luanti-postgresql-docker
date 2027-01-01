package ch.zizka.luanti.avatar.control

import ch.zizka.luanti.avatar.control.path.JumpModel
import ch.zizka.luanti.avatar.control.path.PathFollower
import ch.zizka.luanti.avatar.control.path.PathFailure
import ch.zizka.luanti.avatar.control.path.PathResult
import ch.zizka.luanti.avatar.control.path.Pathfinder
import ch.zizka.luanti.avatar.control.physics.PlayerBodyState
import ch.zizka.luanti.avatar.control.physics.PlayerPhysics
import ch.zizka.luanti.avatar.control.physics.WorldView
import ch.zizka.luanti.avatar.protocol.command.MovementParams
import ch.zizka.luanti.avatar.protocol.defs.Box
import ch.zizka.luanti.avatar.protocol.defs.LiquidType
import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Jump planning: the model against the physics simulation, the planner's decisions over gaps, and a follower that really makes the jump. */
class JumpPathTest {
    private val physics = PlayerPhysics()
    private val params = MovementParams(accelDefault = 3f, accelAir = 2f, accelFast = 10f, speedWalk = 4f, speedCrouch = 1.35f, speedFast = 20f,
        speedClimb = 2f, speedJump = 6.5f, fluidity = 1f, fluiditySmooth = 0.5f, liquidSink = 10f, gravity = 9.81f)
    private val solid = NodeDef(1, "stone", walkable = true, collisionBoxes = listOf(Box.FULL))
    private val air = NodeDef(0, "air")
    private val lava = NodeDef(3, "mcl_core:lava_source", liquidType = LiquidType.SOURCE, liquidViscosity = 7, damagePerSecond = 4)

    private class W(val nodes: HashMap<NodePos, NodeDef>) : WorldView { override fun node(pos: NodePos) = nodes[pos] }

    /** A floor (y=0) along z up to 0, a gap of [gap] cells, a landing block [dy] higher or lower, [under] in the gap's floor level below the floor (y=-1). */
    private fun world(gap: Int, dy: Int, under: NodeDef? = null, pit: Boolean = true): W {
        val m = HashMap<NodePos, NodeDef>()
        for (x in -1..1) for (z in -12..gap + 6) for (y in -8..8) m[NodePos(x, y, z)] = air
        for (x in -1..1) for (z in -12..0) m[NodePos(x, 0, z)] = solid
        for (x in -1..1) for (z in gap + 1..gap + 6) for (y in -8..dy) m[NodePos(x, y, z)] = solid
        if (pit) for (x in -1..1) for (z in 1..gap) m[NodePos(x, -3, z)] = solid
        if (under != null) for (x in -1..1) for (z in 1..gap) m[NodePos(x, -1, z)] = under
        return W(m)
    }

    private fun follow(world: W, path: PathResult, start: Vec3d): PlayerBodyState {
        val follower = PathFollower(path)
        var s = PlayerBodyState(start, onGround = true)
        repeat(800) {
            val out = follower.tick(s, 0.05)
            if (out.done) return s
            s = physics.step(s, out.input, out.yawDegrees, 0.05, params, world)
        }
        return s
    }

    @Test
    fun `the model agrees with the simulation over its range`() {
        for (dy in 1 downTo -3) for (gap in 1..5) {
            val w = world(gap, dy, pit = false)
            var s = PlayerBodyState(Vec3d(0.0, 0.5, -10.0), onGround = true)
            var jumped = false
            var landed = false
            for (t in 0..400) {
                val jump = !jumped && s.position.z >= 0.55
                if (jump) jumped = true
                s = physics.step(s, InputState(moving = true, jump = jump), 0.0, 0.05, params, w)
                if (jumped && s.onGround && s.position.y > dy + 0.4) { landed = true; break }
                if (s.position.y < -7.0) break
            }
            val success = JumpModel.successPercent(gap, dy, 3)
            if (success >= 75) assertTrue(landed, "dy=$dy gap=$gap: success $success but the simulation fell")
            if (success == 0) assertTrue(!landed, "dy=$dy gap=$gap: success 0 but the simulation landed")
        }
    }

    @Test
    fun `a gap of two is planned as a jump and the follower crosses it`() {
        val w = world(2, 0)
        val path = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 5), w, strict = true)
        assertTrue(path.complete, "${path.failureReason}")
        assertEquals(1, path.jumps.size)
        val s = follow(w, path, Vec3d(0.0, 0.5, -6.0))
        assertTrue(s.position.z > 4.5 && s.onGround && s.position.y < 0.6, "ended at ${s.position} waypoints ${path.waypoints}")
    }

    @Test
    fun `a gap of two up one ledge and a gap of four down three are crossed`() {
        for ((gap, dy) in listOf(2 to 1, 3 to -1, 4 to -3)) {
            val w = world(gap, dy, pit = dy > -3)
            val goal = NodePos(0, 1 + dy, gap + 4)
            val path = Pathfinder().findPath(NodePos(0, 1, -6), goal, w, strict = true, hazardMinSuccess = 50)
            assertTrue(path.complete, "gap=$gap dy=$dy: ${path.failureReason}")
            val s = follow(w, path, Vec3d(0.0, 0.5, -6.0))
            assertTrue(s.position.z > gap + 3.5 && s.onGround, "gap=$gap dy=$dy ended at ${s.position}")
        }
    }

    @Test
    fun `too wide a gap is not planned`() {
        val path = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 9), world(5, 0), strict = true)
        assertEquals(PathFailure.UNREACHABLE, path.failureReason)
        assertTrue(Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 9), world(2, 0), strict = true, allowJumps = false).failureReason != null)
    }

    @Test
    fun `over lava only a comfortable margin is jumped`() {
        val safe = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 6), world(2, 0, lava), strict = true)
        assertTrue(safe.complete, "${safe.failureReason}")
        assertTrue(safe.jumps.values.single().hazard)
        assertTrue(safe.jumps.values.single().successPercent >= 75)
        // Three over ground with a lower landing is comfortable; three level is a coin flip: not planned over lava, nor over ground unless asked.
        val plain = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 0, 7), world(3, -1), strict = true)
        assertTrue(plain.complete, "${plain.failureReason}")
        val risky = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 7), world(3, 0, lava), strict = true)
        assertNotNull(risky.failureReason, "a risky jump over lava must not be planned")
        val forced = Pathfinder().findPath(NodePos(0, 1, -6), NodePos(0, 1, 7), world(3, 0, lava), strict = true, hazardMinSuccess = 0, jumpMinSuccess = 0)
        assertTrue(forced.complete)
    }
}
