package ch.zizka.luanti.avatar.transport

import kotlinx.coroutines.flow.Flow

/** One command payload (`u16 id` + body) received on [channel], split chunks already reassembled. */
class Inbound(val channel: Int, val payload: ByteArray)

/**
 * The seam between sockets and the session: the real implementation speaks MTP over UDP,
 * tests plug in a scripted fake. Reliability, ordering, ACKs and keep-alive stay behind it.
 */
interface Transport : AutoCloseable {
    /** Commands in arrival order per channel. Completes when the peer disconnects or the transport closes. */
    val inbound: Flow<Inbound>

    /** True once the server has assigned us a peer id, which is when INIT may be sent. */
    val ready: Boolean

    /** True after the link has been closed from either side. */
    val closed: Boolean

    /** Queues one command payload. Reliable payloads are retransmitted until ACKed; unreliable ones are fire-and-forget. */
    suspend fun send(channel: Int, reliable: Boolean, payload: ByteArray)
}
