package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.world.state.LinkState
import ch.zizka.luanti.avatar.skills.Progress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Fast reactions that must not wait for the model's next turn: fight a melee mob that is already on top of the
 * avatar and respawn after death. They only act while no tool call holds the body, and they leave a log that
 * `status` shows, so the caller learns what happened while it was thinking.
 */
class Reflexes(private val live: Live, private val scope: CoroutineScope) {
    private val log = LoggerFactory.getLogger(Reflexes::class.java)
    private val events = ConcurrentLinkedDeque<String>()
    private var job: Job? = null
    val policy: CombatPolicy = CombatPolicy(live, ::note)
    @Volatile var fightMinHp = FIGHT_MIN_HP
    @Volatile var engageDistance = ENGAGE_DISTANCE

    fun recent(): List<String> = events.toList()

    fun clear() = events.clear()

    private fun note(text: String) {
        events.addLast("t=${(System.currentTimeMillis() - live.connectedAtMillis) / 1000}s $text")
        while (events.size > MAX_EVENTS) events.pollFirst()
    }

    fun start() {
        job = scope.launch {
            var deadSince = 0L
            while (isActive) {
                try {
                    delay(300)
                    val data = live.data
                    if (data.avatar.link == LinkState.DEAD || data.avatar.hp <= 0) {
                        if (deadSince == 0L) deadSince = System.nanoTime()
                        if (System.nanoTime() - deadSince > RESPAWN_AFTER_NANOS) {
                            note("died; respawning automatically")
                            live.session.respawn()
                            deadSince = 0L
                            delay(1500)
                        }
                        continue
                    }
                    deadSince = 0L
                    unbury()
                    surface()
                    leaveBush()
                    if (policy.tick()) continue
                    if (applyPolicy()) continue
                    if (policy.setting.kind != CombatPolicy.Kind.DEFAULT) continue
                    if (data.avatar.hp <= fightMinHp) continue
                    val me = live.body.state.position
                    val threat = live.session.entities.all()
                        .filter { !it.isPlayer && !it.isItem && live.profile.isHostile(it) && !ranged(it.name) && live.dist(it.position, me) <= engageDistance }
                        .minByOrNull { live.dist(it.position, me) } ?: continue
                    val nearby = live.session.entities.all().count { !it.isPlayer && !it.isItem && live.profile.isHostile(it) && live.dist(it.position, me) <= 9.0 }
                    if (live.combat.bestWeaponScore() < ARMED_SCORE || nearby >= 3) {
                        // Hit and run: a lone melee mob right beside an unarmed avatar gets a few punches first, then the avatar backs off.
                        if (nearby < 3 && live.data.avatar.hp > fightMinHp + 3 && live.dist(threat.position, me) <= HIT_AND_RUN_DISTANCE) {
                            val h = live.combat.attack(threat.id, null, 3, 4.0, fightMinHp + 3, Progress.NONE)
                            if (h.reason != ch.zizka.luanti.avatar.skills.FailureReason.BUSY) note("hit and run: punched ${threat.name} ${h.data["hits"]} times, hp ${live.data.avatar.hp}")
                        }
                        val f = live.combat.flee(threat, 5.0)
                        if (f.ok) note("fled from ${threat.name} (${nearby} hostile nearby, weapon score ${live.combat.bestWeaponScore()}); now ${f.data["distance"]} nodes away")
                        continue
                    }
                    val r = live.combat.attack(threat.id, null, 12, 8.0, fightMinHp, Progress.NONE)
                    if (r.reason != ch.zizka.luanti.avatar.skills.FailureReason.BUSY) {
                        note("fought ${threat.name}: ${r.data["hits"]} punches, hp ${live.data.avatar.hp}, gone=${r.data["target_gone"]}")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.warn("reflex loop error", e)
                    delay(1000)
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    /** A standing order from the `entities` tool: for a while, answer close hostile mobs with these strategies instead of the default reflex. */
    class Policy(val strategies: List<String>, val triggerDistance: Double, val untilNanos: Long, val lowHpBelow: Int = 0, val lowHpStrategies: List<String> = emptyList())

    @Volatile
    private var watchOrder: Policy? = null
    private var lastPolicyRun = 0L

    /** Arms the standing order for [seconds]; it replaces the default melee reflex while it lasts. */
    fun watch(strategies: List<String>, triggerDistance: Double, seconds: Double) {
        watchOrder = Policy(strategies, triggerDistance, System.nanoTime() + (seconds * 1e9).toLong())
        note("watching for hostile mobs within $triggerDistance nodes for ${seconds.toInt()} s, strategies ${strategies.joinToString()}")
    }

    /** Runs the standing order if it is armed and a mob is close; true when it acted, so the default reflex is skipped this round. */
    private suspend fun applyPolicy(): Boolean {
        val p = watchOrder ?: return false
        val now = System.nanoTime()
        if (now > p.untilNanos) {
            watchOrder = null
            note("watch ended")
            return false
        }
        if (now - lastPolicyRun < POLICY_PAUSE_NANOS || live.threatResponse.threats(p.triggerDistance).isEmpty()) return false
        lastPolicyRun = now
        val low = p.lowHpStrategies.isNotEmpty() && live.data.avatar.hp <= p.lowHpBelow
        val r = live.threatResponse.react(if (low) p.lowHpStrategies else p.strategies, p.triggerDistance)
        note(if (r.ok) "watch: ${r.data["strategy"]} against ${r.data["mobs"]}: ${r.data["result"]}" else "watch: nothing worked: ${r.detail}")
        return true
    }

    /** True when the avatar's head or feet node is solid: it is buried (typically after respawning inside rock) and suffocating. */
    fun buried(): Boolean {
        val f = live.feetCell()
        fun solid(p: ch.zizka.luanti.avatar.world.geometry.NodePos) =
            live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { it.walkable && !it.isLiquid && it.diggable } == true
        return solid(f.offset(0, 1, 0)) || solid(f)
    }

    private fun headInWater(): Boolean {
        val head = live.feetCell().offset(0, 1, 0)
        return live.session.map.node(head)?.let { live.data.nodes[it.content] }?.isLiquid == true
    }

    /**
     * Head under water and the breath running out: take the body (from any running action) and hold jump until the head is out of the water,
     * so a flooded pit does not drown the avatar while the model thinks. Gives up after 8 seconds.
     */
    private suspend fun surface() {
        if (live.data.avatar.breath > SURFACE_BREATH || !headInWater()) return
        val lease = live.body.acquire("surface", preempt = true) ?: return
        val startY = live.feetCell().y
        val end = System.nanoTime() + 8_000_000_000L
        try {
            while (System.nanoTime() < end && live.data.avatar.hp > 0 && headInWater()) {
                lease.input = ch.zizka.luanti.avatar.control.InputState(jump = true)
                delay(100)
            }
        } finally {
            lease.release("surfaced")
        }
        note("head under water with breath ${live.data.avatar.breath}: swam up from y=$startY to ${live.feetCell().y}")
    }

    private fun isBush(p: ch.zizka.luanti.avatar.world.geometry.NodePos) =
        live.session.map.node(p)?.let { live.data.nodes[it.content] }?.name?.contains("sweet_berry_bush") == true

    private var lastBush = 0L

    /** Standing in a sweet berry bush (it pricks every tick, and respawning into one can kill in a loop): strike it down, else walk out of it. */
    private suspend fun leaveBush() {
        val f = live.feetCell()
        if (System.nanoTime() - lastBush < 1_000_000_000L || !(isBush(f) || isBush(f.offset(0, 1, 0)))) return
        lastBush = System.nanoTime()
        var struck = 0
        for (c in listOf(f, f.offset(0, 1, 0))) if (isBush(c) && live.interaction.dig(c, 6.0, null, false).ok) struck++
        if (struck > 0 && !isBush(live.feetCell())) { note("stood in a sweet berry bush; struck $struck bush node(s) down"); return }
        // Digging refused (protected land): walk to the nearest free cell around.
        fun free(p: ch.zizka.luanti.avatar.world.geometry.NodePos): Boolean {
            val d = live.session.map.node(p)?.let { live.data.nodes[it.content] } ?: return false
            val below = live.session.map.node(p.offset(0, -1, 0))?.let { live.data.nodes[it.content] }
            return !d.walkable && !d.isLiquid && !isBush(p) && !isBush(p.offset(0, 1, 0)) && live.session.map.node(p.offset(0, 1, 0))?.let { live.data.nodes[it.content]?.walkable } != true && below?.walkable == true
        }
        val target = (1..3).firstNotNullOfOrNull { r ->
            (-r..r).flatMap { dx -> (-r..r).flatMap { dz -> (-1..1).map { dy -> f.offset(dx, dy, dz) } } }
                .filter { free(it) }.minByOrNull { (it.x - f.x) * (it.x - f.x) + (it.z - f.z) * (it.z - f.z) + Math.abs(it.y - f.y) }
        }
        if (target == null) { note("stood in a sweet berry bush and found no free cell nearby"); return }
        val lease = live.body.acquire("leave_bush", preempt = true) ?: return
        try {
            val end = System.nanoTime() + 4_000_000_000L
            while (System.nanoTime() < end && live.data.avatar.hp > 0 && (isBush(live.feetCell()) || isBush(live.feetCell().offset(0, 1, 0)))) {
                val me = live.body.state.position
                live.body.face(Math.toDegrees(Math.atan2(-(target.x - me.x), target.z - me.z)), 0.0)
                lease.input = ch.zizka.luanti.avatar.control.InputState(moving = true, jump = target.y > live.feetCell().y)
                delay(100)
            }
        } finally {
            lease.release("left the bush")
        }
        note("stood in a sweet berry bush; walked out towards ${target.x},${target.y},${target.z}")
    }

    private var lastUnbury = 0L

    /** Digs out the avatar's own head and feet nodes, so a buried avatar can breathe and the caller can then plan a way up. */
    private suspend fun unbury() {
        if (System.nanoTime() - lastUnbury < 1_500_000_000L || !buried()) return
        lastUnbury = System.nanoTime()
        val f = live.feetCell()
        var dug = 0
        for (c in listOf(f.offset(0, 1, 0), f)) {
            val d = live.session.map.node(c)?.let { live.data.nodes[it.content] }
            if (d != null && d.walkable && !d.isLiquid && d.diggable && live.interaction.dig(c, 10.0, null, false).ok) dug++
        }
        if (dug > 0) note("was buried in rock; dug out $dug nodes around the head and feet")
    }

    private fun ranged(name: String) = RANGED.any { name.contains(it) }

    companion object {
        const val MAX_EVENTS = 20
        const val SURFACE_BREATH = 6
        const val ENGAGE_DISTANCE = 4.5
        const val FIGHT_MIN_HP = 7
        const val HIT_AND_RUN_DISTANCE = 2.6
        const val ARMED_SCORE = 4.0
        const val RESPAWN_AFTER_NANOS = 2_000_000_000L
        const val POLICY_PAUSE_NANOS = 4_000_000_000L
        val RANGED = listOf("skeleton", "stray", "blaze", "ghast", "creeper", "witch", "pillager", "ender")
    }
}
