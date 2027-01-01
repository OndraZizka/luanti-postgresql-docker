package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.protocol.command.Interact
import ch.zizka.luanti.avatar.protocol.command.InteractAction
import ch.zizka.luanti.avatar.protocol.command.KeyBits
import ch.zizka.luanti.avatar.protocol.command.PointedThing
import ch.zizka.luanti.avatar.skills.FailureReason
import ch.zizka.luanti.avatar.skills.Outcome
import ch.zizka.luanti.avatar.skills.Progress
import ch.zizka.luanti.avatar.world.entities.Entity
import ch.zizka.luanti.avatar.world.geometry.NodePos
import kotlinx.coroutines.delay

/** Fighting, shooting and digging down: skills that run for a while and watch the avatar's health. */
class Combat(private val live: Live) {
    private val data get() = live.data
    private val me get() = live.body.state.position

    private fun resolve(entityId: Int?, name: String?): Entity? {
        val all = live.session.entities.all().filter { !it.isItem && it.id != live.session.entities.selfId }
        if (entityId != null) return all.firstOrNull { it.id == entityId }
        return all.filter { name == null || it.name == name || it.name.endsWith(":$name") }
            .filter { name != null || live.profile.isHostile(it) }
            .minByOrNull { live.dist(it.position, me) }
    }

    /** Wields the carried item with the highest sum of damage groups per punch interval. */
    suspend fun wieldBest() = wieldWeapon()

    private suspend fun wieldWeapon() {
        val main = data.inventory["main"]?.slots.orEmpty().filterNotNull()
        val best = main.mapNotNull { s -> live.itemDef(s.name)?.let { d -> s.name to live.profile.weaponScore(d) } }
            .filter { it.second > 0 }.maxByOrNull { it.second }
        if (best != null) live.inventory.wield(best.first)
    }

