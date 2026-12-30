package ch.zizka.luanti.avatar.protocol.mtp

import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.protocol.wire.WireWriter

const val PROTOCOL_ID = 0x4f457403L
const val CHANNEL_COUNT = 3
const val PEER_ID_INEXISTENT = 0
const val PEER_ID_SERVER = 1
const val SEQNUM_INITIAL = 65500
const val SEQNUM_MODULUS = 0x10000

private const val TYPE_CONTROL = 0
private const val TYPE_ORIGINAL = 1
private const val TYPE_SPLIT = 2
private const val TYPE_RELIABLE = 3

private const val CONTROL_ACK = 0
private const val CONTROL_SET_PEER_ID = 1
private const val CONTROL_PING = 2
private const val CONTROL_DISCO = 3

/** One UDP datagram after the 7-byte base header: what a peer says on one of the three channels. */
data class MtpPacket(val peerId: Int, val channel: Int, val body: MtpBody)

sealed interface MtpBody {
    data class Ack(val seq: Int) : MtpBody

    data class SetPeerId(val peerId: Int) : MtpBody

    data object Ping : MtpBody

    data object Disco : MtpBody

    /** Carries one command: `u16 command id` followed by its fields. */
    class Original(val payload: ByteArray) : MtpBody {
        override fun equals(other: Any?) = other is Original && payload.contentEquals(other.payload)
        override fun hashCode() = payload.contentHashCode()
        override fun toString() = "Original(${payload.size} bytes)"
    }

    class Split(val seq: Int, val chunkCount: Int, val chunkNum: Int, val data: ByteArray) : MtpBody {
        override fun equals(other: Any?) = other is Split && seq == other.seq && chunkCount == other.chunkCount &&
            chunkNum == other.chunkNum && data.contentEquals(other.data)

        override fun hashCode() = 31 * (31 * seq + chunkCount) + chunkNum
        override fun toString() = "Split(seq=$seq, $chunkNum/$chunkCount, ${data.size} bytes)"
    }

    /** Wraps a non-reliable body so the receiver ACKs [seq] and delivers in order. Never nested. */
    data class Reliable(val seq: Int, val inner: MtpBody) : MtpBody
}

object MtpCodec {
    fun encode(packet: MtpPacket): ByteArray {
        val w = WireWriter()
        w.u32(PROTOCOL_ID).u16(packet.peerId).u8(packet.channel)
        writeBody(w, packet.body)
        return w.toByteArray()
    }

    fun decode(datagram: ByteArray): MtpPacket {
        val r = WireReader(datagram)
        if (r.u32() != PROTOCOL_ID) throw WireException("not an MTP datagram")
        val peerId = r.u16()
        val channel = r.u8()
        if (channel >= CHANNEL_COUNT) throw WireException("channel $channel out of range")
        return MtpPacket(peerId, channel, readBody(r, nested = false))
    }

    private fun writeBody(w: WireWriter, body: MtpBody) {
        when (body) {
            is MtpBody.Ack -> w.u8(TYPE_CONTROL).u8(CONTROL_ACK).u16(body.seq)
            is MtpBody.SetPeerId -> w.u8(TYPE_CONTROL).u8(CONTROL_SET_PEER_ID).u16(body.peerId)
            MtpBody.Ping -> w.u8(TYPE_CONTROL).u8(CONTROL_PING)
            MtpBody.Disco -> w.u8(TYPE_CONTROL).u8(CONTROL_DISCO)
            is MtpBody.Original -> w.u8(TYPE_ORIGINAL).bytes(body.payload)
            is MtpBody.Split -> w.u8(TYPE_SPLIT).u16(body.seq).u16(body.chunkCount).u16(body.chunkNum).bytes(body.data)
            is MtpBody.Reliable -> {
                w.u8(TYPE_RELIABLE).u16(body.seq)
                writeBody(w, body.inner)
            }
        }
    }

    private fun readBody(r: WireReader, nested: Boolean): MtpBody = when (val type = r.u8()) {
        TYPE_CONTROL -> when (val control = r.u8()) {
            CONTROL_ACK -> MtpBody.Ack(r.u16())
            CONTROL_SET_PEER_ID -> MtpBody.SetPeerId(r.u16())
            CONTROL_PING -> MtpBody.Ping
            CONTROL_DISCO -> MtpBody.Disco
            else -> throw WireException("unknown control type $control")
        }
        TYPE_ORIGINAL -> MtpBody.Original(r.rest())
        TYPE_SPLIT -> MtpBody.Split(r.u16(), r.u16(), r.u16(), r.rest())
        TYPE_RELIABLE -> {
            if (nested) throw WireException("reliable packet inside reliable packet")
            MtpBody.Reliable(r.u16(), readBody(r, nested = true))
        }
        else -> throw WireException("unknown packet type $type")
    }
}
