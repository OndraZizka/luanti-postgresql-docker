package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.geometry.NodePos

/**
 * Straight mining tunnels: two nodes high, one wide, at the level of the avatar's feet. Digs forward, walks into the
 * cleared cells, reports the ores seen in the walls, and hangs a torch on the right wall every few nodes.
 */
class Tunnels(private val live: Live) {
    private val data get() = live.data

    private fun def(p: NodePos) = live.session.map.node(p)?.let { data.nodes[it.content] }

    private fun isOre(name: String) = name.contains("_with_") || name.endsWith("_ore") || name.contains("ancient_debris")

    private fun torchItem(): String? =
        data.inventory["main"]?.slots.orEmpty().filterNotNull().firstOrNull { it.name.contains("torch") && !it.name.contains("lit") }?.name

    suspend fun digForward(direction: String, length: Int, torchEvery: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        // Luanti axes: +x east, +z north. The right-hand side of the heading is the next compass point clockwise.
        val (dx, dz) = when (direction.uppercase()) {
            "N", "NORTH" -> 0 to 1
            "S", "SOUTH" -> 0 to -1
            "E", "EAST" -> 1 to 0
            "W", "WEST" -> -1 to 0
            else -> return Outcome.fail(FailureReason.INVALID_ARGUMENT, "direction must be N, S, E or W")
        }
        if (length !in 1..200) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "length must be 1 to 200")
        if (torchEvery !in 0..64) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "torch_every must be 0 (no torches) to 64")
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val rx = dz // right of (dx, dz): N(0,1) -> E(1,0); E(1,0) -> S(0,-1); S(0,-1) -> W(-1,0); W(-1,0) -> N(0,1)
        val rz = -dx
        val start = live.feetCell()
        val deadline = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        val ores = LinkedHashMap<NodePos, String>()
        val collected = HashMap<String, Int>()
        val torches = ArrayList<List<Int>>()
        val notes = ArrayList<String>()
        var done = 0
        var stopped: String? = null
        val torch = torchItem()

        // Rejected unless something a pickaxe digs (stone, ore, ...) is within the first 3 nodes ahead: not air, water, lava, wood or dirt.
        val pickable = (1..3).any { k ->
            listOf(0, 1).any { y -> def(NodePos(start.x + dx * k, start.y + y, start.z + dz * k))?.let { d -> !d.isLiquid && d.diggable && d.group("pickaxey") > 0 } == true }
        }
        if (!pickable) {
            return Outcome.fail(
                FailureReason.NO_SUCH_TARGET,
                "nothing a pickaxe digs (stone, ore) within 3 nodes ${direction.uppercase()} of ${cell(start)}: only air, liquid, wood, dirt or unloaded map. Walk to a rock face or a hillside first, or pick another direction",
                mapOf("position" to cell(start)),
            )
        }

        val rock = (1..3).flatMap { k -> listOf(0, 1).map { y -> def(NodePos(start.x + dx * k, start.y + y, start.z + dz * k)) } }
            .firstOrNull { d -> d != null && !d.isLiquid && d.diggable && d.group("pickaxey") > 0 }
        if (rock != null && live.interaction.handOnlyShortage(listOf(rock)).isNotEmpty()) {
            return Outcome.fail(
                FailureReason.NOT_ALLOWED,
                "dig_forward does not dig by hand: you carry no pickaxe that digs the stone ahead (${rock.name}). Craft one (wiki skills/first-stone-pickaxe; a wooden one digs stone and coal) or dig the 2x1 entrance by hand: queue the same column twice with `dig_batch` (positions [[x,y,z],[x,y+1,z]]) or two `dig` calls.",
                mapOf("needs_tool" to "pickaxe"),
            )
        }

        fun scanOres(foot: NodePos) {
            for (y in 0..1) {
                val c = foot.offset(0, y, 0)
                for (n in listOf(c.offset(1, 0, 0), c.offset(-1, 0, 0), c.offset(0, 0, 1), c.offset(0, 0, -1), c.offset(0, 1, 0), c.offset(0, -1, 0))) {
                    val name = def(n)?.name ?: continue
                    if (isOre(name)) ores[n] = name
                }
            }
        }

        loop@ for (i in 1..length) {
            if (System.nanoTime() > deadline) { stopped = "timeout"; break }
            if (data.avatar.hp <= Batches.LOW_HP) { stopped = "hp_low"; break }
            live.batches.hostileWithin(6.0)?.let { stopped = "hostile_nearby:$it"; break@loop }
            val foot = NodePos(start.x + dx * i, start.y, start.z + dz * i)
            val head = foot.offset(0, 1, 0)
            val fd = def(foot); val hd = def(head)
            if (fd == null || hd == null) { stopped = "unloaded: ${cell(foot)} is not known yet"; break }
            if (fd.isLiquid || hd.isLiquid) { stopped = "liquid ahead at ${cell(foot)}"; break }
            if (fd.isAir && hd.isAir) { stopped = "cavity ahead at ${cell(foot)} (open space: look before you go on)"; break }
            val floor = def(foot.offset(0, -1, 0))
            if (floor == null || floor.isLiquid || !floor.walkable) { stopped = "no solid floor under ${cell(foot)} (drop or cavity below)"; break }
            if (def(head.offset(0, 1, 0))?.isLiquid == true) { stopped = "liquid above ${cell(head)}"; break }
            live.batches.hazardBeside(foot)?.let { stopped = "hazard beside ${cell(foot)}: $it"; break@loop }
            if (i % 4 == 1) progress.report("tunnel $i of $length")
            for (p in listOf(foot, head)) {
                val d = def(p) ?: continue
                if (d.isAir) continue
                if (isOre(d.name)) ores[p] = d.name
                val r = live.interaction.dig(p, 30.0, null, collect = true, requireTool = true)
                if (!r.ok) { stopped = "dig failed at ${cell(p)}: ${r.detail}"; break@loop }
                (r.data["drops"] as? Map<*, *>)?.forEach { (k, v) -> collected.merge(k as String, (v as? Int) ?: 0, Int::plus) }
            }
            val moved = live.movement.goto(foot, 0.6, 20.0, false, Progress.NONE)
            if (!moved.ok && live.feetCell().let { it.x != foot.x || it.z != foot.z }) { stopped = "could not walk into ${cell(foot)}: ${moved.detail}"; break }
            done = i
            scanOres(foot)
            if (torchEvery > 0 && torch != null && i % torchEvery == 0) {
                val prev = NodePos(foot.x - dx, foot.y + 1, foot.z - dz)
                val wall = prev.offset(rx, 0, rz)
                if (def(wall)?.walkable != true) notes += "no solid right wall at ${cell(wall)} for a torch"
                else {
                    val t = live.interaction.place(prev, torch, wall, false, null)
                    if (t.ok) torches += cell(prev) else notes += "torch at ${cell(prev)} failed: ${t.detail}"
                }
            }
        }
        if (torchEvery > 0 && torch == null) notes += "no torches in the inventory, none placed"
        return Outcome.done(
            buildMap {
                put("direction", direction.uppercase())
                put("dug_length", done)
                put("requested_length", length)
                put("start", cell(start))
                put("position", cell(live.feetCell()))
                put("collected", collected)
                put("ores", ores.map { (p, n) -> mapOf("node" to n, "position" to cell(p)) })
                put("torches", torches)
                if (notes.isNotEmpty()) put("notes", notes.take(6))
                if (stopped != null) put("stopped_reason", stopped)
            },
        )
    }
}
