package ch.zizka.luanti.avatar.session

import ch.zizka.luanti.avatar.protocol.Versions
import ch.zizka.luanti.avatar.protocol.auth.Srp
import ch.zizka.luanti.avatar.protocol.command.AccessDenied
import ch.zizka.luanti.avatar.protocol.command.AuthAccept
import ch.zizka.luanti.avatar.protocol.command.AuthMechanism
import ch.zizka.luanti.avatar.protocol.command.BlockDataRaw
import ch.zizka.luanti.avatar.protocol.command.Breath
import ch.zizka.luanti.avatar.protocol.command.ChatMessage
import ch.zizka.luanti.avatar.protocol.command.ClientInit
import ch.zizka.luanti.avatar.protocol.command.ClientReady
import ch.zizka.luanti.avatar.protocol.command.DeathScreenLegacy
import ch.zizka.luanti.avatar.protocol.command.DetachedInventory
import ch.zizka.luanti.avatar.protocol.command.FirstSrp
import ch.zizka.luanti.avatar.protocol.command.GotBlocks
import ch.zizka.luanti.avatar.protocol.command.Hp
import ch.zizka.luanti.avatar.protocol.command.HudAdd
import ch.zizka.luanti.avatar.protocol.command.HudChange
import ch.zizka.luanti.avatar.protocol.command.HudParam
import ch.zizka.luanti.avatar.protocol.command.HudRemove
import ch.zizka.luanti.avatar.protocol.command.Init2
import ch.zizka.luanti.avatar.protocol.command.InventoryFields
import ch.zizka.luanti.avatar.protocol.command.InventoryUpdate
import ch.zizka.luanti.avatar.protocol.command.MovePlayer
import ch.zizka.luanti.avatar.protocol.command.MovePlayerRel
import ch.zizka.luanti.avatar.protocol.command.MovementParams
import ch.zizka.luanti.avatar.protocol.command.NodeChange
import ch.zizka.luanti.avatar.protocol.command.NodeMetaChanged
import ch.zizka.luanti.avatar.protocol.command.ItemDefsReceived
import ch.zizka.luanti.avatar.protocol.command.NodeDefsReceived
import ch.zizka.luanti.avatar.protocol.command.ObjectMessages
import ch.zizka.luanti.avatar.protocol.command.ObjectsAddRemove
import ch.zizka.luanti.avatar.protocol.command.PlayerList
import ch.zizka.luanti.avatar.protocol.command.PlayerPos
import ch.zizka.luanti.avatar.protocol.command.PlayerPose
import ch.zizka.luanti.avatar.protocol.command.PlayerSpeed
import ch.zizka.luanti.avatar.protocol.command.Privileges
import ch.zizka.luanti.avatar.protocol.command.ServerHello
import ch.zizka.luanti.avatar.protocol.command.ShowFormspec
import ch.zizka.luanti.avatar.protocol.command.SrpBytesA
import ch.zizka.luanti.avatar.protocol.command.SrpBytesM
import ch.zizka.luanti.avatar.protocol.command.SrpSaltAndB
import ch.zizka.luanti.avatar.protocol.command.TimeOfDay
import ch.zizka.luanti.avatar.protocol.command.ToClient
import ch.zizka.luanti.avatar.protocol.command.ToClientCommand
import ch.zizka.luanti.avatar.protocol.command.ToClientDecoder
import ch.zizka.luanti.avatar.protocol.command.ToServerCommand
import ch.zizka.luanti.avatar.protocol.command.encode
import ch.zizka.luanti.avatar.protocol.command.route
import ch.zizka.luanti.avatar.protocol.defs.InventoryData
import ch.zizka.luanti.avatar.protocol.defs.ItemDefParser
import ch.zizka.luanti.avatar.protocol.defs.NodeDefParser
import ch.zizka.luanti.avatar.protocol.map.BlockDataDecoder
import ch.zizka.luanti.avatar.protocol.objects.ObjectMessage
import ch.zizka.luanti.avatar.protocol.map.DecodedBlock
import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.transport.MtpTransport
import ch.zizka.luanti.avatar.transport.Transport
import ch.zizka.luanti.avatar.transport.UdpLink
import ch.zizka.luanti.avatar.world.geometry.BlockPos
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.map.MapBlock
import ch.zizka.luanti.avatar.world.map.MapNode
import ch.zizka.luanti.avatar.world.entities.EntityTable
import ch.zizka.luanti.avatar.world.map.MapStore
import ch.zizka.luanti.avatar.world.nodes.NodeTable
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import java.nio.ByteBuffer

