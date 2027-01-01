package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.control.path.Pathfinder
import ch.zizka.luanti.avatar.protocol.command.Interact
import ch.zizka.luanti.avatar.protocol.command.InteractAction
import ch.zizka.luanti.avatar.protocol.command.KeyBits
import ch.zizka.luanti.avatar.protocol.command.PointedThing
import ch.zizka.luanti.avatar.world.entities.Entity
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext

/**
 * The standing combat order the caller sets with `combat_policy`. It runs inside the reflex loop, so it reacts within a fraction of a second
 * without a model turn: when a mob qualifies, it takes the body away from whatever tool call holds it (that call ends as preempted), fights
 * or flees until the mobs are dead or gone, and lets go. The caller may change the policy at any moment; the running engagement notices at
 * once.
 *
 * Whether a mob is a threat at all depends on what it can do: a melee mob needs a walkable route to the avatar, a creeper needs that route
 * and a line of sight, an archer needs a clear line of sight within bow range; a mob behind a wall is no threat.
 */
class CombatPolicy(private val live: Live, private val note: (String) -> Unit) {
    enum class Kind { DEFAULT, ATTACK_ON_SPOT, ATTACK_ENEMIES, ATTACK_APPROACHING, RUN_AWAY }

    data class Setting(val kind: Kind, val distance: Double, val retreatHp: Int)

    @Volatile
    var setting = Setting(Kind.ATTACK_APPROACHING, 5.0, DEFAULT_RETREAT_HP)
        private set

    private val pathfinder = Pathfinder()
    private val pathCache = HashMap<Int, Pair<Long, Boolean>>()
    private val lastDistance = HashMap<Int, Pair<Long, Double>>()
    private val engaged = HashSet<Int>()
    private val ignored = HashMap<Int, Long>()

    fun set(kind: Kind, distance: Double?, retreatHp: Int?) {
        val d = distance ?: when (kind) {
            Kind.ATTACK_ON_SPOT -> 4.0
            Kind.ATTACK_ENEMIES -> 16.0
            Kind.ATTACK_APPROACHING -> 5.0
            Kind.RUN_AWAY -> 8.0
            Kind.DEFAULT -> 0.0
        }
        setting = Setting(kind, d, retreatHp ?: if (kind == Kind.DEFAULT || kind == Kind.RUN_AWAY) 0 else DEFAULT_RETREAT_HP)
        engaged.clear()
        note("combat policy ${kind.name} distance ${d} retreat hp ${setting.retreatHp}")
    }

    fun describe(): Map<String, Any?> = mapOf("policy" to setting.kind.name, "distance" to setting.distance, "retreat_hp" to setting.retreatHp)

    private val me get() = live.body.state.position

    // ---- what is a threat ------------------------------------------------------------------------------------------------

    private fun name(e: Entity) = e.name.substringAfter(':')

    private fun ranged(e: Entity) = RANGED.any { name(e).contains(it) }
    private fun flying(e: Entity) = FLYING.any { name(e).contains(it) }
    private fun creeper(e: Entity) = name(e).contains("creeper")

    private fun solid(p: NodePos): Boolean {
        val raw = live.session.map.node(p) ?: return true
        return live.data.nodes[raw.content]?.let { it.walkable && !it.isLiquid } ?: true
    }

    /** True when nothing solid lies between the avatar's eyes and the mob's centre. */
    fun lineOfSight(e: Entity): Boolean {
        val eye = live.body.eye()
        val target = e.center
        val hit = Rays.cast(Vec3d(eye.x, eye.y, eye.z), target) { solid(it) }
        return hit == null
    }

