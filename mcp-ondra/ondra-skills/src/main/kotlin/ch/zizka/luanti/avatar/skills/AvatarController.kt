package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.control.runtime.AvatarBody
import ch.zizka.luanti.avatar.game.GameProfile
import ch.zizka.luanti.avatar.session.AvatarSession
import ch.zizka.luanti.avatar.session.ConnectOutcome
import ch.zizka.luanti.avatar.session.ConnectionConfig
import ch.zizka.luanti.avatar.session.TransportFactory
import ch.zizka.luanti.avatar.session.UdpTransportFactory
import ch.zizka.luanti.avatar.skills.impl.Live
import ch.zizka.luanti.avatar.skills.impl.cell
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.AvatarState
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.slf4j.LoggerFactory

/** Where to connect when a `connect` call names nothing, plus the optional chat greeting. */
data class ConnectionDefaults(
    val host: String = "localhost",
    val port: Int = 30000,
    val username: String = "OndraBot",
    val password: String = "",
    /** Chat line sent after joining; `%s` placeholders are not used, `{username}` and `{position}` are replaced. Empty disables it. */
    val greeting: String = "Hi! I'm {username}, just connected at {position}. Happy to chat!",
    /** Fast automatic reactions (fight adjacent melee mobs, respawn) while no tool call is running. */
    val reflexes: Boolean = true,
)

/**
 * The real avatar: owns the connection, and delegates each family of operations to a focused class.
 * Not-yet-built operations answer NOT_IMPLEMENTED so a front-end can list them honestly.
 */
