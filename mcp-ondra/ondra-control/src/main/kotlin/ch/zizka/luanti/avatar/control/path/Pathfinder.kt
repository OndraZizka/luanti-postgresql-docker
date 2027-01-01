package ch.zizka.luanti.avatar.control.path

import ch.zizka.luanti.avatar.protocol.defs.NodeDef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.control.physics.WorldView
import java.util.PriorityQueue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Result of searching for a walkable route. [digFlags] aligns with [waypoints]. */
data class PathResult(
    val waypoints: List<NodePos>,
    val complete: Boolean,
    val reachedFrontier: Boolean,
    val cost: Double,
    val expansions: Int,
    val failureReason: PathFailure? = null,
    val digFlags: List<Boolean> = List(waypoints.size) { false },
    /** Door-like nodes the route passes through (from the `openable` predicate): closed ones must be interacted with before walking through. */
    val doors: List<NodePos> = emptyList(),
    /** Waypoints that are the landing of a jump over a gap, keyed by the waypoint; the waypoint before it (or the start) is the takeoff. */
    val jumps: Map<NodePos, JumpPlan> = emptyMap(),
)

/** Why a requested route could not be completed. */
enum class PathFailure {
    BLOCKED_START,
    BLOCKED_GOAL,
    UNKNOWN_GOAL,
    UNREACHABLE,
    EXPANSION_LIMIT,
}

/**
 * A* over standable node cells. Waypoint Y identifies the empty node at the player's feet; a player's feet position
 * above that cell is `y - 0.5`. Missing nodes are blocked in strict mode and optimistically traversable in explore
 * mode. Explore results stop at the last known waypoint before the first unknown cell.
 */
