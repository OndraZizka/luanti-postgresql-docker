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
                    if (data.avatar.hp <= FIGHT_MIN_HP) continue
                    val me = live.body.state.position
                    val threat = live.session.entities.all()
                        .filter { !it.isPlayer && !it.isItem && live.profile.isHostile(it) && !ranged(it.name) && live.dist(it.position, me) <= ENGAGE_DISTANCE }
                        .minByOrNull { live.dist(it.position, me) } ?: continue
                    val nearby = live.session.entities.all().count { !it.isPlayer && !it.isItem && live.profile.isHostile(it) && live.dist(it.position, me) <= 9.0 }
                    if (live.combat.bestWeaponScore() < ARMED_SCORE || nearby >= 3) {
                        val f = live.combat.flee(threat, 5.0)
                        if (f.ok) note("fled from ${threat.name} (${nearby} hostile nearby, weapon score ${live.combat.bestWeaponScore()}); now ${f.data["distance"]} nodes away")
                        continue
                    }
                    val r = live.combat.attack(threat.id, null, 12, 8.0, FIGHT_MIN_HP, Progress.NONE)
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

    /** True when the avatar's head or feet node is solid: it is buried (typically after respawning inside rock) and suffocating. */
    fun buried(): Boolean {
        val f = live.feetCell()
        fun solid(p: ch.zizka.luanti.avatar.world.geometry.NodePos) =
            live.session.map.node(p)?.let { live.data.nodes[it.content] }?.let { it.walkable && !it.isLiquid && it.diggable } == true
        return solid(f.offset(0, 1, 0)) || solid(f)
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
        const val ENGAGE_DISTANCE = 4.5
        const val FIGHT_MIN_HP = 7
        const val ARMED_SCORE = 4.0
        const val RESPAWN_AFTER_NANOS = 2_000_000_000L
        val RANGED = listOf("skeleton", "stray", "blaze", "ghast", "creeper", "witch", "pillager", "ender")
    }
}
