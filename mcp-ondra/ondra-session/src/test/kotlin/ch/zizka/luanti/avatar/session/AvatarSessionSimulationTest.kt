package ch.zizka.luanti.avatar.session

import ch.zizka.luanti.avatar.protocol.auth.Srp
import ch.zizka.luanti.avatar.protocol.command.AccessDeniedCode
import ch.zizka.luanti.avatar.protocol.command.ToClient
import ch.zizka.luanti.avatar.protocol.command.ToServer
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.LinkState
import com.github.luben.zstd.Zstd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AvatarSessionSimulationTest {
    @Test
    fun `scripted SRP login updates state map chat entities and player events`() = runBlocking {
        val fake = FakeLuantiTransport()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AvatarSession(ConnectionConfig("fake", playerName = "Ada", password = "secret"), scope) { fake }
        val events = Channel<AvatarEvent>(Channel.UNLIMITED)
        val eventJob = launch { session.events.collect { events.send(it) } }

        assertEquals(ConnectOutcome.Joined, session.connect(timeoutMillis = 1500))
        assertTrue(fake.proofMatches, "fake server should verify the SRP proof")
        withTimeout(1000) {
            session.data.first {
                it.avatar.hp == 20 && it.inventory["main"] != null &&
                    it.privileges == setOf("interact", "shout") && it.movement != null
            }
        }
        assertEquals(LinkState.IN_GAME, session.data.value.avatar.link)
        assertEquals(Vec3d(1.0, 2.0, 3.0), session.data.value.avatar.position)
        assertEquals(0x1234L, session.data.value.mapSeed)
        assertEquals(6000, session.data.value.avatar.timeOfDay)
        assertEquals(10, session.data.value.avatar.breath)
        assertEquals(12, session.data.value.inventory["main"]!!.slots[0]!!.count)

        fake.serverRaw(ToClient.BLOCKDATA, blockBody(V3i(0, 0, 0)))
        withTimeout(1000) { while (session.map.blockCount != 1) kotlinx.coroutines.yield() }
        assertEquals(7, session.map.node(NodePos(0, 0, 0))!!.content)
        withTimeout(1000) {
            while (fake.sent.none { WireWriterCommandId(it.payload) == ToServer.GOTBLOCKS.id }) kotlinx.coroutines.yield()
        }
        val gotBlocks = fake.sent.single { WireWriterCommandId(it.payload) == ToServer.GOTBLOCKS.id }
        assertEquals(2, gotBlocks.channel)
        assertTrue(gotBlocks.reliable)

        fake.server(ToClient.ADDNODE, WireWriter().v3s16(V3i(2, 3, 4)).u16(55).u8(6).u8(7))
        withTimeout(1000) { while (session.map.node(NodePos(2, 3, 4))?.content != 55) kotlinx.coroutines.yield() }
        fake.server(ToClient.REMOVENODE, WireWriter().v3s16(V3i(2, 3, 4)))
        withTimeout(1000) { while (session.map.node(NodePos(2, 3, 4))?.content != 126) kotlinx.coroutines.yield() }

        fake.server(ToClient.CHAT_MESSAGE, WireWriter().u8(1).u8(1).wstring16("Server").wstring16("hello Ada").u64(99))
        withTimeout(1000) {
            while (session.chat.since(0).none { it.text == "hello Ada" }) kotlinx.coroutines.yield()
        }
        assertEquals("Server", session.chat.since(0).single().sender)
        assertIs<AvatarEvent.Chat>(nextEvent(events) { it is AvatarEvent.Chat })

        fake.server(ToClient.ACTIVE_OBJECT_REMOVE_ADD, objectsAddRemoveBody())
        withTimeout(1000) { while (session.entities.size != 2 || session.entities.selfId != 7) kotlinx.coroutines.yield() }
        assertEquals("mobs_mc:zombie", session.entities[8]!!.name)
        fake.server(ToClient.ACTIVE_OBJECT_MESSAGES, objectMessagesBody())
        withTimeout(1000) { while (session.entities[8]?.position?.x != 4.0) kotlinx.coroutines.yield() }
        withTimeout(1000) { while (session.data.value.avatar.hp != 14) kotlinx.coroutines.yield() }
        assertEquals(14, session.data.value.avatar.hp) // the self object's PUNCHED message updates player HP
        assertEquals(0.5f, session.data.value.physics!!.gravity)

        fake.server(ToClient.MOVE_PLAYER, WireWriter().v3f(V3f(50f, 60f, 70f)).f32(4f).f32(180f))
        withTimeout(1000) { while (session.data.value.avatar.position != Vec3d(5.0, 6.0, 7.0)) kotlinx.coroutines.yield() }
        assertEquals(Vec3d(5.0, 6.0, 7.0), session.data.value.avatar.position)
        assertEquals(
            AvatarEvent.Teleported(Vec3d(5.0, 6.0, 7.0)),
            nextEvent(events) { it is AvatarEvent.Teleported && it.position == Vec3d(5.0, 6.0, 7.0) },
        )

        fake.server(ToClient.HP, WireWriter().u16(10).u8(1))
        val damage = nextEvent(events) { it is AvatarEvent.Damaged && it.hp == 10 }
        assertEquals(AvatarEvent.Damaged(4, 10), damage)
        fake.server(ToClient.HP, WireWriter().u16(0).u8(1))
        withTimeout(1000) { while (session.data.value.avatar.link != LinkState.DEAD) kotlinx.coroutines.yield() }
        assertEquals(AvatarEvent.Damaged(10, 0), nextEvent(events) { it is AvatarEvent.Damaged && it.hp == 0 })
        assertEquals(AvatarEvent.Died, nextEvent(events) { it == AvatarEvent.Died })
        fake.server(ToClient.SHOW_FORMSPEC, WireWriter().string32("formspec[]").string16("__builtin:death"))
        withTimeout(1000) { while (session.data.value.openForm != "__builtin:death") kotlinx.coroutines.yield() }
        assertEquals("__builtin:death", session.data.value.openForm)

        fake.server(ToClient.ACTIVE_OBJECT_REMOVE_ADD, WireWriter().u16(1).u16(8).u16(0))
        withTimeout(1000) { while (session.entities[8] != null) kotlinx.coroutines.yield() }
        assertEquals(7, session.entities.selfId)
        assertIs<AvatarEvent.EntityGone>(nextEvent(events) { it is AvatarEvent.EntityGone })

        eventJob.cancel()
        session.close()
        scope.cancel()
    }

    @Test
    fun `FIRST_SRP registration sends the verifier derived from the offered password`() = runBlocking {
        val fake = FakeLuantiTransport(mechanisms = 4)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AvatarSession(ConnectionConfig("fake", playerName = "Ada", password = "new-secret"), scope) { fake }
        assertEquals(ConnectOutcome.Joined, session.connect(timeoutMillis = 1500))
        val salt = assertNotNull(fake.registeredSalt)
        val verifier = assertNotNull(fake.registeredVerifier)
        assertTrue(salt.isNotEmpty())
        assertContentEquals(Srp.verifier(salt, "Ada", "new-secret"), verifier)
        session.close()
        scope.cancel()
    }

    @Test
    fun `access denied codes map through the protocol enum and wrong version fails`() = runBlocking {
        for (code in 0..12) {
            val fake = FakeLuantiTransport(deniedCode = code)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val session = AvatarSession(ConnectionConfig("fake", playerName = "Ada"), scope) { fake }
            val outcome = session.connect(timeoutMillis = 1000)
            assertEquals(AccessDeniedCode.entries[code].name,
                assertIs<ConnectOutcome.Denied>(outcome).code)
            assertEquals("scripted denial", (outcome as ConnectOutcome.Denied).reason)
            assertEquals(code == 6, outcome.reconnect)
            scope.cancel()
        }
        val fake = FakeLuantiTransport(protocol = 53)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AvatarSession(ConnectionConfig("fake", playerName = "Ada"), scope) { fake }
        val failed = assertIs<ConnectOutcome.Failed>(session.connect(timeoutMillis = 1000))
        assertTrue(failed.detail.contains("protocol 53"))
        scope.cancel()
    }

    @Test
    fun `server disconnect transitions an established session offline`() = runBlocking {
        val fake = FakeLuantiTransport()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val session = AvatarSession(ConnectionConfig("fake", playerName = "Ada"), scope) { fake }
        assertEquals(ConnectOutcome.Joined, session.connect(timeoutMillis = 1500))
        fake.disconnect()
        withTimeout(1000) { session.data.first { it.avatar.link == LinkState.OFFLINE } }
        assertFalse(session.isInGame)
        scope.cancel()
    }

    private fun blockBody(pos: V3i): ByteArray {
        val raw = WireWriter().u8(1).u16(0).u8(2).u8(2)
        repeat(4096) { raw.u16(if (it == 0) 7 else 0) }
        repeat(4096) { raw.u8(0) }
        repeat(4096) { raw.u8(0) }
        raw.u8(0)
        return WireWriter().v3s16(pos).bytes(Zstd.compress(raw.toByteArray())).u8(2).toByteArray()
    }

    private fun objectsAddRemoveBody(): WireWriter {
        val selfInit = WireWriter().u8(1).string16("Ada").u8(1).u16(7)
            .v3f(V3f(10f, 20f, 30f)).v3f(V3f(0f, 90f, 0f)).u16(20).u8(1)
            .bytes32(WireWriter().u8(9).f32(1f).f32(1f).f32(0.5f).u8(1).u8(0).toByteArray())
            .toByteArray()
        val zombieInit = WireWriter().u8(1).string16("mobs_mc:zombie").u8(0).u16(8)
            .v3f(V3f(20f, 0f, 0f)).v3f(V3f(0f, 0f, 0f)).u16(20).u8(0).toByteArray()
        return WireWriter().u16(0).u16(2)
            .u16(7).u8(100).bytes32(selfInit)
            .u16(8).u8(7).bytes32(zombieInit)
    }

    private fun objectMessagesBody(): WireWriter {
        val position = WireWriter().u8(1).v3f(V3f(40f, 0f, 0f)).v3f(V3f(0f, 0f, 0f))
            .v3f(V3f(0f, 0f, 0f)).v3f(V3f(0f, 180f, 0f)).u8(0).u8(0).f32(0.1f).toByteArray()
        val ownPunch = WireWriter().u8(4).u16(14).toByteArray()
        return WireWriter().u16(8).bytes16(position)
            .u16(7).bytes16(ownPunch)
    }

    private fun WireWriterCommandId(payload: ByteArray) =
        ch.zizka.luanti.avatar.protocol.wire.WireReader(payload).u16()

    private suspend fun nextEvent(
        events: Channel<AvatarEvent>,
        predicate: (AvatarEvent) -> Boolean,
    ): AvatarEvent = withTimeout(1000) {
        while (true) {
            val event = events.receive()
            if (predicate(event)) return@withTimeout event
        }
        error("unreachable")
    }
}