    /** True when the mob could walk to the avatar (cached for a second and a half: a path search is not free). */
    private fun hasRoute(e: Entity): Boolean {
        val now = System.nanoTime()
        pathCache[e.id]?.let { if (now - it.first < ROUTE_CACHE_NANOS) return it.second }
        val start = Vec3d(e.position.x, e.position.y + 0.05, e.position.z).toNodePos()
        var goal = live.feetCell()
        for (k in 0..3) { if (solid(goal.offset(0, -1, 0))) break; goal = goal.offset(0, -1, 0) }
        val ok = if (Math.abs(start.x - goal.x) + Math.abs(start.z - goal.z) <= 2 && Math.abs(start.y - goal.y) <= 2) true
        else runCatching {
            val r = pathfinder.findPath(start, goal, live.world, strict = false, maxExpansions = ROUTE_EXPANSIONS, maxDrop = 4, unknownCost = 2.0)
            // Only a search that proved there is no way counts; running out of room, an unloaded frontier or a goal cell in mid-air (the avatar
            // is hopping) are uncertain, and then the mob counts as able to come.
            r.complete || (r.failureReason != ch.zizka.luanti.avatar.control.path.PathFailure.UNREACHABLE && live.dist(e.position, me) <= UNCERTAIN_RANGE)
        }.getOrDefault(true)
        pathCache[e.id] = now to ok
        if (pathCache.size > 64) pathCache.entries.removeIf { now - it.value.first > 10_000_000_000L }
        return ok
    }

    /** Can this hostile mob hurt the avatar right now? */
    fun isThreat(e: Entity, distance: Double): Boolean = when {
        ranged(e) && !creeper(e) -> distance <= ARCHER_RANGE && lineOfSight(e)
        flying(e) -> distance <= 24.0 && lineOfSight(e)
        creeper(e) -> distance <= 20.0 && lineOfSight(e) && hasRoute(e)
        else -> hasRoute(e)
    }

    private fun mobs(): List<Pair<Entity, Double>> {
        val self = live.session.entities.selfId
        val m = me
        return live.session.entities.all()
            .filter { !it.isPlayer && !it.isItem && it.id != self && it.attachedTo == null }
            .map { it to live.dist(it.position, m) }
    }

    private fun approaching(e: Entity, d: Double): Boolean {
        val now = System.nanoTime()
        val prev = lastDistance[e.id]
        if (prev == null || now - prev.first > 1_500_000_000L) lastDistance[e.id] = now to d
        else if (now - prev.first > 250_000_000L) lastDistance[e.id] = now to d
        return d < 2.5 || (prev != null && d < prev.second - 0.05) || e.id in engaged
    }

    /** The mobs the current policy wants to act against, nearest first. */
    fun targets(): List<Entity> {
        val s = setting
        val all = mobs()
        val picked: List<Pair<Entity, Double>> = when (s.kind) {
            Kind.DEFAULT -> emptyList()
            Kind.ATTACK_ON_SPOT -> all.filter { it.second <= s.distance && !(creeper(it.first) && it.second > 2.0 && false) }
            Kind.ATTACK_ENEMIES -> all.filter { live.profile.isHostile(it.first) && it.second <= s.distance && isThreat(it.first, it.second) }
            Kind.ATTACK_APPROACHING -> all.filter {
                live.profile.isHostile(it.first) && isThreat(it.first, it.second) &&
                    (it.second < s.distance && approaching(it.first, it.second) || (it.first.id in engaged && it.second < s.distance + 3.0))
            }
            Kind.RUN_AWAY -> all.filter {
                live.profile.isHostile(it.first) && isThreat(it.first, it.second) &&
                    (it.second < s.distance && approaching(it.first, it.second) || (it.first.id in engaged && it.second < s.distance + 4.0))
            }
        }
        val now = System.nanoTime()
        ignored.entries.removeIf { it.value < now }
        val out = picked.filter { it.first.id !in ignored }.sortedBy { it.second }.map { it.first }
        engaged.clear()
        engaged += out.map { it.id }
        return out
    }

