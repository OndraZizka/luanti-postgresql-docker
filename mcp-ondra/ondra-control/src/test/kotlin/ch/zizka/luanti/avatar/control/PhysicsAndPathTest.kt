package ch.zizka.luanti.avatar.control

import ch.zizka.luanti.avatar.control.path.PathFailure
import ch.zizka.luanti.avatar.control.path.PathFollower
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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PhysicsAndPathTest {
    private val physics = PlayerPhysics()
    private val params = MovementParams(
        accelDefault = 100f,
        accelAir = 100f,
        accelFast = 100f,
        speedWalk = 4f,
        speedCrouch = 1.35f,
        speedFast = 20f,
        speedClimb = 2f,
        speedJump = 6.5f,
        fluidity = 1f,
        fluiditySmooth = 0.5f,
        liquidSink = 10f,
        gravity = 9.81f,
    )

    @Test
    fun `steady walk covers ten nodes in two and a half seconds`() {
        val world = flatWorld()
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 4.0), onGround = true)
        repeat(50) {
            state = physics.step(state, InputState(moving = true), 0.0, 0.05, params, world)
        }
        assertEquals(10.0, state.position.z, 1e-5)
        assertTrue(state.onGround)
    }

    @Test
    fun `jump with default constants reaches about one point two nodes`() {
        val world = flatWorld()
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), onGround = true)
        var highest = state.position.y
        repeat(30) { tick ->
            state = physics.step(state, InputState(jump = tick == 0), 0.0, 0.05, params, world)
            highest = maxOf(highest, state.position.y)
        }
        val height = highest - 0.5
        assertTrue(height in 1.0..1.4, "jump height was $height")
        assertTrue(state.onGround)
    }

    @Test
    fun `unknown nodes collide as full solid cubes`() {
        val world = flatWorld()
        val wall = solid("wall")
        world.put(NodePos(0, 1, 2), wall)
        world.put(NodePos(0, 2, 2), wall)
        world.put(NodePos(0, 3, 2), wall)
        world.remove(NodePos(0, 1, 2))
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 4.0), onGround = true)
        repeat(20) {
            state = physics.step(state, InputState(moving = true), 0.0, 0.05, params, world)
        }
        assertTrue(state.position.z <= 1.21, "body crossed a loaded wall: ${state.position}")
    }

    @Test
    fun `half node collision shape supports engine step up`() {
        val world = flatWorld()
        world.put(
            NodePos(0, 1, 1),
            NodeDef(3, "half_slab", walkable = true, collisionBoxes = listOf(Box(-0.5, -0.5, -0.5, 0.5, 0.0, 0.5))),
        )
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 4.0), onGround = true)
        var highest = state.position.y
        repeat(12) {
            state = physics.step(state, InputState(moving = true), 0.0, 0.05, params, world)
            highest = maxOf(highest, state.position.y)
        }
        assertTrue(state.position.z > 1.0)
        assertEquals(1.0, highest, 1e-5)
    }

    @Test
    fun `full one node step is crossed with jump but not by auto step up`() {
        val world = flatWorld()
        world.put(NodePos(0, 1, 1), solid("step"))
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 4.0), onGround = true)
        repeat(3) {
            state = physics.step(state, InputState(moving = true), 0.0, 0.05, params, world)
        }
        assertTrue(state.position.z < 1.0, "walked up a full block without jumping")
        repeat(40) { tick ->
            state = physics.step(
                state,
                InputState(moving = true, jump = tick == 0),
                0.0,
                0.05,
                params,
                world,
            )
        }
        assertTrue(state.position.z > 1.0, "jump failed to clear the full block: ${state.position}")
    }

    @Test
    fun `sneak prevents walking off a ledge`() {
        val world = flatWorld(minZ = -4, maxZ = 1)
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 1.35), onGround = true)
        for (z in 2..5) world.put(NodePos(0, 0, z), air())
        repeat(60) {
            state = physics.step(state, InputState(moving = true, sneak = true), 0.0, 0.05, params, world)
        }
        assertTrue(state.position.z <= 1.81, "sneak crossed the edge: ${state.position.z}")
        assertTrue(state.position.z >= 1.6, "sneak should approach the edge")
        assertTrue(state.onGround)
    }

    @Test
    fun `aux one sprints only when fast privilege is supplied`() {
        val world = flatWorld()
        val initial = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 4.0), onGround = true)
        val input = InputState(moving = true, aux1 = true)
        val ordinary = physics.step(initial, input, 0.0, 0.05, params, world)
        val privileged = physics.step(initial, input, 0.0, 0.05, params, world, fast = true)
        assertTrue(privileged.position.z > ordinary.position.z)
        assertEquals(9.0, privileged.velocity.z, 1e-5)
    }

    @Test
    fun `jump swims upward in liquid and viscosity slows horizontal velocity`() {
        val world = flatWorld()
        world.put(NodePos(0, 1, 0), water())
        val initial = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), Vec3d(0.0, 0.0, 0.0))
        val result = physics.step(initial, InputState(jump = true), 0.0, 0.1, params, world)
        assertTrue(result.inLiquid)
        assertTrue(result.position.y > initial.position.y)

        val moving = initial.copy(velocity = Vec3d(0.0, 0.0, 4.0))
        val waterStep = physics.step(moving, InputState(moving = true), 0.0, 0.1, params, world)
        val airStep = physics.step(moving, InputState(moving = true), 0.0, 0.1, params, flatWorld())
        assertTrue(waterStep.velocity.z < airStep.velocity.z)
    }

    @Test
    fun `climbable nodes permit vertical movement`() {
        val world = flatWorld()
        world.put(NodePos(0, 1, 0), NodeDef(4, "ladder", climbable = true))
        var state = PlayerBodyState(Vec3d(0.0, 0.5, 0.0))
        repeat(10) {
            state = physics.step(state, InputState(jump = true), 0.0, 0.05, params, world)
        }
        assertTrue(state.climbing)
        assertTrue(state.position.y > 0.8, "climbing did not move upward: ${state.position.y}")
    }

    @Test
    fun `fall landing reports height based damage and clears fall distance`() {
        val world = flatWorld()
        var state = PlayerBodyState(Vec3d(0.0, 5.5, 0.0))
        var landing: PlayerBodyState? = null
        repeat(60) {
            state = physics.step(state, InputState(), 0.0, 0.05, params, world)
            if (state.fallDamage > 0.0) landing = state
        }
        val result = assertNotNull(landing)
        assertEquals(2.0, result.fallDamage, 0.08)
        assertTrue(result.onGround)
        assertEquals(0.0, result.fallDistance)
    }

    @Test
    fun `A star finds direct flat route and permits one node jump step`() {
        val world = flatWorld(minX = -2, maxX = 5, minZ = -2, maxZ = 2, maxY = 5)
        val planner = Pathfinder()
        val flat = planner.findPath(NodePos(0, 1, 0), NodePos(3, 1, 0), world, diagonal = false)
        assertTrue(flat.complete)
        assertEquals(listOf(NodePos(1, 1, 0), NodePos(2, 1, 0), NodePos(3, 1, 0)), flat.waypoints)

        world.put(NodePos(1, 1, 0), solid("step"))
        val step = planner.findPath(NodePos(0, 1, 0), NodePos(1, 2, 0), world, diagonal = false)
        assertTrue(step.complete)
        assertEquals(NodePos(1, 2, 0), step.waypoints.last())
    }

    @Test
    fun `planner detours around a two block wall`() {
        val world = flatWorld(minX = -2, maxX = 5, minZ = -3, maxZ = 3, maxY = 5)
        for (z in -1..1) {
            world.put(NodePos(1, 1, z), solid("wall"))
            world.put(NodePos(1, 2, z), solid("wall"))
        }
        val result = Pathfinder().findPath(
            NodePos(0, 1, 0),
            NodePos(3, 1, 0),
            world,
            diagonal = false,
        )
        assertTrue(result.complete)
        assertTrue(result.waypoints.any { it.z == -2 || it.z == 2 }, "no detour: ${result.waypoints}")
        assertTrue(result.waypoints.none { it.x == 1 && it.z in -1..1 })
    }

    @Test
    fun `planner refuses unsupported gap and respects max drop`() {
        val world = flatWorld(minX = -1, maxX = 5, minZ = 0, maxZ = 0, maxY = 5)
        for (x in -1..5) world.put(NodePos(x, 0, 0), solid("floor"))
        world.put(NodePos(2, 0, 0), air())
        val result = Pathfinder().findPath(
            NodePos(0, 1, 0),
            NodePos(4, 1, 0),
            world,
            diagonal = false,
            maxDrop = 0,
            allowJumps = false,
        )
        assertFalse(result.complete)
        assertEquals(PathFailure.UNREACHABLE, result.failureReason)
    }

    @Test
    fun `planner permits a three node drop but not a taller one`() {
        val world = flatWorld(minX = 0, maxX = 1, minZ = 0, maxZ = 0, maxY = 5)
        world.put(NodePos(1, 0, 0), air())
        world.put(NodePos(1, -1, 0), air())
        world.put(NodePos(1, -2, 0), air())
        world.put(NodePos(1, -3, 0), solid("lower_floor"))
        val planner = Pathfinder()
        val start = NodePos(0, 1, 0)
        val landing = NodePos(1, -2, 0)
        val allowed = planner.findPath(start, landing, world, diagonal = false, maxDrop = 3)
        assertTrue(allowed.complete, "three node drop should be allowed: $allowed")
        val tooTall = planner.findPath(start, landing, world, diagonal = false, maxDrop = 2)
        assertFalse(tooTall.complete)
    }

    @Test
    fun `planner uses ladder for vertical route`() {
        val world = flatWorld(minX = -2, maxX = 3, minZ = -2, maxZ = 2, maxY = 6)
        world.put(NodePos(0, 1, 0), NodeDef(4, "ladder", climbable = true))
        world.put(NodePos(0, 2, 0), NodeDef(4, "ladder", climbable = true))
        val result = Pathfinder().findPath(NodePos(0, 1, 0), NodePos(0, 3, 0), world)
        assertTrue(result.complete)
        assertTrue(result.waypoints.any { it.y == 2 })
    }

    @Test
    fun `planner prices water and can dig soft blockers`() {
        val world = flatWorld(minX = -1, maxX = 4, minZ = -2, maxZ = 2, maxY = 5)
        world.put(NodePos(2, 1, 0), water())
        world.put(NodePos(2, 2, 0), water())
        val waterRoute = Pathfinder().findPath(
            NodePos(1, 1, 0), NodePos(3, 1, 0), world, diagonal = false, waterCost = 8.0,
        )
        assertTrue(waterRoute.waypoints.any { it.z != 0 }, "planner did not price water: ${waterRoute.waypoints}")

        world.put(NodePos(2, 1, 0), solid("soft"))
        world.put(NodePos(2, 2, 0), air())
        val dug = Pathfinder().findPath(
            NodePos(1, 1, 0),
            NodePos(3, 1, 0),
            world,
            diagonal = false,
            breakable = { _, node -> if (node.name == "soft") 0.25 else null },
        )
        assertTrue(dug.complete, "dig path failed: $dug")
        val digIndex = dug.waypoints.indexOf(NodePos(2, 1, 0))
        assertTrue(digIndex >= 0)
        assertTrue(dug.digFlags[digIndex])
    }

    @Test
    fun `strict mode rejects unknown while explore returns known frontier`() {
        val world = flatWorld(minX = -1, maxX = 1, minZ = -1, maxZ = 1, maxY = 4)
        val planner = Pathfinder()
        val start = NodePos(0, 1, 0)
        val goal = NodePos(5, 1, 0)
        val strict = planner.findPath(start, goal, world, strict = true, diagonal = false)
        assertEquals(PathFailure.UNKNOWN_GOAL, strict.failureReason)
        val explore = planner.findPath(start, goal, world, strict = false, diagonal = false)
        assertFalse(explore.complete)
        assertTrue(explore.reachedFrontier)
        assertTrue(explore.waypoints.all { world.node(it) != null })
        assertEquals(NodePos(1, 1, 0), explore.waypoints.last())
    }

    @Test
    fun `avoid list blocks a cell and non-diggable nodes remain impassable`() {
        val world = flatWorld(minX = -1, maxX = 4, minZ = -2, maxZ = 2, maxY = 4)
        val avoid = Pathfinder().findPath(
            NodePos(0, 1, 0), NodePos(2, 1, 0), world, diagonal = false, avoid = listOf(NodePos(1, 1, 0)),
        )
        assertTrue(avoid.complete)
        assertTrue(avoid.waypoints.none { it == NodePos(1, 1, 0) })
        world.put(NodePos(1, 1, 0), solid("unbreakable"))
        val blocked = Pathfinder().findPath(
            NodePos(0, 1, 0), NodePos(1, 1, 0), world, diagonal = false,
        )
        assertEquals(PathFailure.BLOCKED_GOAL, blocked.failureReason)
    }

    @Test
    fun `path follower steers jumps stops on arrival and detects stuck`() {
        val path = PathResult(listOf(NodePos(1, 2, 0)), false, true, 1.0, 1)
        val follower = PathFollower(path)
        val start = PlayerBodyState(Vec3d(0.0, 0.5, 0.0), onGround = true)
        val first = follower.tick(start, 0.05)
        assertTrue(first.input.moving)
        assertTrue(first.input.jump)
        assertEquals(-90.0, first.yawDegrees, 1e-5)

        val stuckFollower = PathFollower(PathResult(listOf(NodePos(2, 1, 0)), true, false, 2.0, 1))
        stuckFollower.tick(start, 0.5)
        stuckFollower.tick(start, 0.5)
        stuckFollower.tick(start, 0.5)
        val stuck = stuckFollower.tick(start, 0.5)
        assertTrue(stuck.stuck)
        assertTrue(stuck.done)

        val arrivedFollower = PathFollower(PathResult(listOf(NodePos(0, 1, 0)), true, false, 0.0, 0))
        val arrived = arrivedFollower.tick(start, 0.05)
        assertTrue(arrived.arrived)
        assertTrue(arrived.done)
        assertFalse(arrived.input.moving)
    }

    @Test
    fun `a closed door is a passable step and is listed in the path data`() {
        val world = flatWorld()
        val door = NodeDef(9, "door_b_1", groups = mapOf("door" to 1), walkable = true, collisionBoxes = listOf(Box.FULL))
        for (z in -5..15) for (y in 1..2) world.put(NodePos(5, y, z), solid("wall"))
        world.put(NodePos(5, 1, 3), door)
        world.put(NodePos(5, 2, 3), door)
        val start = NodePos(0, 1, 3)
        val goal = NodePos(10, 1, 3)
        val blocked = Pathfinder().findPath(start, goal, world, maxExpansions = 5_000)
        assertFalse(blocked.complete)
        val through = Pathfinder().findPath(start, goal, world, maxExpansions = 5_000, openable = { it.group("door") > 0 })
        assertTrue(through.complete)
        assertEquals(setOf(NodePos(5, 1, 3), NodePos(5, 2, 3)), through.doors.toSet())
    }

    @Test
    fun `a sweet berry bush is a wall for routing unless digging is allowed`() {
        val world = flatWorld()
        val bush = NodeDef(10, "mcl_farming:sweet_berry_bush_3", groups = mapOf("dig_immediate" to 3), walkable = false, collisionBoxes = emptyList())
        for (z in -5..15) world.put(NodePos(5, 1, z), bush)
        val start = NodePos(0, 1, 3)
        val goal = NodePos(10, 1, 3)
        assertFalse(Pathfinder().findPath(start, goal, world, maxExpansions = 5_000).complete)
        val dug = Pathfinder().findPath(start, goal, world, maxExpansions = 5_000, breakable = { _, n -> if (n.name.contains("sweet_berry")) 1.0 else null })
        assertTrue(dug.complete)
        assertTrue(dug.digFlags.any { it })
    }

    private fun flatWorld(
        minX: Int = -5,
        maxX: Int = 15,
        minZ: Int = -5,
        maxZ: Int = 15,
        maxY: Int = 8,
    ): FlatWorld {
        val world = FlatWorld()
        for (x in minX..maxX) {
            for (z in minZ..maxZ) {
                world.put(NodePos(x, 0, z), solid("floor"))
                for (y in 1..maxY) world.put(NodePos(x, y, z), air())
            }
        }
        return world
    }

    private fun air() = NodeDef(0, "air")

    private fun solid(name: String) = NodeDef(1, name, walkable = true, collisionBoxes = listOf(Box.FULL))

    private fun water() = NodeDef(
        2,
        "water_source",
        liquidType = LiquidType.SOURCE,
        liquidViscosity = 1,
        moveResistance = 1,
    )

    private class FlatWorld : WorldView {
        private val nodes = HashMap<NodePos, NodeDef>()

        override fun node(pos: NodePos): NodeDef? = nodes[pos]

        fun put(pos: NodePos, node: NodeDef) {
            nodes[pos] = node
        }

        fun remove(pos: NodePos) {
            nodes.remove(pos)
        }
    }
}