    suspend fun attack(entityId: Int?, name: String?, hits: Int, timeoutSeconds: Double, retreatHp: Int, progress: Progress): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val first = resolve(entityId, name) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no matching target in view")
        if (first.isPlayer && entityId == null && name == null) return Outcome.fail(FailureReason.NOT_ALLOWED, "refusing to attack a player unless they are named explicitly")
        val id = first.id
        wieldWeapon()
        progress.report("wielding ${live.inventory.wielded()?.name}")
        val interval = (live.inventory.wielded()?.let { live.itemDef(it.name)?.tool?.fullPunchInterval } ?: 1.0f).toDouble() + 0.05
        val lease = live.body.acquire("attack") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        var landed = 0
        val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        var lastPunch = 0L
        var lastReport = 0L
        var gone = false
        try {
            while (System.nanoTime() < end && landed < hits) {
                if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "died while fighting", mapOf("hits" to landed))
                if (data.avatar.hp <= retreatHp) return Outcome.fail(FailureReason.NO_EFFECT, "hp ${data.avatar.hp} fell to the retreat threshold $retreatHp", mapOf("hits" to landed, "aborted_low_hp" to true))
                val t = live.session.entities[id]
                if (t == null) { gone = true; break }
                val d = live.dist(t.center, me.copy(y = me.y + 1.5))
                live.movement.lookAt(null, id)
                lease.input = if (d > 2.8) InputState(moving = true, aux1 = d > 6) else InputState()
                val now = System.nanoTime()
                if (d <= 3.6 && (now - lastPunch) / 1e9 >= interval) {
                    lastPunch = now
                    live.session.send(Interact(InteractAction.START_DIGGING, data.avatar.selectedSlot, PointedThing.Entity(id), live.body.pose().let { it.copy(keys = it.keys or KeyBits.DIG) }))
                    landed++
                    progress.report("hit $landed of $hits")
                }
                if (now - lastReport > 1_000_000_000L) { lastReport = now; progress.report("${t.name} at ${round1(d)} nodes, pos ${t.position}, me $me, hp ${data.avatar.hp}") }
                delay(50)
            }
        } finally {
            lease.release("attack ended")
        }
        val stillThere = live.session.entities[id] != null
        if (landed == 0 && stillThere) return Outcome.fail(FailureReason.TIMEOUT, "could not land a hit on ${first.name} in time", mapOf("hits" to 0, "target" to first.name, "target_gone" to false, "hp" to data.avatar.hp, "weapon" to live.inventory.wielded()?.name))
        return Outcome.done(mapOf("hits" to landed, "target" to first.name, "target_gone" to (gone || !stillThere), "hp" to data.avatar.hp, "weapon" to live.inventory.wielded()?.name))
    }

    /**
     * Right-clicks an entity (an animal, a villager, a boat): shears a sheep, feeds or breeds an animal, milks a cow with the
     * item wielded. Walks up to it first; never hits.
     */
    suspend fun useEntity(entityId: Int?, name: String?, item: String?): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val target = resolve(entityId, name) ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "no matching entity in view (entities lists them)")
        if (target.isPlayer) return Outcome.fail(FailureReason.NOT_ALLOWED, "use_entity is for animals and objects, not players")
        if (item != null) live.inventory.wield(item) ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$item' in the inventory")
        val lease = live.body.acquire("use_entity") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (stop it first)")
        val end = System.nanoTime() + 20_000_000_000L
        try {
            while (System.nanoTime() < end) {
                val t = live.session.entities[target.id] ?: return Outcome.fail(FailureReason.NO_SUCH_TARGET, "the entity is gone")
                val me = live.body.state.position
                val d = live.dist(t.center, me.copy(y = me.y + 1.5))
                live.movement.lookAt(null, target.id)
                if (d <= 3.0) break
                lease.input = InputState(moving = true)
                delay(50)
            }
            lease.input = InputState()
            delay(100)
            val held = live.inventory.wielded()?.name
            live.session.send(Interact(InteractAction.PLACE, data.avatar.selectedSlot, PointedThing.Entity(target.id), live.body.pose()))
            delay(600)
        } finally {
            lease.release("use_entity ended")
        }
        return Outcome.done(mapOf("entity" to target.id, "name" to target.name, "held" to live.inventory.wielded()?.name, "note" to "check inventory and entities to see what changed (wool, milk, a heart or a baby)"))
    }

    /** Best weapon score among carried items (1.0 is the bare hand). */
    fun bestWeaponScore(): Double =
        data.inventory["main"]?.slots.orEmpty().filterNotNull().mapNotNull { s -> live.itemDef(s.name)?.takeIf { it.tool != null }?.let { live.profile.weaponScore(it) } }.maxOrNull() ?: 1.0

    /** Runs away from [from] for a few seconds: sprinting, hopping over small obstacles. */
    suspend fun flee(from: Entity, seconds: Double): Outcome = fleeFrom(listOf(from), seconds)

    /** Runs away from all of [mobs] at once: the heading is the sum of the directions away from each, nearer mobs counting more. */
    suspend fun fleeFrom(mobs: List<Entity>, seconds: Double): Outcome {
        val lease = live.body.acquire("flee") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it)")
        val end = System.nanoTime() + (seconds * 1e9).toLong()
        var lastHop = 0L
        try {
            while (System.nanoTime() < end && data.avatar.hp > 0) {
                val current = mobs.mapNotNull { live.session.entities[it.id] }
                if (current.isEmpty()) break
                var ax = 0.0
                var az = 0.0
                var nearest = Double.MAX_VALUE
                for (t in current) {
                    val dx = me.x - t.position.x
                    val dz = me.z - t.position.z
                    val d = Math.hypot(dx, dz).coerceAtLeast(0.3)
                    ax += dx / d / d
                    az += dz / d / d
                    nearest = minOf(nearest, d)
                }
                if (nearest > 14.0) break
                live.body.face(Math.toDegrees(Math.atan2(-ax, az)), 0.0)
                val now = System.nanoTime()
                val hop = now - lastHop > 700_000_000L
                if (hop) lastHop = now
                lease.input = InputState(moving = true, aux1 = true, jump = hop)
                delay(100)
            }
        } finally {
            lease.release("flee ended")
        }
        val distance = mobs.mapNotNull { m -> live.session.entities[m.id]?.let { live.dist(it.position, me) } }.minOrNull() ?: 99.0
        return Outcome.done(mapOf("fled_from" to mobs.map { it.name }.distinct().joinToString(", "), "distance" to round1(distance)))
    }

    suspend fun shoot(entityId: Int?, target: NodePos?, weapon: String?, charge: Double): Outcome {
        if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "the avatar is dead")
        val bow = weapon ?: data.inventory["main"]?.slots.orEmpty().filterNotNull().firstOrNull { it.name.contains("bow") && !it.name.contains("arrow") }?.name
            ?: return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no bow in the inventory")
        if (live.inventory.wield(bow) == null) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no '$bow' in the inventory")
        if (data.inventory["main"]?.slots.orEmpty().none { it?.name?.contains("arrow") == true }) return Outcome.fail(FailureReason.NO_SUCH_ITEM, "no arrows in the inventory")
        val lease = live.body.acquire("shoot") ?: return Outcome.fail(FailureReason.BUSY, "the body is busy with an earlier action (a background job such as dig_region, fill_region or goto: poll luantibot_job_status, or call luantibot_stop to interrupt it); call stop first")
        try {
            val t = live.movement.lookAt(target, entityId)
            if (!t.ok) return t
            // Aim a little high: arrows drop over distance.
            val dist = if (entityId != null) live.session.entities[entityId]?.let { live.dist(it.position, me) } ?: 0.0 else target?.let { live.dist(me, ch.zizka.luanti.avatar.world.geometry.Vec3d(it.x.toDouble(), it.y.toDouble(), it.z.toDouble())) } ?: 0.0
            live.body.face(live.body.yawDegrees, live.body.pitchDegrees - Math.toDegrees(0.5 * 9.81 * (dist / 60.0) * (dist / 60.0) / maxOf(dist, 1.0) * 2))
            lease.input = InputState(zoom = true)
            delay((charge.coerceIn(0.2, 1.5) * 1000).toLong().coerceAtLeast(550))
            lease.input = InputState()
            delay(400)
            val arrow = live.session.entities.all().any { it.name.contains("arrow") }
            return Outcome.done(mapOf("shot" to true, "arrow_seen" to arrow))
        } finally {
            lease.release("shot")
        }
    }

    private companion object {
        const val QUIET_NANOS = 3_000_000_000L
        const val MAX_ACTIONS = 40
    }

    suspend fun defend(radius: Double, timeoutSeconds: Double, progress: Progress): Outcome {
        val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        var kills = 0
        var hits = 0
        while (System.nanoTime() < end) {
            if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "died while defending", mapOf("hits" to hits))
            val t = live.session.entities.all().filter { !it.isPlayer && !it.isItem && live.profile.isHostile(it) && live.dist(it.position, me) <= radius }
                .minByOrNull { live.dist(it.position, me) }
            if (t == null) { delay(250); continue }
            val left = (end - System.nanoTime()) / 1e9
            val r = attack(t.id, null, 6, minOf(left, 20.0), 6, progress)
            hits += (r.data["hits"] as? Int) ?: 0
            if (r.data["target_gone"] == true) kills++
            if (!r.ok && r.data["aborted_low_hp"] == true) return r
        }
        return Outcome.done(mapOf("hits" to hits, "kills" to kills, "hp" to data.avatar.hp))
    }

    /**
     * Fights by the caller's strategies (the `on_threat` ones) instead of plain punching: while a hostile mob is within [radius], the first possible
     * strategy is performed again and again (hit and step back, wall, hide, run, call for help), until no hostile mob has been near for a few
     * seconds, the avatar dies, nothing is possible any more, or [timeoutSeconds] pass. Reports every action taken.
     */
    suspend fun defendWith(strategies: List<String>, radius: Double, timeoutSeconds: Double, progress: Progress): Outcome {
        val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        val actions = ArrayList<Map<String, Any?>>()
        var quietSince = 0L
        var failedInARow = 0
        while (System.nanoTime() < end) {
            if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "died while defending", mapOf("actions" to actions))
            if (live.threatResponse.threats(radius).isEmpty()) {
                if (quietSince == 0L) quietSince = System.nanoTime()
                if (System.nanoTime() - quietSince > QUIET_NANOS) break
                delay(250)
                continue
            }
            quietSince = 0L
            val r = live.threatResponse.react(strategies, radius)
            if (r.ok) {
                failedInARow = 0
                actions += mapOf("strategy" to r.data["strategy"], "mobs" to r.data["mobs"], "result" to r.data["result"], "hp" to data.avatar.hp)
                progress.report("${r.data["strategy"]} against ${r.data["mobs"]}")
            } else {
                failedInARow++
                actions += mapOf("failed" to r.detail)
                if (failedInARow >= 2) return Outcome.fail(FailureReason.NO_EFFECT, "no strategy works against the mobs near: ${r.detail}", mapOf("actions" to actions))
                delay(500)
            }
            if (actions.size >= MAX_ACTIONS) break
        }
        return Outcome.done(mapOf("actions" to actions, "hostiles_left" to live.threatResponse.threats(radius).map { it.first.name }, "hp" to data.avatar.hp))
    }

    suspend fun mineToDepth(targetY: Int, timeoutSeconds: Double, progress: Progress): Outcome {
        val end = System.nanoTime() + (timeoutSeconds * 1e9).toLong()
        var dug = 0
        var dir = 0
        val dirs = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1)
        fun liquidAt(p: NodePos) = live.session.map.node(p)?.let { live.data.nodes[it.content]?.isLiquid } ?: false
        fun hazard(p: NodePos) = liquidAt(p) || live.session.map.node(p)?.let { n -> live.data.nodes[n.content]?.let { d -> live.profile.isHazard(d.name, d.groups, d.damagePerSecond) } } == true
        while (System.nanoTime() < end) {
            val f = live.feetCell()
            if (f.y <= targetY) return Outcome.done(mapOf("depth" to f.y, "blocks_dug" to dug, "position" to cell(f)))
            if (data.avatar.hp <= 0) return Outcome.fail(FailureReason.DEAD, "died while mining")
            val (dx, dz) = dirs[dir % 4]
            val a = NodePos(f.x + dx, f.y + 1, f.z + dz)
            val b = NodePos(f.x + dx, f.y, f.z + dz)
            val c = NodePos(f.x + dx, f.y - 1, f.z + dz)
            val below = NodePos(f.x + dx, f.y - 2, f.z + dz)
            if (live.session.map.node(c) == null || live.session.map.node(below) == null) return Outcome.fail(FailureReason.UNREACHABLE, "ground ahead is not loaded", mapOf("position" to cell(f), "blocks_dug" to dug))
            if (listOf(a, b, c, below, NodePos(f.x + dx * 2, f.y - 1, f.z + dz * 2)).any(::hazard)) {
                // turn away from lava or water; give up after a full circle
                dir++
                if (dir >= 4) return Outcome.fail(FailureReason.NO_EFFECT, "liquid or lava on every side at ${cell(f)}", mapOf("position" to cell(f), "blocks_dug" to dug))
                continue
            }
            for (p in listOf(a, b, c)) {
                val name = live.nodeName(p) ?: continue
                val def = live.data.nodes.byName(name)
                if (def != null && !def.walkable) continue
                val r = live.interaction.dig(p, 15.0, null, true)
                if (!r.ok && r.reason != FailureReason.NO_EFFECT) return Outcome.fail(r.reason ?: FailureReason.INTERNAL, r.detail ?: "dig failed", mapOf("position" to cell(f), "blocks_dug" to dug))
                if (r.ok) dug++
            }
            val step = live.movement.goto(c, 0.6, 10.0, false, Progress.NONE)
            if (!step.ok) return Outcome.fail(step.reason ?: FailureReason.UNREACHABLE, step.detail ?: "could not step down", mapOf("position" to cell(live.feetCell()), "blocks_dug" to dug))
            progress.report("at y=${live.feetCell().y}, $dug blocks dug")
        }
        return Outcome.fail(FailureReason.TIMEOUT, "did not reach y=$targetY in time", mapOf("position" to cell(live.feetCell()), "blocks_dug" to dug))
    }
}