    /** Number of nodes one can run in direction (dx, dz) from the feet: free head room, ground at most one step up or two down. */
    private fun openLength(dx: Double, dz: Double): Int {
        val f = live.feetCell()
        var y = f.y
        var n = 0
        for (i in 1..8) {
            val x = Math.round(me.x + dx * i).toInt()
            val z = Math.round(me.z + dz * i).toInt()
            fun free(yy: Int) = !solid(NodePos(x, yy, z))
            when {
                free(y) && free(y + 1) && solid(NodePos(x, y - 1, z)) -> {}
                free(y) && free(y + 1) && free(y - 1) && solid(NodePos(x, y - 2, z)) -> y -= 1
                free(y) && free(y + 1) && free(y - 1) && free(y - 2) && solid(NodePos(x, y - 3, z)) -> y -= 2
                free(y + 1) && free(y + 2) && solid(NodePos(x, y, z)) -> y += 1
                else -> return n
            }
            n++
        }
        return n
    }

    /** Yaw (degrees) to run: away from the mobs (the vector ax, az points away), bent towards the direction with the most open ground. */
    private fun fleeHeading(ax: Double, az: Double): Double {
        val away = Math.atan2(-ax, az)
        var best = away
        var bestScore = -1e9
        for (k in 0 until 16) {
            val a = away + k * Math.PI / 8 * (if (k % 2 == 0) 1 else -1) * ((k + 1) / 2)
            val dx = -Math.sin(a)
            val dz = Math.cos(a)
            val score = openLength(dx, dz) * 1.0 + Math.cos(a - away) * 4.0
            if (score > bestScore) { bestScore = score; best = a }
        }
        return Math.toDegrees(best)
    }

    private fun punchInterval() = (live.inventory.wielded()?.let { live.itemDef(it.name)?.tool?.fullPunchInterval } ?: 1.0f).toDouble() + 0.05

    // ---- the engagement ---------------------------------------------------------------------------------------------------

