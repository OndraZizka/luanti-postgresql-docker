package ch.zizka.luanti.avatar.protocol.mtp

import ch.zizka.luanti.avatar.protocol.wire.WireException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MtpCodecTest {
    @Test
    fun `connect packet is a reliable empty original on peer 0`() {
        val packet = MtpPacket(
            PEER_ID_INEXISTENT,
            0,
            MtpBody.Reliable(SEQNUM_INITIAL, MtpBody.Original(ByteArray(0))),
        )
        val expected = byteArrayOf(0x4f, 0x45, 0x74, 0x03, 0, 0, 0, 3, 0xFF.toByte(), 0xDC.toByte(), 1)
        assertContentEquals(expected, MtpCodec.encode(packet))
        assertEquals(packet, MtpCodec.decode(expected))
    }

    @Test
    fun `every body type round trips`() {
        val bodies = listOf(
            MtpBody.Ack(65535),
            MtpBody.SetPeerId(2),
            MtpBody.Ping,
            MtpBody.Disco,
            MtpBody.Original(byteArrayOf(0, 2, 9)),
            MtpBody.Split(7, 3, 1, byteArrayOf(5, 6)),
            MtpBody.Reliable(65500, MtpBody.SetPeerId(2)),
            MtpBody.Reliable(1, MtpBody.Split(8, 2, 0, byteArrayOf(1))),
        )
        for (body in bodies) {
            val packet = MtpPacket(PEER_ID_SERVER, 2, body)
            assertEquals(packet, MtpCodec.decode(MtpCodec.encode(packet)), body.toString())
        }
    }

    @Test
    fun `garbage is rejected`() {
        assertFailsWith<WireException> { MtpCodec.decode(byteArrayOf(1, 2, 3, 4, 0, 0, 0, 1)) }
        val badChannel = byteArrayOf(0x4f, 0x45, 0x74, 0x03, 0, 1, 3, 1)
        assertFailsWith<WireException> { MtpCodec.decode(badChannel) }
        val nestedReliable = byteArrayOf(0x4f, 0x45, 0x74, 0x03, 0, 1, 0, 3, 0, 1, 3, 0, 2, 1)
        assertFailsWith<WireException> { MtpCodec.decode(nestedReliable) }
    }
}