/** How a connection attempt ended. */
sealed interface ConnectOutcome {
    data object Joined : ConnectOutcome

    data class Denied(val code: String, val reason: String, val reconnect: Boolean) : ConnectOutcome

    data class Failed(val detail: String) : ConnectOutcome
}

fun interface TransportFactory {
    fun open(config: ConnectionConfig): Transport
}

/** Real UDP. */
val UdpTransportFactory = TransportFactory { c ->
    MtpTransport(UdpLink(c.host, c.port)).also { it.connect() }
}

/**
 * One login: handshake, definition loading and the packet reducers that keep [data], [map] and [chat] current.
 * Everything inbound is processed by a single coroutine, so state needs no locks; readers get immutable snapshots.
 */
class AvatarSession(
    val config: ConnectionConfig,
    private val scope: CoroutineScope,
    private val transportFactory: TransportFactory = UdpTransportFactory,
) {
    private val log = LoggerFactory.getLogger(AvatarSession::class.java)

    private val dataFlow = MutableStateFlow(SessionData(avatar = ch.zizka.luanti.avatar.world.state.AvatarState(name = config.playerName)))
    val data: StateFlow<SessionData> = dataFlow.asStateFlow()

    private val eventFlow = MutableSharedFlow<AvatarEvent>(extraBufferCapacity = 512, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<AvatarEvent> = eventFlow.asSharedFlow()

    /** Raw server commands after decoding, for tests and recorders. Cold-start friendly: no replay. */
    private val commandFlow = MutableSharedFlow<ToClientCommand>(extraBufferCapacity = 1024, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val commands: SharedFlow<ToClientCommand> = commandFlow.asSharedFlow()

    val map = MapStore()
    val entities = EntityTable()

    /** Metadata (fields and inventories) of the nodes we have seen, by absolute position. */
    val nodeMeta = java.util.concurrent.ConcurrentHashMap<NodePos, ch.zizka.luanti.avatar.protocol.map.NodeMeta>()
    val chat = ChatLog()

    /** HUD elements by server id, as (type, name, text); the areas mod shows the protected area under the player this way. */
    val hud = java.util.concurrent.ConcurrentHashMap<Long, Triple<Int, String, String>>()

    /** Detached inventories by name (creative lists, trade inventories), merged like the player's. */
    @Volatile
    var detached: Map<String, InventoryData> = emptyMap()
        private set

    /** Number of commands per id we did not understand; handy to spot a missing handler. */
    val unhandled = java.util.concurrent.ConcurrentHashMap<Int, Int>()

    private enum class Stage { IDLE, AWAIT_PEER, AWAIT_HELLO, AWAIT_SRP_B, AWAIT_ACCEPT, LOADING, IN_GAME, CLOSED }

    /** True when the last login created the account (the server offered FIRST_SRP instead of SRP). */
    @Volatile var registeredNewAccount = false
        private set

    @Volatile
    private var stage = Stage.IDLE

    private var transport: Transport? = null
    private var reader: Job? = null
    private var srp: Srp.Client? = null
    private var outcome = CompletableDeferred<ConnectOutcome>()
    private var gotNodes = false
    private var gotItems = false
    private var readySent = false
    private var pendingBlocks = ArrayList<V3i>()

    /** Packet counters for both directions; see [Traffic]. */
    val traffic = Traffic()

    /** The pose the position pump sends; the control layer replaces it with its own tick loop's output. */
    @Volatile
    var poseSupplier: () -> PlayerPose? = { standingPose() }

    private var posePump: Job? = null

    val isInGame: Boolean get() = stage == Stage.IN_GAME

    suspend fun connect(timeoutMillis: Long = 30_000): ConnectOutcome {
        check(stage == Stage.IDLE || stage == Stage.CLOSED) { "already connected" }
        resetForNewConnection()
        setLink(LinkState.CONNECTING)
        stage = Stage.AWAIT_PEER
        val t = try {
            transportFactory.open(config)
        } catch (e: Exception) {
            stage = Stage.CLOSED
            setLink(LinkState.OFFLINE)
            return ConnectOutcome.Failed("cannot open socket: ${e.message}")
        }
        transport = t
        reader = scope.launch(CoroutineName("session-reader")) {
            try {
                t.inbound.collect { inbound ->
                    try {
                        onPayload(inbound.payload)
                    } catch (e: WireException) {
                        log.warn("bad packet: {}", e.message)
                    } catch (e: Exception) {
                        log.error("handler failed", e)
                    }
                }
            } finally {
                onClosed()
            }
        }
        scope.launch(CoroutineName("session-init")) {
            val ok = withTimeoutOrNull(10_000) {
                while (!t.ready && !t.closed) delay(20)
                true
            }
            if (ok == null) {
                finish(ConnectOutcome.Failed("no answer from ${config.host}:${config.port}"))
                return@launch
            }
            if (stage == Stage.AWAIT_PEER) {
                stage = Stage.AWAIT_HELLO
                send(ClientInit(config.playerName))
                // INIT is unreliable by engine design; the real client repeats it until HELLO arrives.
                while (stage == Stage.AWAIT_HELLO && !t.closed) {
                    delay(1500)
                    if (stage == Stage.AWAIT_HELLO) send(ClientInit(config.playerName))
                }
            }
        }
        val result = withTimeoutOrNull(timeoutMillis) { outcome.await() }
            ?: ConnectOutcome.Failed("timed out in stage $stage")
        if (result !is ConnectOutcome.Joined) close()
        return result
    }

    private fun resetForNewConnection() {
        outcome = CompletableDeferred()
        registeredNewAccount = false
        gotNodes = false
        gotItems = false
        readySent = false
        srp = null
        pendingBlocks = ArrayList()
        entities.clear()
        nodeMeta.clear()
        hud.clear()
        map.clear()
        unhandled.clear()
        dataFlow.update {
            SessionData(avatar = it.avatar.copy(link = LinkState.CONNECTING, name = config.playerName))
        }
    }

    suspend fun send(command: ToServerCommand) {
        val t = transport ?: return
        if (command is PlayerPos && throttlePose(command.pose)) return
        val route = command.id.route()
        val bytes = command.encode()
        traffic.sent(command.id.name, bytes.size)
        t.send(route.channel, route.reliable, bytes)
    }

    private var lastPoseNanos = 0L
    private var lastPoseKeys = -1
    private var lastPose: PlayerPose? = null

    /**
     * Two loops (this session's pump and the body's tick) both produce poses. Real clients send at most one
     * PLAYERPOS per server-announced interval, plus one at once when the pressed keys change; do the same. An
     * unchanged (standing still) pose is repeated only once per second as a keep-alive.
     */
    private fun throttlePose(pose: PlayerPose): Boolean {
        val now = System.nanoTime()
        val minGap = (dataFlow.value.sendInterval * 0.9e9).toLong()
        val idleKeepAlive = pose == lastPose && now - lastPoseNanos < 1_000_000_000L
        if ((pose.keys == lastPoseKeys && now - lastPoseNanos < minGap) || idleKeepAlive) {
            traffic.sent("PLAYERPOS(throttled)", 0)
            return true
        }
        lastPoseNanos = now
        lastPoseKeys = pose.keys
        lastPose = pose
        return false
    }

    private var lastAckNanos = 0L
    private val blockAcks = java.util.concurrent.ConcurrentLinkedQueue<V3i>()

    /** Sends the queued block acknowledgements as batched GOTBLOCKS packets (up to 255 positions each). */
    private suspend fun flushBlockAcks() {
        lastAckNanos = System.nanoTime()
        while (true) {
            val batch = ArrayList<V3i>()
            while (batch.size < 255) batch += blockAcks.poll() ?: break
            if (batch.isEmpty()) return
            send(GotBlocks(batch))
        }
    }

    private fun setLink(link: LinkState) {
        val before = dataFlow.value.avatar.link
        dataFlow.update { it.copy(avatar = it.avatar.copy(link = link)) }
        if (before != link) eventFlow.tryEmit(AvatarEvent.LinkChanged(link))
    }

    private fun finish(result: ConnectOutcome) {
        outcome.complete(result)
    }

    fun close() {
        stage = Stage.CLOSED
        posePump?.cancel()
        transport?.close()
        reader?.cancel()
    }

    private fun onClosed() {
        posePump?.cancel()
        if (stage != Stage.CLOSED && !outcome.isCompleted) finish(ConnectOutcome.Failed("connection closed in stage $stage"))
        stage = Stage.CLOSED
        setLink(LinkState.OFFLINE)
    }

    // ---- inbound -----------------------------------------------------------------------------------------------

    private suspend fun onPayload(payload: ByteArray) {
        val cmd = ToClientDecoder.decode(payload)
        traffic.received(if (cmd is ToClientCommand.Unhandled) "Unhandled#${cmd.id}" else cmd::class.simpleName ?: "?", payload.size)
        commandFlow.tryEmit(cmd)
        when (cmd) {
            is ServerHello -> onHello(cmd)
            is SrpSaltAndB -> onSrpB(cmd)
            is AuthAccept -> onAccept(cmd)
            is AccessDenied -> {
                val code = cmd.code?.name ?: "CODE_${cmd.rawCode}"
                log.info("access denied: {} {}", code, cmd.reason)
                finish(ConnectOutcome.Denied(code, cmd.reason, cmd.reconnect))
            }
            is NodeDefsReceived -> {
                dataFlow.update { it.copy(nodes = NodeTable(cmd.defs)) }
                gotNodes = true
                maybeReady()
            }
            is ItemDefsReceived -> {
                dataFlow.update { it.copy(items = cmd.defs) }
                gotItems = true
                maybeReady()
            }
            is MovementParams -> dataFlow.update { it.copy(movement = cmd) }
            is TimeOfDay -> dataFlow.update { it.copy(avatar = it.avatar.copy(timeOfDay = cmd.time)) }
            is Hp -> onHp(cmd)
            is Breath -> dataFlow.update { it.copy(avatar = it.avatar.copy(breath = cmd.breath)) }
            is Privileges -> dataFlow.update { it.copy(privileges = cmd.names) }
            is MovePlayer -> onMovePlayer(cmd)
            is MovePlayerRel -> dataFlow.update {
                val p = it.avatar.position
                val d = Vec3d.fromWire(cmd.delta.x, cmd.delta.y, cmd.delta.z)
                it.copy(avatar = it.avatar.copy(position = Vec3d(p.x + d.x, p.y + d.y, p.z + d.z)))
            }
            is PlayerSpeed -> {}
            is InventoryUpdate -> dataFlow.update { it.copy(inventory = InventoryData.parse(cmd.text, it.inventory)) }
            is DetachedInventory -> detached = if (cmd.keep) detached + (cmd.name to InventoryData.parse(cmd.text, detached[cmd.name] ?: InventoryData.EMPTY)) else detached - cmd.name
            is ChatMessage -> {
                val line = chat.add(cmd.type, cmd.sender, cmd.text)
                eventFlow.tryEmit(AvatarEvent.Chat(line.sender, line.text))
            }
            is PlayerList -> dataFlow.update {
                it.copy(players = when (cmd.type) {
                    0 -> cmd.names.toSet()
                    1 -> it.players + cmd.names
                    else -> it.players - cmd.names.toSet()
                })
            }
            is ShowFormspec -> onFormspec(cmd)
            is HudAdd -> hud[cmd.id] = Triple(cmd.type, cmd.name, cmd.text)
            is HudRemove -> hud.remove(cmd.id)
            is HudChange -> hud.computeIfPresent(cmd.id) { _, e ->
                when (cmd.stat) { 1 -> Triple(e.first, cmd.value, e.third); 3, 12 -> Triple(e.first, e.second, cmd.value); else -> e }
            }
            is HudParam -> if (cmd.param == 1 && cmd.value.size >= 4) {
                val size = ByteBuffer.wrap(cmd.value).int
                dataFlow.update { it.copy(hotbarSize = size.coerceIn(1, 32)) }
            }
            DeathScreenLegacy -> onDied()
            is ObjectsAddRemove -> onObjects(cmd)
            is ObjectMessages -> cmd.messages.forEach { (id, m) -> onObjectMessage(id, m) }
            is BlockDataRaw -> onBlock(cmd)
            is NodeChange -> onNodeChange(cmd)
            is NodeMetaChanged -> cmd.metas.forEach { (p, m) -> nodeMeta[NodePos(p.x, p.y, p.z)] = m }
            is ToClientCommand.Unhandled -> unhandled.merge(cmd.id, 1, Int::plus)
            else -> {}
        }
    }

    private suspend fun onHello(hello: ServerHello) {
        if (stage != Stage.AWAIT_HELLO) return
        log.debug("HELLO ser={} proto={} mechs={}", hello.serialization, hello.protocol, hello.authMechanisms)
        if (hello.protocol != Versions.PROTOCOL) {
            finish(ConnectOutcome.Failed("server speaks protocol ${hello.protocol}, this client targets ${Versions.PROTOCOL}"))
            return
        }
        if (hello.offers(AuthMechanism.SRP)) {
            val client = Srp.Client(config.playerName, config.password)
            srp = client
            stage = Stage.AWAIT_SRP_B
            send(SrpBytesA(client.publicABytes))
        } else if (hello.offers(AuthMechanism.FIRST_SRP)) {
            // The account does not exist yet: the login itself registers it with this password.
            registeredNewAccount = true
            val salt = Srp.randomSalt()
            val verifier = Srp.verifier(salt, config.playerName, config.password)
            stage = Stage.AWAIT_ACCEPT
            send(FirstSrp(salt, verifier, config.password.isEmpty()))
        } else {
            finish(ConnectOutcome.Failed("server offers no supported login method (mechanisms ${hello.authMechanisms})"))
        }
    }

    private suspend fun onSrpB(msg: SrpSaltAndB) {
        val client = srp ?: return
        if (stage != Stage.AWAIT_SRP_B) return
        val proof = try {
            client.proof(msg.salt, msg.b)
        } catch (e: IllegalArgumentException) {
            finish(ConnectOutcome.Failed("bad SRP data from server: ${e.message}"))
            return
        }
        stage = Stage.AWAIT_ACCEPT
        send(SrpBytesM(proof))
    }

    private suspend fun onAccept(accept: AuthAccept) {
        if (stage != Stage.AWAIT_ACCEPT) return
        dataFlow.update { it.copy(sendInterval = accept.sendIntervalSeconds.coerceIn(0.03f, 0.5f), mapSeed = accept.mapSeed) }
        stage = Stage.LOADING
        setLink(LinkState.LOADING)
        send(Init2())
    }

    private suspend fun maybeReady() {
        if (readySent || !gotNodes || !gotItems || stage != Stage.LOADING) return
        readySent = true
        send(ClientReady())
        startPosePump()
    }

    private fun onHp(hp: Hp) {
        val before = dataFlow.value.avatar.hp
        dataFlow.update { it.copy(avatar = it.avatar.copy(hp = hp.hp)) }
        if (hp.hp < before) eventFlow.tryEmit(AvatarEvent.Damaged(before - hp.hp, hp.hp))
        if (hp.hp == 0 && before > 0) onDied()
    }

    private fun onDied() {
        setLink(LinkState.DEAD)
        eventFlow.tryEmit(AvatarEvent.Died)
    }

    private fun onFormspec(f: ShowFormspec) {
        dataFlow.update { it.copy(openForm = f.formName.ifEmpty { null }) }
        if (f.formName == "__builtin:death") onDied()
    }

    private fun onMovePlayer(m: MovePlayer) {
        val pos = Vec3d.fromWire(m.position.x, m.position.y, m.position.z)
        val firstSpawn = !dataFlow.value.spawned
        dataFlow.update {
            it.copy(
                spawned = true,
                avatar = it.avatar.copy(position = pos, pitchDegrees = m.pitch.toDouble(), yawDegrees = m.yaw.toDouble()),
            )
        }
        eventFlow.tryEmit(AvatarEvent.Teleported(pos))
        if (dataFlow.value.avatar.link == LinkState.DEAD && dataFlow.value.avatar.hp > 0) setLink(LinkState.IN_GAME)
        if (firstSpawn && stage == Stage.LOADING) {
            stage = Stage.IN_GAME
            setLink(LinkState.IN_GAME)
            finish(ConnectOutcome.Joined)
        }
    }

    private suspend fun onBlock(raw: BlockDataRaw) {
        val block: DecodedBlock = try {
            BlockDataDecoder.decode(raw.body)
        } catch (e: WireException) {
            log.warn("undecodable block: {}", e.message)
            return
        }
        val blockPos = BlockPos(block.pos.x, block.pos.y, block.pos.z)
        map.put(MapBlock(blockPos, block.param0, block.param1, block.param2))
        val origin = blockPos.minNode
        nodeMeta.keys.removeIf { it.block == blockPos }
        for ((index, meta) in block.meta) {
            nodeMeta[NodePos(origin.x + index % 16, origin.y + (index / 16) % 16, origin.z + index / 256)] = meta
        }
        blockAcks.add(block.pos)
        // An isolated block is acknowledged at once; blocks of a burst wait for the next pump tick and go as one packet.
        if (System.nanoTime() - lastAckNanos > 50_000_000L) flushBlockAcks()
    }

    private fun onObjects(c: ObjectsAddRemove) {
        val now = System.currentTimeMillis()
        c.removed.forEach { id -> entities.remove(id)?.let { eventFlow.tryEmit(AvatarEvent.EntityGone(id)) } }
        for (added in c.added) {
            val e = entities.add(added, config.playerName, now)
            if (added.messages.any { it is ObjectMessage.PhysicsOverride }) {
                added.messages.filterIsInstance<ObjectMessage.PhysicsOverride>().lastOrNull()?.let { onObjectMessage(added.id, it) }
            }
            if (added.id != entities.selfId) eventFlow.tryEmit(AvatarEvent.EntityAppeared(e.id, e.name, e.position))
        }
    }

    private fun onObjectMessage(id: Int, m: ObjectMessage) {
        if (id == entities.selfId) {
            when (m) {
                is ObjectMessage.Punched -> onHp(Hp(m.resultHp, true))
                is ObjectMessage.PhysicsOverride -> dataFlow.update { it.copy(physics = m) }
                is ObjectMessage.Properties -> dataFlow.update { it.copy(selfProps = m.props) }
                else -> {}
            }
            return
        }
        entities.message(id, m, System.currentTimeMillis())
    }

    private fun onNodeChange(c: NodeChange) {
        val node = if (c.removed) MapNode(NodeDefParser.AIR, 0, 0) else MapNode(c.content, c.param1, c.param2)
        val pos = NodePos(c.x, c.y, c.z)
        map.setNode(pos, node)
        if (c.removed) nodeMeta.remove(pos)
    }

    // ---- outbound helpers --------------------------------------------------------------------------------------

    /** Selects hotbar slot [index] (0-based). The server ignores indices at or beyond the hotbar size. */
    suspend fun selectSlot(index: Int) {
        dataFlow.update { it.copy(avatar = it.avatar.copy(selectedSlot = index)) }
        send(ch.zizka.luanti.avatar.protocol.command.PlayerItem(index))
    }

    /** Answers the death screen. The server respawns us when `quit` is set and HP is 0. */
    suspend fun respawn() {
        send(InventoryFields("__builtin:death", mapOf("btn_respawn" to "Respawn", "quit" to "true")))
    }

    private fun standingPose(): PlayerPose? {
        val a = dataFlow.value.avatar
        if (!dataFlow.value.spawned) return null
        return PlayerPose(a.position.x, a.position.y, a.position.z, pitchDegrees = a.pitchDegrees, yawDegrees = a.yawDegrees)
    }

    private fun startPosePump() {
        posePump?.cancel()
        posePump = scope.launch(CoroutineName("pose-pump")) {
            while (stage != Stage.CLOSED) {
                val interval = (dataFlow.value.sendInterval * 1000).toLong().coerceAtLeast(30)
                delay(interval)
                if (stage != Stage.IN_GAME && stage != Stage.LOADING) continue
                poseSupplier()?.let { send(PlayerPos(it)) }
                flushBlockAcks()
            }
        }
    }
}

