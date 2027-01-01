package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.protocol.command.Interact
import ch.zizka.luanti.avatar.protocol.command.InteractAction
import ch.zizka.luanti.avatar.protocol.command.KeyBits
import ch.zizka.luanti.avatar.protocol.command.PointedThing
import ch.zizka.luanti.avatar.protocol.defs.ItemDef
import ch.zizka.luanti.avatar.protocol.defs.ToolCapabilities
import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.dig.DigCalc
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.map.MapNode
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

/** Digging, placing and right-clicking nodes. */
class Interaction(private val live: Live, private val movement: Movement, private val inv: InventoryOps) {
    private val body get() = live.body
    private val map get() = live.session.map

    private fun nodeDef(p: NodePos) = map.node(p)?.let { live.data.nodes[it.content] }

    private fun dead(): Outcome? =
        if (live.data.avatar.link == LinkState.DEAD || live.data.avatar.hp <= 0) Outcome.fail(FailureReason.DEAD, "the avatar is dead; call respawn") else null

    /** Reach in nodes: the wielded item's range, else the hand's; a negative range means "not set" in the engine. */
    private fun reachOf(): Double {
        val wielded = inv.wielded()?.let { live.itemDef(it.name)?.range }?.takeIf { it > 0f }
        val hand = live.data.inventory["hand"]?.slots?.firstOrNull()?.let { live.itemDef(it.name)?.range }?.takeIf { it > 0f }
        return (wielded ?: hand ?: DEFAULT_REACH.toFloat()).toDouble()
    }

    private fun center(p: NodePos) = Vec3d(p.x.toDouble(), p.y.toDouble(), p.z.toDouble())

    private fun eyeDistance(p: NodePos): Double {
        val e = body.eye()
        val c = center(p)
        return sqrt((e.x - c.x) * (e.x - c.x) + (e.y - c.y) * (e.y - c.y) + (e.z - c.z) * (e.z - c.z))
    }

    /** Hand capabilities: the item in the `hand` list (Mineclonia keeps them there), or none. */
    private fun handCaps(): ToolCapabilities? = live.data.inventory["hand"]?.slots?.firstOrNull()?.let { live.itemDef(it.name)?.tool }

    private fun capsOf(def: ItemDef?): ToolCapabilities? = def?.tool

    /** Fastest hotbar choice for a node: slot index (or null for the bare hand) with its dig parameters. */
    private fun bestTool(groups: Map<String, Int>, forced: String?): Pair<Int?, ch.zizka.luanti.avatar.world.dig.DigParams> {
        val main = live.data.inventory["main"]?.slots.orEmpty()
        var best: Pair<Int?, ch.zizka.luanti.avatar.world.dig.DigParams> = null to DigCalc.best(groups, null, handCaps())
        // The backpack counts too: a tool there is moved into the hotbar when it is chosen (see digOnce).
        for (i in main.indices) {
            val stack = main[i] ?: continue
            if (forced != null && !inv.sameItem(stack.name, forced)) continue
            val p = DigCalc.best(groups, capsOf(live.itemDef(stack.name)), handCaps())
            if (forced != null || (p.diggable && (!best.second.diggable || p.seconds < best.second.seconds - 1e-6))) best = i to p
        }
        return best
    }

    /** The tool a node is dug with (`pickaxe`, `axe`, `shovel`), or null for nodes the hand digs as well or the tool classes do not cover. */
    private fun toolClass(groups: Map<String, Int>): String? = when {
        (groups["pickaxey"] ?: 0) > 0 -> "pickaxe"
        (groups["axey"] ?: 0) > 0 -> "axe"
        (groups["shovely"] ?: 0) > 0 -> "shovel"
        else -> null
    }

    /** For [nodes]: tool class to number of nodes that a tool class digs but the best thing the avatar carries is the bare hand. */
    fun handOnlyShortage(nodes: Collection<ch.zizka.luanti.avatar.protocol.defs.NodeDef>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        for (d in nodes) {
            val cls = toolClass(d.groups) ?: continue
            if (bestTool(d.groups, null).first == null) out.merge(cls, 1, Int::plus)
        }
        return out
    }

