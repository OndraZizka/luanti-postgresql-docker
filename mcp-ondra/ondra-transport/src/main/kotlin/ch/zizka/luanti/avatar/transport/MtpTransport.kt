package ch.zizka.luanti.avatar.transport

import ch.zizka.luanti.avatar.protocol.mtp.CHANNEL_COUNT
import ch.zizka.luanti.avatar.protocol.mtp.MtpBody
import ch.zizka.luanti.avatar.protocol.mtp.MtpCodec
import ch.zizka.luanti.avatar.protocol.mtp.MtpPacket
import ch.zizka.luanti.avatar.protocol.mtp.PEER_ID_INEXISTENT
import ch.zizka.luanti.avatar.protocol.mtp.SEQNUM_INITIAL
import ch.zizka.luanti.avatar.protocol.wire.WireException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import org.slf4j.LoggerFactory
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock

/**
 * MTP (Luanti's reliable UDP) over a [DatagramLink]: per-channel sequence numbers, ACKs, a sliding send window,
 * retransmission with a smoothed RTT, in-order delivery, split messages and keep-alive. All state sits behind one
 * lock; two daemon threads (reader, timer) feed it.
 */
class MtpTransport(
    private val link: DatagramLink,
    private val nanoTime: () -> Long = System::nanoTime,
    private val peerTimeoutMillis: Long = 30_000,
) : Transport {
    private val log = LoggerFactory.getLogger(MtpTransport::class.java)
    private val lock = ReentrantLock()
    private val inboundChannel = Channel<Inbound>(Channel.UNLIMITED)
    override val inbound: Flow<Inbound> = inboundChannel.receiveAsFlow()

    @Volatile
    var peerId: Int = PEER_ID_INEXISTENT
        private set

    @Volatile
    override var closed = false
        private set

    override val ready: Boolean get() = peerId != PEER_ID_INEXISTENT

    var rttMillis = 150.0
        private set

    private class Outgoing(val packet: MtpPacket, var lastSent: Long, val firstSent: Long) {
        var resends = 0
    }

    private inner class ChannelState {
        var nextSeq = SEQNUM_INITIAL
        var nextSplitSeq = 0
        val outstanding = LinkedHashMap<Int, Outgoing>()
        val waiting = ArrayDeque<MtpBody>()
        var expected = SEQNUM_INITIAL
        val early = HashMap<Int, MtpBody>()
        val splits = SplitReassembler()
    }

    private val channels = Array(CHANNEL_COUNT) { ChannelState() }
    private var lastReceived = nanoTime()
    private var lastPing = nanoTime()
    private val timer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "mtp-timer").also { it.isDaemon = true } }

    private val reader = thread(name = "mtp-reader", isDaemon = true) {
        while (true) {
            val datagram = link.receive() ?: break
            try {
                onDatagram(MtpCodec.decode(datagram))
            } catch (e: WireException) {
                log.debug("dropping malformed datagram: {}", e.message)
            } catch (e: Exception) {
                log.warn("error handling datagram", e)
            }
        }
        shutdown()
    }

    init {
        timer.scheduleWithFixedDelay({ runCatching { tick() }.onFailure { log.warn("tick failed", it) } }, 25, 25, TimeUnit.MILLISECONDS)
    }

    /** First packet of a connection: an empty reliable packet from peer id 0 makes the server assign us an id. */
    fun connect() = lock.withLock { enqueue(0, MtpBody.Original(ByteArray(0))) }

    override suspend fun send(channel: Int, reliable: Boolean, payload: ByteArray) {
        if (closed) return
        lock.withLock {
            if (!reliable) {
                require(payload.size <= MAX_CHUNK) { "unreliable payload of ${payload.size} bytes does not fit one datagram" }
                raw(MtpPacket(peerId, channel, MtpBody.Original(payload)))
                return
            }
            if (payload.size <= MAX_CHUNK) {
                enqueue(channel, MtpBody.Original(payload))
                return
            }
            val state = channels[channel]
            val seq = state.nextSplitSeq
            state.nextSplitSeq = (seq + 1) and 0xFFFF
            val count = (payload.size + MAX_CHUNK - 1) / MAX_CHUNK
            for (i in 0 until count) {
                val part = payload.copyOfRange(i * MAX_CHUNK, minOf(payload.size, (i + 1) * MAX_CHUNK))
                enqueue(channel, MtpBody.Split(seq, count, i, part))
            }
        }
    }

    private fun enqueue(channel: Int, body: MtpBody) {
        val state = channels[channel]
        state.waiting.addLast(body)
        pump(channel)
    }

    private fun pump(channel: Int) {
        val state = channels[channel]
        while (state.waiting.isNotEmpty() && state.outstanding.size < WINDOW) {
            val body = state.waiting.removeFirst()
            val seq = state.nextSeq
            state.nextSeq = SeqNum.next(seq)
            val packet = MtpPacket(peerId, channel, MtpBody.Reliable(seq, body))
            val now = nanoTime()
            state.outstanding[seq] = Outgoing(packet, now, now)
            raw(packet)
        }
    }

    private fun raw(packet: MtpPacket) = link.send(MtpCodec.encode(packet))

    private fun onDatagram(packet: MtpPacket) = lock.withLock {
        lastReceived = nanoTime()
        handle(packet.channel, packet.body)
    }

    private fun handle(channel: Int, body: MtpBody) {
        val state = channels[channel]
        when (body) {
            is MtpBody.Ack -> {
                val acked = state.outstanding.remove(body.seq) ?: return
                if (acked.resends == 0) {
                    val sample = (nanoTime() - acked.firstSent) / 1e6
                    rttMillis = rttMillis * 0.875 + sample * 0.125
                }
                pump(channel)
            }
            is MtpBody.SetPeerId -> peerId = body.peerId
            MtpBody.Ping -> {}
            MtpBody.Disco -> shutdown()
            is MtpBody.Original -> deliver(channel, body.payload)
            is MtpBody.Split -> state.splits.accept(body)?.let { deliver(channel, it) }
            is MtpBody.Reliable -> {
                raw(MtpPacket(peerId, channel, MtpBody.Ack(body.seq)))
                val distance = SeqNum.distance(state.expected, body.seq)
                if (distance < 0 || distance >= WINDOW_ACCEPT) return
                if (distance > 0) {
                    state.early[body.seq] = body.inner
                    return
                }
                var inner: MtpBody? = body.inner
                while (inner != null) {
                    handle(channel, inner)
                    state.expected = SeqNum.next(state.expected)
                    inner = state.early.remove(state.expected)
                }
            }
        }
    }

    private fun deliver(channel: Int, payload: ByteArray) {
        if (payload.isEmpty()) return
        inboundChannel.trySend(Inbound(channel, payload))
    }

    private fun tick() = lock.withLock {
        if (closed) return
        val now = nanoTime()
        if ((now - lastReceived) / 1_000_000 > peerTimeoutMillis) {
            log.info("peer silent for {} ms, closing", peerTimeoutMillis)
            shutdown()
            return
        }
        val timeoutNanos = (rttMillis * 2.5).coerceIn(200.0, 3000.0).times(1e6).toLong()
        for (state in channels) {
            for (out in state.outstanding.values) {
                if (now - out.lastSent < timeoutNanos * (1 shl minOf(out.resends, 3))) continue
                out.lastSent = now
                out.resends++
                raw(out.packet.copy(peerId = peerId))
            }
        }
        if ((now - lastPing) / 1_000_000 >= PING_INTERVAL_MILLIS) {
            lastPing = now
            raw(MtpPacket(peerId, 0, MtpBody.Ping))
        }
    }

    private fun shutdown() {
        lock.withLock {
            if (closed) return
            closed = true
        }
        inboundChannel.close()
        timer.shutdownNow()
        link.close()
    }

    /** Tells the server we are leaving, then closes. */
    override fun close() {
        if (!closed) runCatching { raw(MtpPacket(peerId, 0, MtpBody.Disco)) }
        shutdown()
    }

    companion object {
        /** Payload bytes per datagram; keeps whole datagrams under a typical 1500 MTU with room to spare. */
        const val MAX_CHUNK = 1000
        const val WINDOW = 256
        const val WINDOW_ACCEPT = 0x4000
        const val PING_INTERVAL_MILLIS = 5_000L
    }
}