class AvatarController(
    private val defaults: ConnectionDefaults,
    private val profileFactory: () -> GameProfile,
    private val scope: CoroutineScope,
    private val transportFactory: TransportFactory = UdpTransportFactory,
) : AvatarApi {
    private val log = LoggerFactory.getLogger(AvatarController::class.java)

    @Volatile
    private var live: Live? = null
    private val chatReadSeq = longArrayOf(0)
    private val connectLock = kotlinx.coroutines.sync.Mutex()

    private fun off(why: String = "not connected to a Luanti server; call connect first") = Outcome.fail(FailureReason.NOT_CONNECTED, why)

    private inline fun <T> withLive(block: (Live) -> T, otherwise: () -> T): T = live?.let(block) ?: otherwise()

    private fun notYet(what: String) = Outcome.fail(FailureReason.NOT_IMPLEMENTED, "$what is not implemented yet")

    // ---- lifecycle ------------------------------------------------------------------------------------------
    override suspend fun connect(request: ConnectRequest): Outcome = connectLock.withLock {
        val wantedUser = request.username ?: defaults.username
        val wantedHost = request.host ?: defaults.host
        val wantedPort = request.port ?: defaults.port
        live?.let { l ->
            val c = l.session.config
            if (l.session.isInGame && c.host == wantedHost && c.port == wantedPort && c.playerName == wantedUser) return@withLock connectedOutcome(l, greeted = false)
            disconnectLocked()
        }
        val config = try {
            ConnectionConfig(wantedHost, wantedPort, wantedUser, request.password ?: defaults.password)
        } catch (e: IllegalArgumentException) {
            return@withLock Outcome.fail(FailureReason.INVALID_ARGUMENT, e.message ?: "bad connection settings")
        }
        var session = AvatarSession(config, scope, transportFactory)
        var result = session.connect()
        // A crashed or killed earlier client leaves its session on the server until it times out (about 30 s).
        var retries = 0
        while (result is ConnectOutcome.Denied && result.code == "ALREADY_CONNECTED" && retries++ < 6) {
            delay(7_000)
            session = AvatarSession(config, scope, transportFactory)
            result = session.connect()
        }
        when (val outcome = result) {
            is ConnectOutcome.Denied -> return@withLock Outcome.fail(
                FailureReason.NOT_ALLOWED,
                "the server refused the login: ${outcome.code} ${outcome.reason}".trim() + if (outcome.code == "ALREADY_CONNECTED") " (a previous session of this name may still be timing out; retry in ~30 s)" else "",
                mapOf("connected" to false, "code" to outcome.code),
            )
            is ConnectOutcome.Failed -> return@withLock Outcome.fail(FailureReason.TIMEOUT, "could not join: ${outcome.detail}", mapOf("connected" to false))
            ConnectOutcome.Joined -> {}
        }
        val profile = profileFactory()
        val body = AvatarBody(session, scope, ch.zizka.luanti.avatar.control.runtime.MapWorldView(session.map) { session.data.value.nodes })
        body.start()
        val l = Live(session, body, profile, scope)
        live = l
        if (defaults.reflexes) l.reflexes.start()
        chatReadSeq[0] = session.chat.lastSeq()
        waitForMap(l, request.waitForMap)
        var greeted = false
        if (defaults.greeting.isNotBlank() && request.host == null) {
            val text = defaults.greeting.replace("{username}", config.playerName).replace("{position}", cell(l.feetCell()).let { "(${it[0]}, ${it[1]}, ${it[2]})" })
            session.send(ch.zizka.luanti.avatar.protocol.command.SendChat(text))
            greeted = true
        }
        connectedOutcome(l, greeted)
    }

    private suspend fun waitForMap(l: Live, seconds: Double) {
        val deadline = System.nanoTime() + (seconds * 1e9).toLong()
        var last = -1
        var stableSince = System.nanoTime()
        while (System.nanoTime() < deadline) {
            val n = l.session.map.blockCount
            if (n != last) { last = n; stableSince = System.nanoTime() }
            if (n >= ENOUGH_BLOCKS || (n > 0 && System.nanoTime() - stableSince > 2_000_000_000L)) return
            delay(100)
        }
    }

    private fun connectedOutcome(l: Live, greeted: Boolean) = Outcome.done(
        mapOf(
            "connected" to true,
            "username" to l.session.config.playerName,
            "position" to cell(l.feetCell()),
            "hp" to l.data.avatar.hp,
            "blocks_loaded" to l.session.map.blockCount,
            "privileges" to l.data.privileges.sorted(),
            "greeting_sent" to greeted,
            "registered_new_account" to l.session.registeredNewAccount,
            "link" to l.data.avatar.link.name,
            "server" to "${l.session.config.host}:${l.session.config.port}",
            "game" to l.profile.id,
            "nearest_beds" to nearestBeds(l),
            *promptEntry(),
            "bed_hint" to "call set_respawn NOW (first action): it walks to the nearest bed and clicks it to set your respawn point; without one the server respawns you at random, often in a hole",
        ),
    )

    /** The run\'s prompt (rules, server notes, plan) when the launcher provides a file: repeated on every connect so it is fresh in the context. */
    private fun promptEntry(): Array<Pair<String, Any?>> {
        val path = System.getenv("ONDRA_PROMPT_FILE")?.takeIf { it.isNotBlank() } ?: return emptyArray()
        val text = runCatching { java.nio.file.Files.readString(java.nio.file.Path.of(path)) }.getOrNull() ?: return emptyArray()
        return arrayOf("instructions" to text)
    }

    /** The three nearest beds in the loaded map (the bottom half of each), nearest first, so a new avatar can set its respawn point at once. */
    private fun nearestBeds(l: Live): List<Map<String, Any?>> {
        val ids = l.observation.idsFor("group:bed")
        if (ids.isEmpty()) return emptyList()
        val me = l.feetCell()
        return l.session.map.find(ids, me, 96, 60).positions
            .filter { l.nodeName(it)?.endsWith("_bottom") ?: true }
            .map { it to Math.sqrt(((it.x - me.x) * (it.x - me.x) + (it.y - me.y) * (it.y - me.y) + (it.z - me.z) * (it.z - me.z)).toDouble()) }
            .sortedBy { it.second }.take(3)
            .map { (p, d) -> mapOf("at" to cell(p), "distance" to Math.round(d), "node" to l.nodeName(p)) }
    }

    override suspend fun disconnect(): Outcome = connectLock.withLock {
        disconnectLocked()
        Outcome.done(mapOf("connected" to false))
    }

    private fun disconnectLocked() {
        live?.let {
            System.err.println("[ondra] " + it.session.traffic.line())
            it.reflexes.stop()
            it.body.stop()
            it.session.close()
        }
        live = null
    }

    // ---- observation ----------------------------------------------------------------------------------------
    override fun state(): AvatarState {
        val l = live ?: return AvatarState()
        // The session only learns the position from server teleports; the body is the live truth.
        val p = l.body.state.position
        return l.data.avatar.copy(position = Vec3d(p.x, p.y + 0.05, p.z))
    }

    override val events: Flow<AvatarEvent> get() = live?.session?.events ?: emptyFlow()

    override fun status() = withLive({ it.observation.status() }, { off() })

    override fun inventory() = withLive({ it.observation.inventory() }, { off() })

    override fun entities(radius: Double) = withLive({ it.observation.entities(radius) }, { off() })

    override suspend fun reactToThreats(strategies: List<String>, triggerDistance: Double, watchSeconds: Double): Outcome {
        val l = live ?: return off()
        val watching = watchSeconds > 0 && defaults.reflexes
        if (watching) l.reflexes.watch(strategies, triggerDistance, watchSeconds)
        val result = l.threatResponse.react(strategies, triggerDistance)
        return result.copy(data = result.data + ("watching" to watching))
    }

    override fun combatPolicy(policy: String?, distance: Double?, retreatHp: Int?): Outcome {
        val l = live ?: return off()
        if (!defaults.reflexes) return Outcome.fail(FailureReason.NOT_IMPLEMENTED, "reflexes are disabled in this session")
        if (policy != null) {
            val kind = runCatching { ch.zizka.luanti.avatar.skills.impl.CombatPolicy.Kind.valueOf(policy.trim().uppercase().replace('-', '_').replace(' ', '_')) }.getOrNull()
                ?: return Outcome.fail(FailureReason.INVALID_ARGUMENT, "unknown policy '$policy'; use ${ch.zizka.luanti.avatar.skills.impl.CombatPolicy.Kind.values().joinToString()}")
            l.reflexes.policy.set(kind, distance, retreatHp)
        }
        return Outcome.done(l.reflexes.policy.describe() + mapOf("reflex_log" to l.reflexes.recent().takeLast(6)))
    }

    override fun areaHeightmap(diameter: Int) = withLive({ it.observation.areaHeightmap(diameter) }, { off() })
    override fun cubeBitmap(diameter: Int) = withLive({ it.observation.cubeBitmap(diameter) }, { off() })
    override fun nodeAt(pos: NodePos) = withLive({ it.observation.nodeAt(pos) }, { off() })

    override fun findBlocks(name: String, radius: Int, limit: Int) = withLive({ it.observation.findBlocks(name, radius, limit) }, { off() })

    override fun map(y: Int?, radius: Int, view: MapView) = withLive({ it.observation.map(y, radius, view) }, { off() })

    override fun lookAround(radius: Int) = withLive({ it.observation.lookAround(radius) }, { off() })

    override fun pathCheck(target: NodePos) = withLive({ it.movement.pathCheck(target) }, { off() })

    override fun recipes(output: String?, ingredient: String?, craftableOnly: Boolean) = withLive({ it.items.recipes(output, ingredient, craftableOnly) }, { off() })

    override fun describe(item: String) = withLive({ it.items.describe(item) }, { off() })

    override fun covers(needs: List<Map<String, Int>>) = withLive({ it.items.covers(needs) }, { off() })

    override fun chatRead() = withLive({ it.observation.chatRead(chatReadSeq) }, { off() })

    // ---- chat and waiting -----------------------------------------------------------------------------------
    override suspend fun chat(message: String): Outcome {
        val l = live ?: return off()
        l.session.send(ch.zizka.luanti.avatar.protocol.command.SendChat(message))
        return Outcome.done(mapOf("sent" to true))
    }

    override suspend fun wait(seconds: Double): Outcome = live?.let { it.movement.wait(seconds) } ?: off()

    // ---- movement -------------------------------------------------------------------------------------------
    override suspend fun goto(target: NodePos, tolerance: Double, timeoutSeconds: Double, preempt: Boolean, progress: Progress, digThrough: Boolean) =
        live?.let { it.movement.goto(target, tolerance, timeoutSeconds, preempt, progress, digThrough) } ?: off()

    override suspend fun lookAt(target: NodePos?, entityId: Int?) = live?.let { it.movement.lookAt(target, entityId) } ?: off()

    override suspend fun look(yawDegrees: Double, pitchDegrees: Double) = live?.let { it.movement.look(yawDegrees, pitchDegrees) } ?: off()

    override suspend fun holdKeys(keys: Set<String>, seconds: Double) = live?.let { it.movement.holdKeys(keys, seconds) } ?: off()

    override suspend fun stop() = live?.let { it.movement.stop() } ?: off()

    // ---- the rest: filled in by later steps -----------------------------------------------------------------
    override suspend fun dig(pos: NodePos, timeoutSeconds: Double, tool: String?, collect: Boolean, progress: Progress) =
        live?.interaction?.dig(pos, timeoutSeconds, tool, collect) ?: off()
    override suspend fun digBatch(positions: List<NodePos>, timeoutSeconds: Double, progress: Progress) =
        live?.batches?.digBatch(positions, timeoutSeconds, progress) ?: off()
    override suspend fun place(pos: NodePos, item: String?, against: NodePos?, sneak: Boolean, facingYaw: Double?) =
        live?.interaction?.place(pos, item, against, sneak, facingYaw) ?: off()
    override suspend fun placeBatch(positions: List<NodePos>, item: String?, progress: Progress) =
        live?.batches?.placeBatch(positions, item, progress) ?: off()
    override suspend fun setRespawn() = live?.interaction?.setRespawn() ?: off()
    override suspend fun interact(pos: NodePos, sneak: Boolean, item: String?) = live?.interaction?.interact(pos, sneak, item) ?: off()
    override suspend fun mineToDepth(targetY: Int, timeoutSeconds: Double, progress: Progress) = live?.combat?.mineToDepth(targetY, timeoutSeconds, progress) ?: off()
    override suspend fun respawn(): Outcome {
        val l = live ?: return off()
        if (l.data.avatar.link != LinkState.DEAD && l.data.avatar.hp > 0) return Outcome.fail(FailureReason.NO_EFFECT, "the avatar is alive; nothing to respawn from")
        val deathAt = cell(l.feetCell())
        l.session.respawn()
        val end = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < end) {
            delay(100)
            if (l.data.avatar.link == LinkState.IN_GAME && l.data.avatar.hp > 0) {
                return Outcome.done(mapOf("respawned" to true, "position" to cell(l.feetCell()), "death_position" to deathAt, "hp" to l.data.avatar.hp))
            }
        }
        return Outcome.fail(FailureReason.TIMEOUT, "the server did not respawn the avatar within 10 s")
    }
    override suspend fun selectSlot(slot: Int): Outcome {
        val l = live ?: return off()
        if (slot !in 0 until l.hotbarSize) return Outcome.fail(FailureReason.INVALID_ARGUMENT, "slot must be 0 to ${l.hotbarSize - 1}")
        l.session.selectSlot(slot)
        return Outcome.done(mapOf("selected" to slot, "item" to l.inventory.stack("main", slot)?.toString()))
    }
    override fun scanRegion(from: NodePos, to: NodePos, ignore: List<String>) = live?.observation?.scanRegion(from, to, ignore) ?: off()
    override fun readSigns(radius: Int) = live?.observation?.readSigns(radius) ?: off()
    override suspend fun fillRegion(from: NodePos, to: NodePos, mode: String, item: String?, timeoutSeconds: Double, progress: Progress) =
        live?.regions?.fill(from, to, mode, item, timeoutSeconds, progress) ?: off()
    override suspend fun chopTree(radius: Int, timeoutSeconds: Double, progress: Progress) =
        live?.trees?.chop(radius, timeoutSeconds, progress) ?: off()
    override suspend fun column(height: Int, item: String?, progress: Progress) =
        live?.columns?.build(height, item, progress) ?: off()
    override suspend fun digForward(direction: String, length: Int, torchEvery: Int, timeoutSeconds: Double, progress: Progress) =
        live?.tunnels?.digForward(direction, length, torchEvery, timeoutSeconds, progress) ?: off()
    override suspend fun digRegion(from: NodePos, to: NodePos, mode: String, timeoutSeconds: Double, progress: Progress) =
        live?.regions?.dig(from, to, mode, timeoutSeconds, progress) ?: off()
    override fun findFlatPatch(width: Int, depth: Int, height: Int, radius: Int, centre: NodePos?, limit: Int, maxCost: Int?, levelY: Int?) =
        live?.regions?.findFlatPatch(width, depth, height, radius, centre, limit, maxCost, levelY) ?: off()
    override suspend fun moveItem(from: SlotRef, to: SlotRef, count: Int?, container: ContainerRef?) = live?.items?.moveItem(from, to, count, container) ?: off()
    override suspend fun craft(item: String, times: Int) = live?.items?.craft(item, times, Progress.NONE) ?: off()
    override suspend fun openCraftingTable(pos: NodePos) = live?.items?.openCraftingTable(pos) ?: off()
    override suspend fun smelt(pos: NodePos, item: String, fuel: String, count: Int, timeoutSeconds: Double, progress: Progress) = live?.items?.smelt(pos, item, fuel, count, timeoutSeconds, progress) ?: off()
    override suspend fun equipArmor(item: String?, unequip: Boolean) = live?.items?.equipArmor(item, unequip) ?: off()
    override suspend fun eat(item: String?) = live?.items?.eat(item) ?: off()
    override suspend fun useItem(item: String?, mode: String, seconds: Double, target: NodePos?, entityId: Int?) = live?.items?.useItem(item, mode, seconds, target, entityId) ?: off()
    override suspend fun drop(item: String, count: Int?, all: Boolean) = live?.items?.drop(item, count, all) ?: off()
    override suspend fun give(player: String, item: String, count: Int?, timeoutSeconds: Double, progress: Progress) = live?.items?.give(player, item, count, timeoutSeconds, progress) ?: off()
    override suspend fun container(pos: NodePos, action: String, item: String?, count: Int?) = live?.items?.container(pos, action, item, count) ?: off()
    override suspend fun containers(positions: List<NodePos>?, radius: Double, action: String) = live?.items?.containers(positions, radius, action) ?: off()
    override suspend fun recoverItems(timeoutSeconds: Double, progress: Progress) = live?.items?.recoverItems(timeoutSeconds, progress) ?: off()
    override suspend fun useEntity(entityId: Int?, name: String?, item: String?) = live?.combat?.useEntity(entityId, name, item) ?: off()
    override suspend fun attack(entityId: Int?, name: String?, hits: Int, timeoutSeconds: Double, retreatHp: Int, progress: Progress) = live?.combat?.attack(entityId, name, hits, timeoutSeconds, retreatHp, progress) ?: off()
    override suspend fun shoot(entityId: Int?, target: NodePos?, weapon: String?, charge: Double) = live?.combat?.shoot(entityId, target, weapon, charge) ?: off()
    override suspend fun defendWith(strategies: List<String>, radius: Double, timeoutSeconds: Double, progress: Progress) = live?.combat?.defendWith(strategies, radius, timeoutSeconds, progress) ?: off()
    override suspend fun defend(radius: Double, timeoutSeconds: Double, progress: Progress) = live?.combat?.defend(radius, timeoutSeconds, progress) ?: off()

    private companion object {
        const val ENOUGH_BLOCKS = 150
    }
}

private suspend inline fun <T> kotlinx.coroutines.sync.Mutex.withLock(block: () -> T): T {
    lock()
    try {
        return block()
    } finally {
        unlock()
    }
}
