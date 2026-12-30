package ch.zizka.luanti.avatar.session

import ch.zizka.luanti.avatar.protocol.Versions
import ch.zizka.luanti.avatar.protocol.auth.Srp
import ch.zizka.luanti.avatar.protocol.command.ToClient
import ch.zizka.luanti.avatar.protocol.command.ToServer
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import ch.zizka.luanti.avatar.transport.Inbound
import ch.zizka.luanti.avatar.transport.Transport
import com.github.luben.zstd.Zstd
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.math.BigInteger
import java.util.concurrent.CopyOnWriteArrayList

internal class FakeLuantiTransport(
    private val playerName: String = "Ada",
    private val password: String = "secret",
    private val mechanisms: Int = 2,
    private val protocol: Int = Versions.PROTOCOL,
    private val deniedCode: Int? = null,
) : Transport {
    data class Sent(val channel: Int, val reliable: Boolean, val payload: ByteArray)

    private val incoming = Channel<Inbound>(Channel.UNLIMITED)
    override val inbound: Flow<Inbound> = incoming.receiveAsFlow()
    override val ready = true
    override val closed: Boolean get() = incoming.isClosedForSend
    val sent = CopyOnWriteArrayList<Sent>()
    val salt = byteArrayOf(1, 3, 5, 7, 9, 11, 13, 15, 17, 19)
    private val srpServer = Srp.Server(playerName, password, salt, BigInteger.valueOf(234567L))
    @Volatile var proofMatches = false
        private set
    @Volatile var registeredSalt: ByteArray? = null
        private set
    @Volatile var registeredVerifier: ByteArray? = null
        private set

    override suspend fun send(channel: Int, reliable: Boolean, payload: ByteArray) {
        sent += Sent(channel, reliable, payload)
        val r = WireReader(payload)
        when (r.u16()) {
            ToServer.INIT.id -> {
                if (deniedCode != null) {
                    server(ToClient.ACCESS_DENIED, WireWriter().u8(deniedCode).string16("scripted denial").u8(if (deniedCode == 6) 1 else 0))
                } else {
                    server(
                        ToClient.HELLO,
                        WireWriter().u8(29).u16(0).u16(protocol).u32(mechanisms.toLong()).string16(""),
                    )
                }
            }
            ToServer.SRP_BYTES_A.id -> {
                val a = r.bytes16()
                r.u8() // based_on_srp
                server(ToClient.SRP_BYTES_S_B, WireWriter().bytes16(salt).bytes16(Srp.bytes(srpServer.publicB)))
                pendingA = a
            }
            ToServer.SRP_BYTES_M.id -> {
                val proof = r.bytes16()
                proofMatches = pendingA?.let { srpServer.expectedProof(playerName, it).contentEquals(proof) } ?: false
                authAccepted()
            }
            ToServer.FIRST_SRP.id -> {
                registeredSalt = r.bytes16()
                registeredVerifier = r.bytes16()
                r.u8() // empty password
                authAccepted()
            }
            ToServer.INIT2.id -> {
                serverRaw(ToClient.NODEDEF, nodeDefsPayload())
                serverRaw(ToClient.ITEMDEF, itemDefsPayload())
                server(ToClient.MOVEMENT, WireWriter().also { w -> repeat(12) { w.f32(it + 1f) } })
                server(ToClient.TIME_OF_DAY, WireWriter().u16(6000).f32(72f))
            }
            ToServer.CLIENT_READY.id -> {
                server(ToClient.MOVE_PLAYER, WireWriter().v3f(V3f(10f, 20f, 30f)).f32(2f).f32(90f))
                server(ToClient.HP, WireWriter().u16(20).u8(0))
                val inventory = "List main 1\nItem mcl_core:stone 12\nEndInventoryList\nEndInventory\n"
                server(ToClient.INVENTORY, WireWriter().string32(inventory).u8(0))
                server(ToClient.PRIVILEGES, WireWriter().u16(2).string16("interact").string16("shout"))
                server(ToClient.BREATH, WireWriter().u16(10))
            }
        }
    }

    private var pendingA: ByteArray? = null

    private fun authAccepted() {
        server(
            ToClient.AUTH_ACCEPT,
            WireWriter().v3f(V3f(0f, 0f, 0f)).u64(0x1234L).f32(0.1f).u32(0),
        )
    }

    fun server(id: ToClient, body: WireWriter) {
        val payload = WireWriter().u16(id.id).bytes(body.toByteArray()).toByteArray()
        incoming.trySend(Inbound(1, payload))
    }

    fun serverRaw(id: ToClient, body: ByteArray) {
        incoming.trySend(Inbound(1, WireWriter().u16(id.id).bytes(body).toByteArray()))
    }

    fun disconnect() = incoming.close()

    override fun close() {
        incoming.close()
    }

    private fun nodeDefsPayload(): ByteArray {
        val raw = WireWriter().u8(1).u16(0).bytes32(ByteArray(0)).toByteArray()
        return WireWriter().bytes32(Zstd.compress(raw)).toByteArray()
    }

    private fun itemDefsPayload(): ByteArray {
        val raw = WireWriter().u8(0).u16(0).u16(0).toByteArray()
        return WireWriter().bytes32(Zstd.compress(raw)).toByteArray()
    }
}