    /** Walks so that the eye is within [reach] of the node, without ending inside [keepClear]. */
    private suspend fun approach(target: NodePos, reach: Double, keepClear: NodePos? = null): Outcome? {
        if (eyeDistance(target) <= reach) return null
        val here = live.feetCell()
        val candidates = ArrayList<NodePos>()
        val r = 4
        for (dx in -r..r) for (dy in -r..r) for (dz in -r..r) {
            val c = NodePos(target.x + dx, target.y + dy, target.z + dz)
            if (c == keepClear || c.offset(0, 1, 0) == keepClear || c == target || c.offset(0, 1, 0) == target) continue
            if (!standableCell(c)) continue
            val e = Vec3d(c.x.toDouble(), c.y - 0.5 + 1.625, c.z.toDouble())
            val d = sqrt((e.x - target.x) * (e.x - target.x) + (e.y - target.y) * (e.y - target.y) + (e.z - target.z) * (e.z - target.z))
            if (d <= reach - 0.3) candidates += c
        }
        candidates.sortBy { abs(it.x - here.x) + abs(it.y - here.y) + abs(it.z - here.z) }
        for (c in candidates.take(6)) {
            val r2 = movement.goto(c, 0.7, 20.0, false, Progress.NONE)
            if (r2.ok) return null
        }
        return Outcome.fail(FailureReason.OUT_OF_RANGE, "cannot get within ${"%.1f".format(reach)} nodes of ${cell(target)}", mapOf("position" to cell(live.feetCell())))
    }

    private fun standableCell(c: NodePos): Boolean {
        fun passable(p: NodePos) = nodeDef(p)?.let { !it.walkable && !it.isLiquid } ?: false
        return passable(c) && passable(c.offset(0, 1, 0)) && (nodeDef(c.offset(0, -1, 0))?.walkable == true)
    }

    private suspend fun sendInteract(action: InteractAction, pointed: PointedThing, keysExtra: Int = 0, yaw: Double? = null) {
        val pose = body.pose().let {
            it.copy(keys = it.keys or keysExtra, yawDegrees = yaw ?: it.yawDegrees)
        }
        live.session.send(Interact(action, live.data.avatar.selectedSlot, pointed, pose))
    }

    private fun v(p: NodePos) = V3i(p.x, p.y, p.z)

    // ---- dig ----------------------------------------------------------------------------------------------

    /**
     * Digs one node. The server refuses a dig that completes sooner than it expects (network jitter included), so a first
     * refusal is retried once with a wait that is clearly longer than the tool's dig time.
     */
    suspend fun dig(pos: NodePos, timeoutSeconds: Double, tool: String?, collect: Boolean, requireTool: Boolean = false): Outcome {
        val first = digOnce(pos, timeoutSeconds, tool, collect, 0L, requireTool)
        if (first.ok || first.reason != FailureReason.SERVER_REJECTED) return first
        delay(300)
        val retry = digOnce(pos, timeoutSeconds, tool, collect, SLOW_RETRY_EXTRA_MILLIS, requireTool)
        return if (retry.ok) retry else first
    }