class Pathfinder {
    /**
     * Find a route from [start] to [goal].
     *
     * [breakable] returns the extra digging cost for a node, or null when it cannot be dug. Its cost and a `true`
     * [PathResult.digFlags] entry indicate that the caller must clear that cell before proceeding.
     */
    fun findPath(
        start: NodePos,
        goal: NodePos,
        world: WorldView,
        strict: Boolean = true,
        diagonal: Boolean = true,
        maxDrop: Int = 3,
        maxExpansions: Int = 20_000,
        avoid: Collection<NodePos> = emptyList(),
        breakable: ((NodePos, NodeDef) -> Double?)? = null,
        waterCost: Double = 3.0,
        unknownCost: Double = 5.0,
        openable: ((NodeDef) -> Boolean)? = null,
        minY: Int? = null,
        allowJumps: Boolean = true,
        /** Jumps over a hazard (lava, water, a deep fall) are planned only from this expected success (0 to 100). */
        hazardMinSuccess: Int = 75,
        /** Jumps over plain ground are planned from this expected success. */
        jumpMinSuccess: Int = 50,
    ): PathResult {
        require(maxDrop >= 0) { "maxDrop must not be negative" }
        require(maxExpansions > 0) { "maxExpansions must be positive" }

        val avoided = if (avoid.isEmpty()) emptySet() else avoid.toHashSet()
        val startInfo = cellInfo(start, world, strict, breakable, waterCost, unknownCost, openable)
        if (!startInfo.walkable) return failed(PathFailure.BLOCKED_START)
        if (start == goal) return PathResult(emptyList(), true, false, 0.0, 0)
        val goalInfo = cellInfo(goal, world, strict, breakable, waterCost, unknownCost, openable)
        if (!goalInfo.walkable) {
            val reason = if (goalInfo.unknown && strict) PathFailure.UNKNOWN_GOAL else PathFailure.BLOCKED_GOAL
            return failed(reason)
        }

        val queue = PriorityQueue<OpenNode>(compareBy<OpenNode> { it.f }.thenBy { it.g }.thenBy { it.order })
        val costs = HashMap<NodePos, Double>()
        val parents = HashMap<NodePos, NodePos>()
        val edgeDig = HashMap<NodePos, Boolean>()
        val edgeUnknown = HashMap<NodePos, Boolean>()
        val edgeCosts = HashMap<NodePos, Double>()
        val edgeDoors = HashMap<NodePos, List<NodePos>>()
        val edgeJumps = HashMap<NodePos, JumpPlan>()
        var insertionOrder = 0L
        costs[start] = 0.0
        queue += OpenNode(start, 0.0, heuristic(start, goal, diagonal), insertionOrder++)
        var expansions = 0

        while (queue.isNotEmpty() && expansions < maxExpansions) {
            val current = queue.remove()
            val bestKnown = costs[current.pos] ?: continue
            if (current.g > bestKnown + 1e-9) continue
            if (current.pos == goal) {
                return resultFor(
                    start, goal, parents, edgeDig, edgeUnknown, edgeCosts, edgeDoors, world, strict, current.g, expansions, edgeJumps,
                )
            }
            expansions++

            val here = cellInfo(current.pos, world, strict, breakable, waterCost, unknownCost, openable)
            for (dx in -1..1) {
                for (dz in -1..1) {
                    if (dx == 0 && dz == 0) continue
                    if (!diagonal && dx != 0 && dz != 0) continue
                    for (dy in -maxDrop..1) {
                        val next = current.pos.offset(dx, dy, dz)
                        if (next in avoided) continue
                        if (minY != null && next.y < minY) continue
                        var nextInfo = cellInfo(next, world, strict, breakable, waterCost, unknownCost, openable)
                        if (!nextInfo.walkable) continue
                        if (dy < -1) {
                            var clearanceCost = 0.0
                            var clearanceDig = false
                            var clearanceUnknown = false
                            var blocked = false
                            for (dropLevel in 1 until -dy) {
                                val through = clearanceInfo(
                                    current.pos.offset(dx, -dropLevel, dz),
                                    world,
                                    strict,
                                    breakable,
                                    waterCost,
                                    unknownCost,
                                )
                                if (!through.walkable) {
                                    blocked = true
                                    break
                                }
                                clearanceCost += through.extraCost
                                clearanceDig = clearanceDig || through.dig
                                clearanceUnknown = clearanceUnknown || through.unknown
                            }
                            if (blocked) continue
                            nextInfo = nextInfo.copy(
                                dig = nextInfo.dig || clearanceDig,
                                unknown = nextInfo.unknown || clearanceUnknown,
                                extraCost = nextInfo.extraCost + clearanceCost,
                            )
                        }
                        if (dx != 0 && dz != 0) {
                            val sideX = cellInfo(current.pos.offset(dx, dy, 0), world, strict, breakable, waterCost, unknownCost, openable)
                            val sideZ = cellInfo(current.pos.offset(0, dy, dz), world, strict, breakable, waterCost, unknownCost, openable)
                            if (!sideX.walkable || !sideZ.walkable) continue
                        }
                        val stepCost = transitionCost(dx, dy, dz, nextInfo)
                        val tentative = current.g + stepCost
                        if (tentative + 1e-9 >= (costs[next] ?: Double.POSITIVE_INFINITY)) continue
                        costs[next] = tentative
                        parents[next] = current.pos
                        edgeDig[next] = nextInfo.dig
                        if (nextInfo.doors.isNotEmpty()) edgeDoors[next] = nextInfo.doors else edgeDoors.remove(next)
                        edgeUnknown[next] = nextInfo.unknown
                        edgeCosts[next] = stepCost
                        edgeJumps.remove(next)
                        queue += OpenNode(next, tentative, tentative + heuristic(next, goal, diagonal), insertionOrder++)
                    }
                }
            }

            if (allowJumps) {
                for ((jx, jz) in CARDINALS) {
                    val plain = (-1..1).any { dy -> cellInfo(current.pos.offset(jx, dy, jz), world, strict, breakable, waterCost, unknownCost, openable).walkable }
                    if (plain) continue
                    val runway = runwayBehind(current.pos, jx, jz, world, strict, breakable, waterCost, unknownCost, openable)
                    for (gap in 1..JumpModel.MAX_GAP) {
                        for (dy in JumpModel.MAX_UP downTo -JumpModel.MAX_DOWN) {
                            val next = current.pos.offset(jx * (gap + 1), dy, jz * (gap + 1))
                            if (next in avoided) continue
                            if (minY != null && next.y < minY) continue
                            val success = JumpModel.successPercent(gap, dy, runway)
                            if (success < jumpMinSuccess) continue
                            val landing = cellInfo(next, world, strict, breakable, waterCost, unknownCost, openable)
                            if (!landing.walkable || landing.dig || landing.unknown) continue
                            val hazard = jumpHazard(current.pos, jx, jz, gap, maxDrop, world) ?: continue
                            if (hazard && success < hazardMinSuccess) continue
                            val stepCost = (gap + 1) + (if (dy > 0) 1.15 else if (dy < 0) 1.0 + (-dy * 0.35) else 0.0) +
                                JUMP_COST + (100 - success) * 0.04 + landing.extraCost
                            val tentative = current.g + stepCost
                            if (tentative + 1e-9 >= (costs[next] ?: Double.POSITIVE_INFINITY)) continue
                            costs[next] = tentative
                            parents[next] = current.pos
                            edgeDig[next] = false
                            edgeDoors.remove(next)
                            edgeUnknown[next] = false
                            edgeCosts[next] = stepCost
                            edgeJumps[next] = JumpPlan(current.pos, jx, jz, gap, success, hazard)
                            queue += OpenNode(next, tentative, tentative + heuristic(next, goal, diagonal), insertionOrder++)
                        }
                    }
                }
            }

            if (here.climbable) {
                for (dy in listOf(-1, 1)) {
                    val next = current.pos.offset(0, dy, 0)
                    if (next in avoided) continue
                    val nextInfo = cellInfo(next, world, strict, breakable, waterCost, unknownCost, openable)
                    if (!nextInfo.walkable || (!nextInfo.climbable && !here.climbable)) continue
                    relax(
                        current, next, nextInfo, goal, diagonal, queue, costs, parents, edgeDig, edgeUnknown, edgeCosts,
                        insertionOrder++,
                    )
                }
            }
        }

        val reason = if (queue.isNotEmpty()) PathFailure.EXPANSION_LIMIT else PathFailure.UNREACHABLE
        return PathResult(emptyList(), false, false, 0.0, expansions, reason, emptyList())
    }

