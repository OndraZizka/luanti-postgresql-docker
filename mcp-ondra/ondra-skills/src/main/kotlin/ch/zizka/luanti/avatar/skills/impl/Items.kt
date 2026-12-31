package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.game.ArmorSlot
import ch.zizka.luanti.avatar.game.FurnaceLayout
import ch.zizka.luanti.avatar.protocol.command.Interact
import ch.zizka.luanti.avatar.protocol.command.InteractAction
import ch.zizka.luanti.avatar.protocol.command.InventoryFields
import ch.zizka.luanti.avatar.protocol.command.KeyBits
import ch.zizka.luanti.avatar.protocol.command.PointedThing
import ch.zizka.luanti.avatar.protocol.defs.InventoryData
import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import ch.zizka.luanti.avatar.skills.ContainerRef
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.skills.SlotRef
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlinx.coroutines.delay

/** Inventory-level skills: moving, equipping, eating, dropping, handing over, containers and furnaces. */
class Items(private val live: Live) {
    private val inv get() = live.inventory
    private val data get() = live.data
    private val profile get() = live.profile
    private val crafting by lazy { Crafting(live, inv, live.interaction, live.movement) }

    // ---- crafting facade ------------------------------------------------------------------------------

    suspend fun craft(item: String, times: Int, progress: Progress) = crafting.craft(item, times, progress)

    /** For each set of materials, whether the carried items cover it (see [Crafting.covers]). */
    fun covers(needs: List<Map<String, Int>>): Outcome = Outcome.done(mapOf("covered" to crafting.covers(needs)))

    fun recipes(output: String?, ingredient: String?, craftableOnly: Boolean): Outcome {
        val book = profile.recipes
        if (book.all.isEmpty()) return Outcome.fail(FailureReason.NOT_IMPLEMENTED, "no recipe knowledge loaded; run scripts/dump-knowledge.sh or set ONDRA_KNOWLEDGE_DIR")
        var list = when {
            output != null -> crafting.recipesFor(output)
            ingredient != null -> book.using(ingredient, data.items).filter { it.type == ch.zizka.luanti.avatar.game.RecipeType.NORMAL }
            else -> book.all.filter { it.type == ch.zizka.luanti.avatar.game.RecipeType.NORMAL }
        }
        val craftableNow = list.filter { crafting.plan(it, 1) != null }
        if (craftableOnly) list = craftableNow
        return Outcome.done(
            mapOf(
                "count" to list.size,
                "recipes" to list.take(40).map { crafting.describe(it) + ("craftable_now" to (crafting.plan(it, 1) != null)) },
                "truncated" to (list.size > 40),
            ),
        )
    }