    private suspend fun digOnce(pos: NodePos, timeoutSeconds: Double, tool: String?, collect: Boolean, extraMillis: Long, requireTool: Boolean = false): Outcome {
        dead()?.let { return it }
        val raw = map.node(pos) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded yet; walk closer so the server sends it")
        val def = live.data.nodes[raw.content]
        val was = def?.name ?: "unknown"
        if (def == null || def.isAir) return Outcome.fail(FailureReason.NO_EFFECT, "there is nothing to dig at ${cell(pos)} (air)", mapOf("dug" to false, "was" to was))
        if (!def.diggable) return Outcome.fail(FailureReason.NOT_ALLOWED, "$was cannot be dug", mapOf("dug" to false, "was" to was))
        val (slot, params) = bestTool(def.groups, tool)
        if (!params.diggable) {
            return Outcome.fail(
                FailureReason.NOT_ALLOWED,
                "$was cannot be dug with anything in the hotbar; it needs a better tool" + (tool?.let { " (tried only $it)" } ?: ""),
                mapOf("dug" to false, "was" to was),
            )
        }
        if (requireTool && slot == null) toolClass(def.groups)?.let { cls ->
            return Outcome.fail(
                FailureReason.NOT_ALLOWED,
                "$was is dug with a $cls, and you carry none that works: bulk digging is not done by hand. Craft a $cls (wiki crafting, skills/first-stone-pickaxe) or dig a 2x1 entrance by hand with `dig_batch` (the same column twice: [[x,y,z],[x,y+1,z]]) or two `dig` calls.",
                mapOf("dug" to false, "was" to was, "needs_tool" to cls),
            )
        }
        val lease = body.acquire("dig") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        lease.release("walk first")
        approach(pos, reachOf() - 0.5)?.let { return it }
        val own = body.acquire("dig") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        try {
            // select the tool
            if (slot != null && slot >= live.hotbarSize) inv.stack("main", slot)?.let { inv.wield(it.name) }
            else if (slot != null && live.data.avatar.selectedSlot != slot) live.session.selectSlot(slot)
            else if (slot == null && inv.wielded() != null) emptyHandSlot()?.let { live.session.selectSlot(it) }
            val before = live.data.inventory
            val eye = body.eye()
            val hit = Rays.cast(eye, center(pos), Rays.pointableBlocks(live))
            if (hit != null && hit.node != pos) {
                return Outcome.fail(FailureReason.NO_EFFECT, "${live.nodeName(hit.node)} at ${cell(hit.node)} is in the way; dig that first", mapOf("dug" to false, "was" to was, "blocked_by" to cell(hit.node)))
            }
            val above = hit?.before ?: pos.offset(0, 1, 0)
            val (yaw, pitch) = Movement.faceFor(eye, center(pos))
            body.face(yaw, pitch)
            own.input = InputState(dig = true)
            val pointed = PointedThing.Node(v(pos), v(above))
            sendInteract(InteractAction.START_DIGGING, pointed, KeyBits.DIG)
            val seconds = params.seconds
            val deadline = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
            val minWait = if (extraMillis > 0) 0.25 else 0.0
            if (seconds + minWait > 0) {
                val end = System.nanoTime() + ((maxOf(seconds, 0.0) + minWait) * 1e9).toLong() + (120L + extraMillis) * 1_000_000L
                while (System.nanoTime() < end) {
                    if (System.nanoTime() > deadline) return Outcome.fail(FailureReason.TIMEOUT, "digging $was takes ${"%.1f".format(seconds)} s, longer than the timeout", mapOf("dug" to false, "was" to was))
                    delay(50)
                    if (live.data.avatar.link == LinkState.DEAD) return Outcome.fail(FailureReason.DEAD, "died while digging")
                    // The server keeps the dig only while the same node stays targeted; we never move, so just keep it alive.
                }
            }
            sendInteract(InteractAction.DIGGING_COMPLETED, pointed, KeyBits.DIG)
            val prediction = def.digPrediction.ifEmpty { "air" }
            val predicted = live.data.nodes.byName(prediction)?.id ?: ch.zizka.luanti.avatar.protocol.defs.NodeDefParser.AIR
            map.setNode(pos, MapNode(predicted, 0, 0))
            own.input = InputState()
            delay(SETTLE_MILLIS)
            val now = live.nodeName(pos) ?: "unknown"
            // The server corrects a refused dig by resending the whole block, which restores the old node.
            if (now == was) {
                return Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not remove $was at ${cell(pos)} (too fast, out of reach, or protected)" + live.hudTexts().takeIf { it.isNotEmpty() }?.let { "; server HUD says: ${it.joinToString(" | ")}" }.orEmpty(), mapOf("dug" to false, "was" to was, "now" to now))
            }
            val gained = if (collect) collectDrops(pos, before) else emptyMap()
            return Outcome.done(
                buildMap {
                    put("dug", true)
                    put("was", was)
                    put("now", now)
                    put("tool_slot", slot)
                    put("tool", slot?.let { inv.stack("main", it)?.name } ?: "hand")
                    put("expected_seconds", round2(seconds))
                    put("drops", gained)
                    put("position", cell(live.feetCell()))
                },
            )
        } finally {
            own.release("dig ended")
        }
    }