    /** Called by the reflex loop: if the policy has targets, take the body and deal with them until none are left. True when it acted. */
    suspend fun tick(): Boolean {
        if (setting.kind == Kind.DEFAULT || live.data.avatar.hp <= 0) return false
        if (targets().isEmpty()) return false
        val lease = live.body.acquire("combat_policy", preempt = true) ?: return false
        var fights = 0
        var fled = 0
        var kills = 0
        val startHp = live.data.avatar.hp
        note("combat policy ${setting.kind} engaged: ${targets().take(4).joinToString { name(it) }}; taking the body from the running action")
        var lastSeen = System.nanoTime()
        var lastPunch = 0L
        var lastHop = 0L
        var wielded = false
        var watched = -1
        var bestD = 0.0
        var lastProgress = System.nanoTime()
        var punchesAtMark = 0
        try {
            while (coroutineContext.isActive && live.data.avatar.hp > 0) {
                val s = setting
                if (s.kind == Kind.DEFAULT) break
                val ts = targets()
                val now = System.nanoTime()
                if (ts.isEmpty()) {
                    if (now - lastSeen > GRACE_NANOS) break
                    lease.input = InputState()
                    delay(80)
                    continue
                }
                lastSeen = now
                val nearest = ts.first()
                val d = live.dist(nearest.center, me.copy(y = me.y + 1.5))
                if (nearest.id != watched) { watched = nearest.id; bestD = d; lastProgress = now }
                else if (d < bestD - 1.0) { bestD = d; lastProgress = now }
                if (fights > punchesAtMark) { punchesAtMark = fights; lastProgress = now }
                if (s.kind != Kind.RUN_AWAY && now - lastProgress > STALL_NANOS) {
                    ignored[nearest.id] = now + IGNORE_NANOS
                    note("combat policy: cannot get at ${name(nearest)} (${d.toInt()} nodes, no progress for ${STALL_NANOS / 1_000_000_000L} s); ignoring it for ${IGNORE_NANOS / 1_000_000_000L} s")
                    lastProgress = now
                    continue
                }
                val lowHp = s.retreatHp > 0 && live.data.avatar.hp <= s.retreatHp
                val unarmedWeak = s.kind != Kind.ATTACK_ON_SPOT && live.combat.bestWeaponScore() < Reflexes.ARMED_SCORE &&
                    (ts.size >= 3 || WEAK.none { name(nearest).contains(it) })
                val flee = s.kind == Kind.RUN_AWAY || lowHp || unarmedWeak || (creeper(nearest) && s.kind != Kind.ATTACK_ON_SPOT) ||
                    (ts.count { live.profile.isHostile(it) } >= 4 && live.combat.bestWeaponScore() < Reflexes.ARMED_SCORE)
                if (flee) {
                    fled++
                    var ax = 0.0
                    var az = 0.0
                    for (t in ts) {
                        val dx = me.x - t.position.x
                        val dz = me.z - t.position.z
                        val dd = Math.hypot(dx, dz).coerceAtLeast(0.3)
                        ax += dx / dd / dd
                        az += dz / dd / dd
                    }
                    var heading = fleeHeading(ax, az)
                    // Against archers a straight line is the easiest target: weave from side to side.
                    if (ts.any { ranged(it) }) heading += if ((now / 500_000_000L) % 2 == 0L) 35.0 else -35.0
                    live.body.face(heading, 0.0)
                    // Hopping slows the sprint; jump only when something solid stands in the way.
                    val rad = Math.toRadians(heading)
                    val ahead = NodePos(Math.round(me.x - Math.sin(rad)).toInt(), live.feetCell().y, Math.round(me.z + Math.cos(rad)).toInt())
                    val hop = solid(ahead) && now - lastHop > 400_000_000L
                    if (hop) lastHop = now
                    lease.input = InputState(moving = true, aux1 = true, jump = hop)
                    // A melee mob that keeps up (zombies do) bites while we run: hit back whenever one is within reach, then run on.
                    val biter = ts.firstOrNull { !ranged(it) && !creeper(it) && live.dist(it.center, me.copy(y = me.y + 1.5)) <= 2.8 }
                    if (biter != null && (now - lastPunch) / 1e9 >= punchInterval()) {
                        lastPunch = now
                        live.combat.wieldBest()
                        live.movement.lookAt(null, biter.id)
                        live.session.send(Interact(InteractAction.START_DIGGING, live.data.avatar.selectedSlot, PointedThing.Entity(biter.id), live.body.pose().let { it.copy(keys = it.keys or KeyBits.DIG) }))
                        fights++
                    }
                } else {
                    if (!wielded) { live.combat.wieldBest(); wielded = true }
                    live.movement.lookAt(null, nearest.id)
                    lease.input = if (d > 2.8) InputState(moving = true, aux1 = d > 6) else InputState()
                    val interval = punchInterval()
                    if (d <= 3.6 && (now - lastPunch) / 1e9 >= interval) {
                        lastPunch = now
                        live.session.send(Interact(InteractAction.START_DIGGING, live.data.avatar.selectedSlot, PointedThing.Entity(nearest.id), live.body.pose().let { it.copy(keys = it.keys or KeyBits.DIG) }))
                        fights++
                    }
                }
                delay(50)
            }
        } finally {
            lease.release("combat policy done")
            engaged.clear()
            note("combat policy finished: ${fights} punches, ran for ${fled} ticks, hp $startHp -> ${live.data.avatar.hp}")
        }
        return true
    }

    companion object {
        const val DEFAULT_RETREAT_HP = 8
        const val ARCHER_RANGE = 20.0
        const val ROUTE_CACHE_NANOS = 1_500_000_000L
        const val ROUTE_EXPANSIONS = 2500
        const val UNCERTAIN_RANGE = 8.0
        const val UNARMED_SAFE_HP = 12
        val WEAK = listOf("zombie", "spider", "husk")
        const val STALL_NANOS = 6_000_000_000L
        const val IGNORE_NANOS = 30_000_000_000L
        const val GRACE_NANOS = 900_000_000L
        val RANGED = listOf("skeleton", "stray", "pillager", "witch", "bogged", "drowned_trident")
        val FLYING = listOf("phantom", "vex", "blaze", "ghast")
    }
}