    suspend fun openCraftingTable(pos: NodePos): Outcome {
        val name = live.nodeName(pos) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded")
        if (!profile.isCraftingTable(name)) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "$name at ${cell(pos)} is not a crafting table")
        val r = live.interaction.interact(pos, false, null)
        closeForm()
        return if (r.ok) Outcome.done(mapOf("opened" to true, "craft_grid_slots" to (data.inventory[profile.craftList]?.slots?.size ?: 9), "position" to cell(live.feetCell()))) else r
    }

    // ---- describe -------------------------------------------------------------------------------------

    fun describe(item: String): Outcome {
        val def = data.items[item] ?: data.items.items.values.firstOrNull { it.name.endsWith(":$item") }
            ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "unknown item '$item'")
        val node = data.nodes.byName(def.name)
        return Outcome.done(
            buildMap {
                put("name", def.name)
                put("type", def.type.name.lowercase())
                put("stack_max", def.stackMax)
                put("groups", def.groups)
                put("range", def.range?.takeIf { it > 0f })
                put("armor_slot", profile.armorSlot(def)?.name?.lowercase())
                put("armor_points", profile.armorPoints(def))
                put("food_value", profile.foodValue(def))
                put("burn_time", profile.burnTime(def.name))
                def.tool?.let { t ->
                    put("tool", mapOf("full_punch_interval" to t.fullPunchInterval, "max_drop_level" to t.maxDropLevel,
                        "dig_groups" to t.groupCaps.mapValues { (_, c) -> mapOf("max_level" to c.maxLevel, "uses" to c.uses, "times" to c.times) },
                        "damage_groups" to t.damageGroups))
                }
                node?.let { put("node", mapOf("walkable" to it.walkable, "diggable" to it.diggable, "liquid" to it.isLiquid, "light_source" to it.lightSource)) }
                put("recipes", crafting.recipesFor(def.name).take(5).map { crafting.describe(it) })
            },
        )
    }

    // ---- moving ---------------------------------------------------------------------------------------

    private fun locate(ref: SlotRef, container: ContainerRef?): Pair<String, String> {
        if (container != null && ref.list.startsWith("container.")) {
            val p = container.pos
            return "nodemeta:${p.x},${p.y},${p.z}" to ref.list.removePrefix("container.")
        }
        return InventoryOps.PLAYER to ref.list
    }

    suspend fun moveItem(from: SlotRef, to: SlotRef, count: Int?, container: ContainerRef?): Outcome {
        val (fromInv, fromList) = locate(from, container)
        val (toInv, toList) = locate(to, container)
        val stack = sourceStack(fromInv, fromList, from.index, container)
            ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "slot ${from.list}[${from.index}] is empty")
        val n = (count ?: stack.count).coerceIn(1, stack.count)
        val before = data.inventory
        inv.move(fromList, from.index, toList, to.index, n, fromInv, toInv)
        val changed = inv.awaitChange(before) || container != null
        delay(150)
        return if (changed) Outcome.done(mapOf("moved" to n, "item" to stack.name, "from_after" to describeSlot(fromInv, fromList, from.index, container), "to_after" to describeSlot(toInv, toList, to.index, container)))
        else Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not move the item (wrong slot types, or the destination refuses it)")
    }

    private fun invOf(invSpec: String, container: ContainerRef?): InventoryData? =
        if (invSpec == InventoryOps.PLAYER) data.inventory else container?.let { live.session.nodeMeta[it.pos]?.inventory }

    private fun sourceStack(invSpec: String, list: String, index: Int, container: ContainerRef?) = invOf(invSpec, container)?.get(list)?.slots?.getOrNull(index)

    private fun describeSlot(invSpec: String, list: String, index: Int, container: ContainerRef?) = sourceStack(invSpec, list, index, container)?.toString()

    // ---- armor, food, use ------------------------------------------------------------------------------

    suspend fun equipArmor(item: String?, unequip: Boolean): Outcome {
        if (unequip) return unequipArmor(item)
        val main = data.inventory["main"]?.slots.orEmpty()
        val armorList = data.inventory[profile.armorList]?.slots.orEmpty()
        val best = HashMap<ArmorSlot, Pair<Int, Int>>() // slot -> (main index, points)
        for ((i, s) in main.withIndex()) {
            s ?: continue
            if (item != null && !inv.sameItem(s.name, item)) continue
            val def = live.itemDef(s.name) ?: continue
            val slot = profile.armorSlot(def) ?: continue
            val points = profile.armorPoints(def)
            if (best[slot]?.second ?: -1 < points) best[slot] = i to points
        }
        if (best.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_ITEM, if (item != null) "no armor piece '$item' in the inventory" else "no armor in the inventory")
        val equipped = LinkedHashMap<String, String?>()
        for ((slot, pick) in best) {
            val wireIdx = profile.armorIndex(slot)
            val current = armorList.getOrNull(wireIdx)
            val currentPoints = current?.let { live.itemDef(it.name)?.let { d -> profile.armorPoints(d) } } ?: -1
            if (item == null && currentPoints >= pick.second) continue
            val before = data.inventory
            inv.move("main", pick.first, profile.armorList, wireIdx, 1)
            inv.awaitChange(before)
            delay(150)
            equipped[slot.name.lowercase()] = data.inventory[profile.armorList]?.slots?.getOrNull(wireIdx)?.name
        }
        return Outcome.done(mapOf("equipped" to equipped, "armor_points" to armorPoints()))
    }

    private suspend fun unequipArmor(item: String?): Outcome {
        val list = data.inventory[profile.armorList]?.slots.orEmpty()
        val removed = ArrayList<String>()
        for (slot in ArmorSlot.entries) {
            val idx = profile.armorIndex(slot)
            val s = list.getOrNull(idx) ?: continue
            if (item != null && !inv.sameItem(s.name, item)) continue
            val before = data.inventory
            live.session.send(ch.zizka.luanti.avatar.protocol.command.InventoryAction("MoveSomewhere ${s.count} current_player ${profile.armorList} $idx current_player main"))
            inv.awaitChange(before)
            removed += s.name
        }
        return Outcome.done(mapOf("unequipped" to removed, "armor_points" to armorPoints()))
    }

    fun armorPoints(): Int = ArmorSlot.entries.sumOf { slot ->
        data.inventory[profile.armorList]?.slots?.getOrNull(profile.armorIndex(slot))?.let { s -> live.itemDef(s.name)?.let { profile.armorPoints(it) } } ?: 0
    }

    suspend fun eat(item: String?): Outcome {
        val main = data.inventory["main"]?.slots.orEmpty()
        val pick = main.withIndex().filter { (_, s) -> s != null && live.itemDef(s.name)?.let { profile.foodValue(it) } != null && (item == null || inv.sameItem(s.name, item)) }
            .maxByOrNull { (_, s) -> live.itemDef(s!!.name)?.let { profile.foodValue(it) } ?: 0 }
            ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, if (item != null) "no food '$item' in the inventory" else "no food in the inventory")
        val name = pick.value!!.name
        val before = inv.count(name)
        inv.wield(name)
        val r = useItem(name, "hold", EAT_SECONDS, null, null)
        delay(300)
        val after = inv.count(name)
        return if (after < before) Outcome.done(mapOf("ate" to true, "item" to name, "food_left" to after, "hold" to r.data))
        else Outcome.fail(FailureReason.NO_EFFECT, "$name was not consumed (not hungry, or the server needs the button held longer)", mapOf("ate" to false, "item" to name))
    }

    /** `use` left-click, `activate` right-click in the air, `hold` keeps the place button down for [seconds]. */
    suspend fun useItem(item: String?, mode: String, seconds: Double, target: NodePos?, entityId: Int?): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        if (item != null && inv.wield(item) == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        val held = inv.wielded()?.toString()
        val body = live.body
        val lease = body.acquire("use_item") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        try {
            if (target != null) live.movement.lookAt(target, null) else if (entityId != null) live.movement.lookAt(null, entityId)
            val pointed: PointedThing = when {
                entityId != null -> PointedThing.Entity(entityId)
                target != null -> PointedThing.Node(ch.zizka.luanti.avatar.protocol.wire.V3i(target.x, target.y, target.z), ch.zizka.luanti.avatar.protocol.wire.V3i(target.x, target.y + 1, target.z))
                else -> PointedThing.Nothing
            }
            suspend fun send(action: InteractAction, keys: Int) = live.session.send(Interact(action, data.avatar.selectedSlot, pointed, body.pose().let { it.copy(keys = it.keys or keys) }))
            when (mode) {
                "use" -> send(InteractAction.USE, KeyBits.DIG)
                "activate" -> send(InteractAction.ACTIVATE, KeyBits.PLACE)
                "hold" -> {
                    lease.input = InputState(place = true)
                    send(InteractAction.ACTIVATE, KeyBits.PLACE)
                    val end = System.nanoTime() + (seconds.coerceIn(0.1, 10.0) * 1e9).toLong()
                    while (System.nanoTime() < end) delay(100)
                }
                else -> return Outcome.fail(FailureReason.INVALID_ARGUMENT, "mode must be use, activate or hold")
            }
            delay(200)
            return Outcome.done(mapOf("used" to true, "item_before" to held, "item_after" to inv.wielded()?.toString(), "count_left" to (inv.wielded()?.count ?: 0)))
        } finally {
            lease.release("use ended")
        }
    }

    // ---- drop and give --------------------------------------------------------------------------------

    suspend fun drop(item: String, count: Int?, all: Boolean): Outcome {
        var left = if (all) inv.count(item) else (count ?: 1)
        if (left <= 0) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        val have = inv.count(item)
        left = left.coerceAtMost(have)
        val start = left
        while (left > 0) {
            val idx = inv.find(item) ?: break
            val s = inv.stack("main", idx) ?: break
            val n = minOf(left, s.count)
            val before = data.inventory
            inv.drop("main", idx, n)
            if (!inv.awaitChange(before)) break
            left -= n
        }
        val dropped = start - left
        return if (dropped > 0) Outcome.done(mapOf("dropped" to dropped, "item" to item, "left" to inv.count(item)))
        else Outcome.fail(FailureReason.SERVER_REJECTED, "the server did not drop $item")
    }

    suspend fun give(player: String, item: String, count: Int?, timeoutSeconds: Double, progress: Progress): Outcome {
        val have = inv.count(item)
        if (have == 0) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        val target = live.session.entities.all().firstOrNull { it.isPlayer && it.name == player }
            ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "player '$player' is not within view; they must be within ~120 nodes")
        val n = (count ?: have).coerceIn(1, have)
        val dest = NodePos(Math.round(target.position.x).toInt(), Math.round(target.position.y + 0.5).toInt(), Math.round(target.position.z).toInt())
        progress.report("walking to $player")
        val walk = live.movement.goto(dest, 2.5, timeoutSeconds, false, progress)
        if (!walk.ok) return walk
        val now = live.session.entities[target.id]?.center ?: target.center
        live.movement.lookAt(NodePos(Math.round(now.x).toInt(), Math.round(now.y).toInt(), Math.round(now.z).toInt()), null)
        delay(200)
        val items0 = live.session.entities.all().filter { it.isItem }.map { it.id }.toSet()
        val dropped = drop(item, n, false)
        if (!dropped.ok) return dropped
        // The drop flies towards the player; if they pick it up the item entities vanish.
        delay(2500)
        val stillThere = live.session.entities.all().count { it.isItem && it.id !in items0 && live.dist(it.position, live.body.state.position) < 8 }
        return Outcome.done(mapOf("given" to (stillThere == 0), "item" to item, "count" to dropped.data["dropped"], "left_on_ground" to (stillThere > 0), "player" to player))
    }

    suspend fun recoverItems(timeoutSeconds: Double, progress: Progress): Outcome {
        val start = System.nanoTime()
        val before = data.inventory
        var collected = 0
        val seen = HashSet<Int>()
        while ((System.nanoTime() - start) / 1e9 < timeoutSeconds) {
            val items = live.session.entities.all().filter { it.isItem && it.id !in seen && live.dist(it.position, live.body.state.position) < 48 }
                .sortedBy { live.dist(it.position, live.body.state.position) }
            val next = items.firstOrNull() ?: break
            seen += next.id
            progress.report("collecting ${next.itemString}")
            val t = NodePos(Math.round(next.position.x).toInt(), Math.round(next.position.y + 0.3).toInt(), Math.round(next.position.z).toInt())
            live.movement.goto(t, 0.8, 20.0, true, Progress.NONE)
            delay(400)
            collected++
        }
        val gained = HashMap<String, Int>()
        data.inventory["main"]?.slots.orEmpty().filterNotNull().forEach { gained.merge(it.name, it.count, Int::plus) }
        before["main"]?.slots.orEmpty().filterNotNull().forEach { gained.merge(it.name, -it.count, Int::plus) }
        return Outcome.done(mapOf("collected" to collected, "gained" to gained.filter { it.value > 0 }, "lost" to live.session.entities.all().count { it.isItem && it.id !in seen }))
    }

    // ---- containers ------------------------------------------------------------------------------------

    private suspend fun closeForm() {
        val form = data.openForm ?: return
        live.session.send(InventoryFields(form, mapOf("quit" to "true")))
    }

    suspend fun container(pos: NodePos, action: String, item: String?, count: Int?): Outcome {
        val name = live.nodeName(pos) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded")
        if (!profile.isContainer(name)) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "$name at ${cell(pos)} is not a container")
        if (action == "close") {
            closeForm()
            return Outcome.done(mapOf("closed" to true))
        }
        val opened = live.interaction.interact(pos, false, null)
        if (!opened.ok) return opened
        delay(250)
        try {
            val meta = live.session.nodeMeta[pos]
            val lists = meta?.inventory?.lists.orEmpty()
            if (action == "list") return Outcome.done(listing(lists))
            val spec = "nodemeta:${pos.x},${pos.y},${pos.z}"
            val listName = if ("main" in lists) "main" else lists.keys.firstOrNull() ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "$name has no inventory")
            var moved = 0
            if (action == "take") {
                val slots = lists.getValue(listName).slots
                for ((i, s) in slots.withIndex()) {
                    s ?: continue
                    if (item != null && !inv.sameItem(s.name, item)) continue
                    val n = if (count != null) minOf(count - moved, s.count) else s.count
                    if (n <= 0) break
                    inv.move(listName, i, "main", firstFreeMain(s.name) ?: break, n, spec, InventoryOps.PLAYER)
                    delay(120)
                    moved += n
                    if (count != null && moved >= count) break
                }
            } else if (action == "put") {
                if (item == null) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "put needs an item")
                var left = count ?: inv.count(item)
                while (left > 0) {
                    val idx = inv.find(item) ?: break
                    val s = inv.stack("main", idx) ?: break
                    val n = minOf(left, s.count)
                    val target = firstFreeIn(lists.getValue(listName), item) ?: break
                    inv.move("main", idx, listName, target, n, InventoryOps.PLAYER, spec)
                    delay(150)
                    left -= n
                    moved += n
                }
            } else return Outcome.fail(FailureReason.INVALID_ARGUMENT, "action must be list, take, put or close")
            delay(200)
            return Outcome.done(listing(live.session.nodeMeta[pos]?.inventory?.lists.orEmpty()) + ("moved" to moved))
        } finally {
            closeForm()
        }
    }

    /**
     * Opens each of the containers at [positions], or every chest-like container within [radius] nodes of the avatar
     * when [positions] is null (nearest first, at most [MAX_CONTAINERS]), and returns what is inside all of them plus
     * the totals per item. With action `sort` each container's `main` list is tidied first: partial stacks of the same
     * item are merged and the stacks packed to the front. Containers that cannot be opened are reported in `failed`.
     */
    suspend fun containers(positions: List<NodePos>?, radius: Double, action: String): Outcome {
        if (action != "list" && action != "sort" && action != "organize") return Outcome.fail(FailureReason.INVALID_ARGUMENT, "action must be list, sort or organize for several containers")
        val found = (positions ?: containersAround(radius)).take(MAX_CONTAINERS)
        if (found.isEmpty()) return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no container within ${round1(radius)} nodes of ${cell(live.feetCell())}")
        val gathered = if (action == "organize") consolidate(found) else null
        val result = containersListed(positions ?: found, radius, if (action == "organize") "sort" else action)
        if (gathered == null) return result
        return result.copy(data = result.data + ("organized" to gathered))
    }

    /** Moves every item type into one of the chests at [found] (see [planConsolidation]); reports what was done. */
    private suspend fun consolidate(found: List<NodePos>): Map<String, Any?> {
        val maxOf = { name: String -> live.itemDef(name)?.stackMax ?: 64 }
        val usable = ArrayList<NodePos>()
        val contents = ArrayList<List<ch.zizka.luanti.avatar.protocol.defs.ItemStack?>>()
        for (pos in found) {
            val name = live.nodeName(pos) ?: continue
            if (!profile.isContainer(name) || !live.interaction.interact(pos, false, null).ok) continue
            delay(250)
            try {
                val main = live.session.nodeMeta[pos]?.inventory?.lists?.get("main") ?: continue
                usable += pos
                contents += main.slots.toList()
            } finally {
                closeForm()
            }
        }
        val moves = planConsolidation(contents, maxOf)
        for (m in moves) {
            val a = usable[m.from]
            val b = usable[m.to]
            inv.move("main", m.fromSlot, "main", m.toSlot, m.count, "nodemeta:${a.x},${a.y},${a.z}", "nodemeta:${b.x},${b.y},${b.z}")
            delay(130)
        }
        delay(250)
        return mapOf("chests" to usable.size, "moves" to moves.size)
    }

    private suspend fun containersListed(found: List<NodePos>, radius: Double, action: String): Outcome {
        val entries = ArrayList<Map<String, Any?>>()
        val failed = ArrayList<Map<String, Any?>>()
        val totals = LinkedHashMap<String, Int>()
        for (pos in found.take(MAX_CONTAINERS)) {
            val name = live.nodeName(pos)
            if (name == null || !profile.isContainer(name)) {
                failed += mapOf("position" to cell(pos), "detail" to (if (name == null) "not loaded" else "$name is not a container"))
                continue
            }
            val opened = live.interaction.interact(pos, false, null)
            if (!opened.ok) {
                failed += mapOf("position" to cell(pos), "name" to name, "detail" to (opened.detail ?: opened.reason?.name))
                continue
            }
            delay(250)
            try {
                var lists = live.session.nodeMeta[pos]?.inventory?.lists.orEmpty()
                val entry = linkedMapOf<String, Any?>("position" to cell(pos), "name" to name)
                if (action == "sort") {
                    val main = lists["main"]
                    if (main == null) {
                        entry["sorted"] = false
                        entry["note"] = "no main list, left alone"
                    } else {
                        val moves = planStacking(main.slots) { live.itemDef(it)?.stackMax ?: 64 }
                        val spec = "nodemeta:${pos.x},${pos.y},${pos.z}"
                        for (m in moves) {
                            inv.move("main", m.from, "main", m.to, m.count, spec, spec)
                            delay(130)
                        }
                        delay(250)
                        entry["sorted"] = true
                        entry["moves"] = moves.size
                        entry["stacks_before"] = main.slots.count { it != null }
                        lists = live.session.nodeMeta[pos]?.inventory?.lists ?: lists
                    }
                }
                lists["main"]?.let { main ->
                    entry["stacks"] = main.slots.count { it != null }
                    entry["free_slots"] = main.slots.count { it == null }
                }
                entry.putAll(listing(lists))
                lists.values.forEach { l -> l.slots.filterNotNull().forEach { totals.merge(it.name, it.count, Int::plus) } }
                entries += entry
            } finally {
                closeForm()
            }
        }
        val data = buildMap<String, Any?> {
            put("count", entries.size)
            put("containers", entries)
            put("totals", totals.entries.sortedByDescending { it.value }.associate { it.key to it.value })
            if (failed.isNotEmpty()) put("failed", failed)
            if (found.size > MAX_CONTAINERS) put("skipped", found.size - MAX_CONTAINERS)
        }
        return if (entries.isEmpty()) Outcome.fail(FailureReason.NO_SUCH_TARGET, "none of the ${failed.size} containers could be opened", data) else Outcome.done(data)
    }

    /** Chest-like containers (not furnaces) within [radius] nodes of the avatar, nearest first. */
    private fun containersAround(radius: Double): List<NodePos> {
        val centre = live.feetCell()
        val reach = radius.toInt().coerceIn(1, 16)
        val up = minOf(reach, 6)
        val found = ArrayList<Pair<NodePos, Double>>()
        for (dx in -reach..reach) for (dz in -reach..reach) for (dy in -up..up) {
            val d = Math.sqrt((dx * dx + dy * dy + dz * dz).toDouble())
            if (d > radius) continue
            val p = centre.offset(dx, dy, dz)
            val n = live.nodeName(p) ?: continue
            if (profile.isContainer(n) && profile.furnace(n) == null) found += p to d
        }
        return found.sortedBy { it.second }.map { it.first }
    }

    private fun listing(lists: Map<String, ch.zizka.luanti.avatar.protocol.defs.InvList>): Map<String, Any?> =
        mapOf("lists" to lists.mapValues { (_, l) -> l.slots.mapIndexedNotNull { i, s -> s?.let { mapOf("slot" to i, "name" to it.name, "count" to it.count) } } })

    private fun firstFreeMain(name: String): Int? {
        val slots = data.inventory["main"]?.slots.orEmpty()
        slots.indices.firstOrNull { slots[it]?.name == name && (slots[it]!!.count < (live.itemDef(name)?.stackMax ?: 64)) }?.let { return it }
        return slots.indices.firstOrNull { slots[it] == null }
    }

    private fun firstFreeIn(list: ch.zizka.luanti.avatar.protocol.defs.InvList, name: String): Int? =
        list.slots.indices.firstOrNull { list.slots[it]?.name == name && list.slots[it]!!.count < (live.itemDef(name)?.stackMax ?: 64) }
            ?: list.slots.indices.firstOrNull { list.slots[it] == null }

    // ---- smelting --------------------------------------------------------------------------------------

    suspend fun smelt(pos: NodePos, item: String, fuel: String, count: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        val name = live.nodeName(pos) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "${cell(pos)} is not loaded")
        val layout: FurnaceLayout = profile.furnace(name) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "$name at ${cell(pos)} is not a furnace")
        val inputIdx = inv.find(item) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        val fuelIdx = inv.find(fuel) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no fuel '$fuel' in the inventory")
        val itemName = inv.stack("main", inputIdx)!!.name
        val fuelName = inv.stack("main", fuelIdx)!!.name
        val n = count.coerceIn(1, inv.count(itemName))
        val burn = profile.burnTime(fuelName) ?: 0.0
        val cookSeconds = 10.0
        val fuelNeeded = if (burn > 0) kotlin.math.ceil(n * cookSeconds / burn).toInt().coerceAtLeast(1) else 1
        val reach = Crafting(live, inv, live.interaction, live.movement).approachNode(pos)
        if (!reach.ok) return reach
        val opened = live.interaction.interact(pos, false, null)
        if (!opened.ok) return opened
        delay(250)
        val spec = "nodemeta:${pos.x},${pos.y},${pos.z}"
        try {
            inv.move("main", inv.find(fuelName) ?: fuelIdx, layout.fuel, 0, minOf(fuelNeeded, inv.count(fuelName)), InventoryOps.PLAYER, spec)
            delay(200)
            inv.move("main", inv.find(itemName) ?: inputIdx, layout.src, 0, n, InventoryOps.PLAYER, spec)
            val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
            var output: ItemStack? = null
            var lastReport = 0L
            while (System.nanoTime() < end) {
                delay(1000)
                val dst = live.session.nodeMeta[pos]?.inventory?.get(layout.dst)?.slots?.firstOrNull()
                val src = live.session.nodeMeta[pos]?.inventory?.get(layout.src)?.slots?.firstOrNull()
                if (dst != null) output = dst
                if (System.nanoTime() - lastReport > 2_000_000_000L) {
                    lastReport = System.nanoTime()
                    progress.report("smelting: ${dst?.count ?: 0} done, ${src?.count ?: 0} left")
                }
                if (src == null && dst != null) break
                if (dst != null && dst.count >= n) break
            }
            val result = live.session.nodeMeta[pos]?.inventory?.get(layout.dst)?.slots?.firstOrNull()
            if (result != null) {
                inv.move(layout.dst, 0, "main", firstFreeMain(result.name) ?: 0, result.count, spec, InventoryOps.PLAYER)
                delay(250)
            }
            return if (result != null) Outcome.done(mapOf("output" to mapOf("name" to result.name, "count" to result.count), "fuel_used" to fuelNeeded))
            else Outcome.fail(FailureReason.TIMEOUT, "nothing came out of the furnace within ${timeoutSeconds.toInt()} s", mapOf("output" to null))
        } finally {
            closeForm()
        }
    }

    companion object {
        const val EAT_SECONDS = 2.2
        const val MAX_CONTAINERS = 12
        @Suppress("unused") private val unusedVec = Vec3d.ZERO
    }
}
