package ch.zizka.luanti.avatar.transport

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.Random
import java.util.concurrent.LinkedBlockingQueue
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Two ends joined by queues that drop and duplicate datagrams at random. Real time: retransmit timers are the point. */
class MtpTransportTest {
    private class End(private val rng: Random, private val dropRate: Double) : DatagramLink {
        val queue = LinkedBlockingQueue<ByteArray>()
        lateinit var peer: End

        @Volatile
        var closed = false

        override fun send(data: ByteArray) {
            if (rng.nextDouble() < dropRate) return
            peer.queue.put(data)
            if (rng.nextDouble() < 0.05) peer.queue.put(data)
        }

        override fun receive(): ByteArray? {
            while (!closed) queue.poll(50, java.util.concurrent.TimeUnit.MILLISECONDS)?.let { return it }
            return null
        }

        override fun close() {
            closed = true
        }
    }

    private fun pair(drop: Double): Pair<MtpTransport, MtpTransport> {
        val rng = Random(7)
        val a = End(rng, drop)
        val b = End(rng, drop)
        a.peer = b
        b.peer = a
        return MtpTransport(a) to MtpTransport(b)
    }

    @Test
    fun `reliable messages arrive once and in order despite loss and duplication`() = runBlocking {
        val (client, server) = pair(0.3)
        try {
            client.connect()
            val messages = (0 until 120).map { byteArrayOf(1, (it shr 8).toByte(), it.toByte()) }
            val big = ByteArray(5000) { (it * 31).toByte() }
            val all = messages.take(60) + listOf(big) + messages.drop(60)
            for (m in all) client.send(0, reliable = true, m)

            val got = withTimeout(30_000) { server.inbound.take(all.size).toList() }
            assertEquals(all.size, got.size)
            all.zip(got).forEach { (want, have) -> assertContentEquals(want, have.payload) }
        } finally {
            client.close()
            server.close()
        }
    }

    @Test
    fun `channels are independent`() = runBlocking {
        val (client, server) = pair(0.0)
        try {
            client.send(2, reliable = true, byteArrayOf(9, 9))
            val first = withTimeout(5_000) { server.inbound.take(1).toList().single() }
            assertEquals(2, first.channel)
        } finally {
            client.close()
            server.close()
        }
    }

    @Test
    fun `a silent peer times the transport out`() = runBlocking {
        val rng = Random(1)
        val a = End(rng, 1.0)
        val b = End(rng, 1.0)
        a.peer = b
        b.peer = a
        val t = MtpTransport(a, peerTimeoutMillis = 300)
        try {
            withTimeout(5_000) { t.inbound.toList() } // completes when the transport closes
            assertEquals(true, t.closed)
        } finally {
            t.close()
        }
    }
}