    private fun cellInfo(
        pos: NodePos,
        world: WorldView,
        strict: Boolean,
        breakable: ((NodePos, NodeDef) -> Double?)?,
        waterCost: Double,
        unknownCost: Double,
        openable: ((NodeDef) -> Boolean)? = null,
    ): CellInfo {
        var unknown = false
        var dig = false
        var extraCost = 0.0
        var ladder = false
        var water = false
        val doors = ArrayList<NodePos>(2)

        fun clear(nodePos: NodePos): Boolean {
            val node = world.node(nodePos) ?: run {
                unknown = true
                return !strict
            }
            ladder = ladder || node.climbable
            if (node.collisionBoxes.isEmpty() && node.damagePerSecond <= 0 && !isLava(node) && !isHarmful(node)) {
                water = water || node.isLiquid
                return true
            }
            if (openable?.invoke(node) == true) {
                // A door or gate: passable, but a closed one has to be opened by interacting with it.
                doors += nodePos
                extraCost += DOOR_COST
                return true
            }
            val digCost = breakable?.invoke(nodePos, node) ?: return false
            dig = true
            extraCost += max(0.0, digCost)
            return true
        }

        if (!clear(pos) || !clear(pos.offset(0, 1, 0))) return CellInfo(false, unknown, dig, ladder, 0.0)

        val belowPos = pos.offset(0, -1, 0)
        val below = world.node(belowPos)
        val supported = when {
            below == null -> {
                unknown = true
                !strict
            }
            else -> below.collisionBoxes.any { box ->
                box.maxY >= 0.4 && box.minX <= 0.0 && box.maxX >= 0.0 && box.minZ <= 0.0 && box.maxZ >= 0.0
            }
        }
        val hasLadder = ladder || below?.climbable == true
        if (!supported && !hasLadder) return CellInfo(false, unknown, dig, hasLadder, 0.0)
        if (unknown) extraCost += unknownCost
        if (water) extraCost += waterCost
        return CellInfo(true, unknown, dig, hasLadder, extraCost, doors)
    }