    private fun emptyHandSlot(): Int? {
        val main = live.data.inventory["main"]?.slots.orEmpty()
        return (0 until minOf(live.hotbarSize, main.size)).firstOrNull { main[it] == null }
    }

    /** Walks over dropped items near [pos] so the game's pickup picks them up; returns what the main inventory gained. */
    private suspend fun collectDrops(pos: NodePos, before: ch.zizka.luanti.avatar.protocol.defs.InventoryData): Map<String, Int> {
        val start = System.nanoTime()
        val end = start + COLLECT_MILLIS * 1_000_000
        delay(250)
        while (System.nanoTime() < end) {
            if (diff(before, live.data.inventory).isNotEmpty()) { delay(150); break }
            val item = live.session.entities.all().filter { it.isItem && live.dist(it.position, center(pos)) < 4.0 }
                .minByOrNull { live.dist(it.position, body.state.position) }
            if (item == null) {
                // The drop entity may still be on its way; give it a moment before concluding there is none.
                if (System.nanoTime() - start > APPEAR_MILLIS * 1_000_000) break
                delay(100)
                continue
            }
            if (live.dist(item.position, body.state.position) > 1.0) {
                val target = NodePos(Math.round(item.position.x).toInt(), Math.round(item.position.y).toInt(), Math.round(item.position.z).toInt())
                movement.goto(target, 0.8, 4.0, true, Progress.NONE)
            }
            delay(300)
            if (live.session.entities[item.id] != null && live.dist(item.position, body.state.position) < 1.2) delay(300)
        }
        delay(150)
        return diff(before, live.data.inventory)
    }

    private fun diff(a: ch.zizka.luanti.avatar.protocol.defs.InventoryData, b: ch.zizka.luanti.avatar.protocol.defs.InventoryData): Map<String, Int> {
        fun totals(i: ch.zizka.luanti.avatar.protocol.defs.InventoryData) = HashMap<String, Int>().also { m ->
            i["main"]?.slots.orEmpty().filterNotNull().forEach { m.merge(it.name, it.count, Int::plus) }
        }
        val ta = totals(a)
        return totals(b).mapNotNull { (k, n) -> (n - (ta[k] ?: 0)).takeIf { it > 0 }?.let { k to it } }.toMap()
    }

    // ---- place --------------------------------------------------------------------------------------------

    private fun sq(a: NodePos, b: NodePos) = ((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)).toDouble()

    /** A crafting table of the same kind within [TABLE_NEAR_DISTANCE] nodes (straight line) of where a new one would go, or null. */
    private fun nearbyCraftingTable(pos: NodePos, name: String): NodePos? {
        val ids = live.observation.idsFor(name)
        if (ids.isEmpty()) return null
        return map.find(ids, pos, TABLE_NEAR_DISTANCE.toInt() + 1, 20).positions
            .filter { it != pos && sq(it, pos) <= TABLE_NEAR_DISTANCE * TABLE_NEAR_DISTANCE }
            .minByOrNull { sq(it, pos) }
    }

