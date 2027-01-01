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
                    if (applyPolicy()) continue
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
    private var policy: Policy? = null
    private var lastPolicyRun = 0L

    /** Arms the standing order for [seconds]; it replaces the default melee reflex while it lasts. */
    fun watch(strategies: List<String>, triggerDistance: Double, seconds: Double) {
        policy = Policy(strategies, triggerDistance, System.nanoTime() + (seconds * 1e9).toLong())
        note("watching for hostile mobs within $triggerDistance nodes for ${seconds.toInt()} s, strategies ${strategies.joinToString()}")
    }

    /**
     * A standing order for the whole session (until cleared): [strategies] against hostile mobs within [trigger], and [lowHpStrategies] instead once
     * the health is at or below [lowHpBelow]. [minHp] and [engage] tune the default melee reflex that runs when no order applies.
     */
    fun standing(strategies: List<String>?, trigger: Double, lowHpBelow: Int, lowHpStrategies: List<String>, minHp: Int?, engage: Double?) {
        minHp?.let { fightMinHp = it }
        engage?.let { engageDistance = it }
        if (strategies != null) {
            policy = Policy(strategies, trigger, Long.MAX_VALUE, lowHpBelow, lowHpStrategies)
            note("standing order: ${strategies.joinToString()} within $trigger nodes; at hp <= $lowHpBelow: ${lowHpStrategies.joinToString().ifEmpty { "same" }}")
        }
    }

    fun clearStanding() {
        policy = null
        fightMinHp = FIGHT_MIN_HP
        engageDistance = ENGAGE_DISTANCE
        note("standing order cleared; defaults restored")
    }

    fun describe(): Map<String, Any?> = mapOf(
        "strategies" to policy?.strategies,
        "trigger_distance" to policy?.triggerDistance,
        "low_hp_below" to policy?.lowHpBelow,
        "low_hp_strategies" to policy?.lowHpStrategies,
        "min_hp" to fightMinHp,
        "engage_distance" to engageDistance,
    )

    /** Runs the standing order if it is armed and a mob is close; true when it acted, so the default reflex is skipped this round. */
    private suspend fun applyPolicy(): Boolean {
        val p = policy ?: return false
        val now = System.nanoTime()
        if (now > p.untilNanos) {
            policy = null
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

    private var lastSurface = 0L

    /** Head under water and the breath running out: swim up (hold jump) for a moment, so a flooded pit does not drown the avatar while the model thinks. */
    private suspend fun surface() {
        val a = live.data.avatar
        if (a.breath > SURFACE_BREATH || System.nanoTime() - lastSurface < 1_200_000_000L) return
        val head = live.feetCell().offset(0, 1, 0)
        val water = live.session.map.node(head)?.let { live.data.nodes[it.content] }?.isLiquid == true
        if (!water) return
        lastSurface = System.nanoTime()
        val r = live.movement.holdKeys(setOf("jump"), 1.0)
        if (r.reason != ch.zizka.luanti.avatar.skills.FailureReason.BUSY) note("head under water with breath ${a.breath}: swam up for a second, now at ${live.feetCell().y}")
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