    /** Straight walkable cells (up to 3) behind [pos], opposite to the jump direction: the run-up that gives the jump its speed. */
    private fun runwayBehind(
        pos: NodePos, jx: Int, jz: Int, world: WorldView, strict: Boolean, breakable: ((NodePos, NodeDef) -> Double?)?,
        waterCost: Double, unknownCost: Double, openable: ((NodeDef) -> Boolean)?,
    ): Int {
        var n = 0
        while (n < 3) {
            val back = pos.offset(-jx * (n + 1), 0, -jz * (n + 1))
            val info = cellInfo(back, world, strict, breakable, waterCost, unknownCost, openable)
            if (!info.walkable || info.dig) break
            n++
        }
        return n
    }

    /**
     * Checks the air the jump flies through (3 nodes of height over each of the [gap] missing cells, and the takeoff headroom) and looks at what lies
     * under the gap. Null when the flight is blocked or unknown; otherwise true when there is a hazard under it: a liquid, a node that damages, no floor
     * within the drop limit.
     */
    private fun jumpHazard(from: NodePos, jx: Int, jz: Int, gap: Int, maxDrop: Int, world: WorldView): Boolean? {
        fun open(p: NodePos): Boolean? {
            val node = world.node(p) ?: return null
            return node.collisionBoxes.isEmpty() && node.damagePerSecond <= 0 && !isLava(node) && !isHarmful(node)
        }
        if (open(from.offset(0, 2, 0)) != true) return null
        var hazard = false
        for (k in 1..gap) {
            val column = from.offset(jx * k, 0, jz * k)
            for (up in 0..2) if (open(column.offset(0, up, 0)) != true) return null
            var floor = false
            for (d in 1..maxDrop + 1) {
                val node = world.node(column.offset(0, -d, 0)) ?: return null
                if (node.isLiquid || node.damagePerSecond > 0) { hazard = true; floor = true; break }
                if (node.collisionBoxes.isNotEmpty()) { floor = true; break }
            }
            if (!floor) hazard = true
        }
        return hazard
    }

    private fun clearanceInfo(
        pos: NodePos,
        world: WorldView,
        strict: Boolean,
        breakable: ((NodePos, NodeDef) -> Double?)?,
        waterCost: Double,
        unknownCost: Double,
    ): CellInfo {
        var unknown = false
        var dig = false
        var water = false
        var extraCost = 0.0
        for (nodePos in arrayOf(pos, pos.offset(0, 1, 0))) {
            val node = world.node(nodePos)
            if (node == null) {
                unknown = true
                if (strict) return CellInfo(false, true, dig, false, 0.0)
                continue
            }
            if (node.collisionBoxes.isEmpty() && node.damagePerSecond <= 0 && !isLava(node) && !isHarmful(node)) {
                water = water || node.isLiquid
                continue
            }
            val digCost = breakable?.invoke(nodePos, node)
                ?: return CellInfo(false, unknown, dig, false, 0.0)
            dig = true
            extraCost += max(0.0, digCost)
        }
        if (unknown) extraCost += unknownCost
        if (water) extraCost += waterCost
        return CellInfo(true, unknown, dig, false, extraCost)
    }

    /** Walk-through nodes that still hurt whoever stands in them: a sweet berry bush pricks every tick. They count as solid for routing, so a route goes around them or, when digging is allowed, strikes them down. */
    private fun isHarmful(node: NodeDef) = node.name.contains("sweet_berry_bush") || node.name.contains("wither_rose")

    private fun isLava(node: NodeDef) =
        node.isLiquid && (node.name.contains("lava", ignoreCase = true) || node.damagePerSecond > 0)

    private fun transitionCost(dx: Int, dy: Int, dz: Int, info: CellInfo): Double {
        val horizontal = if (dx != 0 && dz != 0) sqrt(2.0) else 1.0
        val vertical = when {
            dy > 0 -> 1.15
            dy < 0 -> 1.0 + (-dy * 0.35)
            else -> 0.0
        }
        return horizontal + vertical + info.extraCost
    }