    suspend fun place(pos: NodePos, item: String?, against: NodePos?, sneak: Boolean, facingYaw: Double?): Outcome {
        dead()?.let { return it }
        val existing = nodeDef(pos)
        if (map.node(pos) == null) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded yet")
        if (existing != null && !existing.buildableTo && !existing.isAir) {
            return Outcome.fail(FailureReason.NO_EFFECT, "${cell(pos)} is occupied by ${existing.name}", mapOf("placed" to false, "node" to existing.name))
        }
        if (item != null && inv.find(item) == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        if (item == null && inv.wielded() == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "nothing selected in the hotbar; select a slot or pass item")
        if (item != null) inv.wield(item)
        val held = inv.wielded() ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "could not wield $item")
        if (held.name.endsWith(":crafting_table")) nearbyCraftingTable(pos, held.name)?.let { t ->
            return Outcome.fail(
                FailureReason.NO_EFFECT,
                "there is already a crafting table at ${cell(t)}, ${"%.1f".format(Math.sqrt(sq(pos, t)))} nodes from ${cell(pos)}: use it instead of placing another (luantibot_craft walks to it by itself, or luantibot_open_crafting_table at ${cell(t)}). A new table is only allowed more than $TABLE_NEAR_DISTANCE nodes from any other.",
                mapOf("placed" to false, "existing_table" to cell(t)),
            )
        }

        // The cell and the cell above it must not hold the avatar when a solid node goes in.
        val me = live.feetCell()
        if (pos == me || pos == me.offset(0, 1, 0)) {
            val away = findStandableAway(pos) ?: return Outcome.fail(FailureReason.NO_EFFECT, "the avatar stands in ${cell(pos)} and has nowhere to step aside")
            val moved = movement.goto(away, 0.7, 10.0, false, Progress.NONE)
            if (!moved.ok) return moved
        }
        val support = chooseSupport(pos, against) ?: return Outcome.fail(
            FailureReason.NO_EFFECT, "no solid neighbour of ${cell(pos)} to place against; nodes need something to attach to", mapOf("placed" to false),
        )
        approach(support, reachOf() - 0.5, keepClear = pos)?.let { return it }
        val own = body.acquire("place") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        try {
            val eye = body.eye()
            val face = Vec3d((support.x + pos.x) / 2.0, (support.y + pos.y) / 2.0, (support.z + pos.z) / 2.0)
            val (yaw, pitch) = Movement.faceFor(eye, face)
            body.face(facingYaw ?: yaw, pitch)
            own.input = InputState(sneak = sneak)
            val before = nodeDef(pos)?.name
            val pointed = PointedThing.Node(v(support), v(pos))
            sendInteract(InteractAction.PLACE, pointed, if (sneak) KeyBits.SNEAK else 0, facingYaw)
            val wantedName = held.name
            val predictedName = live.itemDef(wantedName)?.let { it.name }
            live.data.nodes.byName(predictedName ?: wantedName)?.let { map.setNode(pos, MapNode(it.id, 0, 0)) }
            delay(SETTLE_MILLIS)
            val now = live.nodeName(pos)
            val placed = now != null && now != before && now != "air"
            return if (placed) {
                Outcome.done(mapOf("placed" to true, "node" to now, "was" to before, "position" to cell(live.feetCell())))
            } else {
                Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not place $wantedName at ${cell(pos)} (protected, no support, or wrong item)", mapOf("placed" to false, "node" to now))
            }
        } finally {
            own.release("place ended")
        }
    }

    private fun findStandableAway(from: NodePos): NodePos? {
        val here = live.feetCell()
        for (r in 1..3) for (dx in -r..r) for (dz in -r..r) {
            if (maxOf(abs(dx), abs(dz)) != r) continue
            for (dy in -1..1) {
                val c = NodePos(here.x + dx, here.y + dy, here.z + dz)
                if (c != from && c.offset(0, 1, 0) != from && standableCell(c)) return c
            }
        }
        return null
    }

    private fun chooseSupport(pos: NodePos, against: NodePos?): NodePos? {
        fun solid(p: NodePos) = nodeDef(p)?.let { it.walkable && !it.isLiquid } ?: false
        if (against != null) return against.takeIf { solid(it) }
        val order = listOf(pos.offset(0, -1, 0), pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1), pos.offset(0, 1, 0))
        val here = live.feetCell()
        return order.filter { solid(it) && it != here && it != here.offset(0, 1, 0) }.minByOrNull { eyeDistance(it) }
    }

    // ---- interact ---------------------------------------------------------------------------------------------

    /** Walk to the nearest bed in the loaded map, right-click it and report the server's answer ("New respawn position set!"). */
    suspend fun setRespawn(): Outcome {
        dead()?.let { return it }
        val ids = live.observation.idsFor("group:bed")
        val me = live.feetCell()
        val beds = if (ids.isEmpty()) emptyList() else live.session.map.find(ids, me, 96, 60).positions
            .filter { nodeDef(it)?.name?.endsWith("_bottom") ?: true }
            .sortedBy { (it.x - me.x) * (it.x - me.x) + (it.y - me.y) * (it.y - me.y) + (it.z - me.z) * (it.z - me.z) }
        if (beds.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no bed within 96 nodes in the loaded map; craft one (3 wool + 3 planks) or walk to the spawn beds near (0, 9, 0) and call again")
        val seq = live.session.chat.since(0, 1_000_000).lastOrNull()?.seq ?: 0L
        var last: Outcome? = null
        for (bed in beds.take(3)) {
            val r = interact(bed, false, null)
            last = r
            if (!r.ok) {
                val below = bed.y - me.y
                if (below >= 4) return Outcome.fail(r.reason ?: FailureReason.OUT_OF_RANGE, "the nearest bed ${cell(bed)} is $below nodes above you (you are at ${cell(me)}, probably underground or in a pit) and there is no walkable route: get out first (column up with `column`, or dig a stair/tunnel toward the bed with `dig_region`, or walk out along open ground), then call set_respawn again. Detail: ${r.detail}")
                continue
            }
            delay(1500)
            val said = live.session.chat.since(seq, 50).map { it.text }.filter { it.contains("respawn", ignoreCase = true) || it.contains("sleep", ignoreCase = true) || it.contains("bed", ignoreCase = true) }
            if (said.any { it.contains("respawn", ignoreCase = true) }) return Outcome.done(mapOf("bed" to cell(bed), "server_said" to said, "respawn_set" to true))
        }
        return Outcome.fail(FailureReason.NO_EFFECT, "clicked ${beds.take(3).map { cell(it) }} but the server did not confirm a respawn point" + (last?.takeIf { !it.ok }?.let { " (last: ${it.detail})" } ?: "") + "; a bed in protected land or a monster nearby can block it. Try another bed")
    }

    suspend fun interact(pos: NodePos, sneak: Boolean, item: String?): Outcome {
        dead()?.let { return it }
        val def = nodeDef(pos) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded yet")
        if (def.group("door_iron") > 0) return Outcome.fail(
            FailureReason.NO_EFFECT,
            "${def.name} at ${cell(pos)} is an iron-type (iron or copper) door: it cannot be opened by hand, only with redstone power (button, lever, pressure plate). Treat it as a wall: go around, or dig through the wall beside it (dig_region), if the area is not protected.",
            mapOf("node" to def.name, "openable_by_hand" to false),
        )
        if (item != null) {
            inv.wield(item) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        }
        approach(pos, reachOf() - 0.5)?.let { return it }
        val own = body.acquire("interact") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        try {
            val eye = body.eye()
            val hit = Rays.cast(eye, center(pos), Rays.pointableBlocks(live))
            val above = hit?.before ?: pos.offset(0, 1, 0)
            val (yaw, pitch) = Movement.faceFor(eye, center(pos))
            body.face(yaw, pitch)
            own.input = InputState(sneak = sneak)
            val formBefore = live.data.openForm
            val beforeName = def.name
            val beforeParam2 = map.node(pos)?.param2
            sendInteract(InteractAction.PLACE, PointedThing.Node(v(pos), v(above)), if (sneak) KeyBits.SNEAK else 0)
            delay(SETTLE_MILLIS + 200)
            val afterRaw = map.node(pos)
            val after = afterRaw?.let { live.data.nodes[it.content]?.name }
            val form = live.data.openForm?.takeIf { it != formBefore }
            return Outcome.done(
                buildMap {
                    put("node_before", beforeName)
                    put("node_after", after)
                    put("changed", after != beforeName || afterRaw?.param2 != beforeParam2)
                    put("formspec", form)
                    if (def.group("door") > 0) put("note", "a door toggles as a whole: interact ONCE per crossing (the top and the bottom half are the same door; a second call closes it again), then walk through with goto or hold_keys forward")
                    if (live.profile.isContainer(beforeName)) put("container", cell(pos))
                    put("position", cell(live.feetCell()))
                },
            )
        } finally {
            own.release("interact ended")
        }
    }

    companion object {
        const val TABLE_NEAR_DISTANCE = 5.0
        const val DEFAULT_REACH = 4.0
        const val SETTLE_MILLIS = 450L
        const val SLOW_RETRY_EXTRA_MILLIS = 700L
        const val COLLECT_MILLIS = 4_000L
        const val APPEAR_MILLIS = 1_000L
        @Suppress("unused") private val unused = hypot(0.0, 0.0)
    }
}