    private fun relax(
        current: OpenNode,
        next: NodePos,
        info: CellInfo,
        goal: NodePos,
        diagonal: Boolean,
        queue: PriorityQueue<OpenNode>,
        costs: MutableMap<NodePos, Double>,
        parents: MutableMap<NodePos, NodePos>,
        edgeDig: MutableMap<NodePos, Boolean>,
        edgeUnknown: MutableMap<NodePos, Boolean>,
        edgeCosts: MutableMap<NodePos, Double>,
        order: Long,
    ) {
        val cost = 1.0 + info.extraCost
        val tentative = current.g + cost
        if (tentative + 1e-9 >= (costs[next] ?: Double.POSITIVE_INFINITY)) return
        costs[next] = tentative
        parents[next] = current.pos
        edgeDig[next] = info.dig
        edgeUnknown[next] = info.unknown
        edgeCosts[next] = cost
        queue += OpenNode(next, tentative, tentative + heuristic(next, goal, diagonal), order)
    }

    private fun resultFor(
        start: NodePos,
        goal: NodePos,
        parents: Map<NodePos, NodePos>,
        edgeDig: Map<NodePos, Boolean>,
        edgeUnknown: Map<NodePos, Boolean>,
        edgeCosts: Map<NodePos, Double>,
        edgeDoors: Map<NodePos, List<NodePos>>,
        world: WorldView,
        strict: Boolean,
        totalCost: Double,
        expansions: Int,
        edgeJumps: Map<NodePos, JumpPlan>,
    ): PathResult {
        val reversed = ArrayList<NodePos>()
        var cursor = goal
        while (cursor != start) {
            reversed += cursor
            cursor = parents[cursor] ?: break
        }
        reversed.reverse()

        var reachedFrontier = false
        var cost = 0.0
        val waypoints = ArrayList<NodePos>(reversed.size)
        val digFlags = ArrayList<Boolean>(reversed.size)
        val doorList = LinkedHashSet<NodePos>()
        val jumpMap = LinkedHashMap<NodePos, JumpPlan>()
        for (pos in reversed) {
            val unknown = world.node(pos) == null || world.node(pos.offset(0, 1, 0)) == null ||
                world.node(pos.offset(0, -1, 0)) == null
            if ((unknown || edgeUnknown[pos] == true) && !strict) {
                reachedFrontier = true
                break
            }
            waypoints += pos
            digFlags += edgeDig[pos] ?: false
            cost += edgeCosts[pos] ?: 0.0
            edgeDoors[pos]?.let { doorList += it }
            edgeJumps[pos]?.takeIf { parents[pos] == it.takeoff }?.let { jumpMap[pos] = it }
        }
        val complete = !reachedFrontier && waypoints.lastOrNull() == goal
        return PathResult(
            waypoints = waypoints,
            complete = complete,
            reachedFrontier = reachedFrontier,
            cost = if (complete) totalCost else cost,
            expansions = expansions,
            failureReason = null,
            digFlags = digFlags,
            doors = doorList.toList(),
            jumps = jumpMap,
        )
    }

    private fun heuristic(a: NodePos, b: NodePos, diagonal: Boolean): Double {
        val dx = kotlin.math.abs(a.x - b.x)
        val dz = kotlin.math.abs(a.z - b.z)
        val horizontal = if (diagonal) {
            max(dx, dz) + (sqrt(2.0) - 1.0) * min(dx, dz)
        } else {
            (dx + dz).toDouble()
        }
        return horizontal + kotlin.math.abs(a.y - b.y)
    }

    private fun failed(reason: PathFailure) =
        PathResult(emptyList(), false, false, Double.POSITIVE_INFINITY, 0, reason, emptyList())

    private data class CellInfo(
        val walkable: Boolean,
        val unknown: Boolean,
        val dig: Boolean,
        val climbable: Boolean,
        val extraCost: Double,
        val doors: List<NodePos> = emptyList(),
    )

    private companion object {
        const val DOOR_COST = 2.0
        const val JUMP_COST = 1.5
        val CARDINALS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }

    private data class OpenNode(val pos: NodePos, val g: Double, val f: Double, val order: Long)
}
