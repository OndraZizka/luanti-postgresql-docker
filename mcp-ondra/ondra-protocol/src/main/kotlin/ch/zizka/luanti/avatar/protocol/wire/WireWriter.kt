package ch.zizka.luanti.avatar.protocol.wire

import java.nio.charset.StandardCharsets

/** Growable big-endian byte sink, the mirror image of [WireReader]. */
class WireWriter(initialCapacity: Int = 64) {
    private var buf = ByteArray(initialCapacity)
    private var length = 0

    val size: Int get() = length

    fun u8(v: Int): WireWriter = apply {
        ensure(1)
        buf[length++] = v.toByte()
    }

    fun u16(v: Int): WireWriter = apply {
        u8(v ushr 8)
        u8(v)
    }

    fun s16(v: Int): WireWriter = u16(v)

    fun u32(v: Long): WireWriter = apply {
        u8((v ushr 24).toInt())
        u8((v ushr 16).toInt())
        u8((v ushr 8).toInt())
        u8(v.toInt())
    }

    fun s32(v: Int): WireWriter = u32(v.toLong())

    fun u64(v: Long): WireWriter = apply {
        u32(v ushr 32)
        u32(v and 0xFFFFFFFFL)
    }

    fun f32(v: Float): WireWriter = s32(v.toRawBits())

    fun bytes(src: ByteArray): WireWriter = apply {
        ensure(src.size)
        src.copyInto(buf, length)
        length += src.size
    }

    fun bytes16(src: ByteArray): WireWriter = apply {
        if (src.size > 0xFFFF) throw WireException("${src.size} bytes do not fit a u16 length")
        u16(src.size)
        bytes(src)
    }

    fun bytes32(src: ByteArray): WireWriter = apply {
        u32(src.size.toLong())
        bytes(src)
    }

    fun string16(s: String): WireWriter = bytes16(s.toByteArray(StandardCharsets.UTF_8))

    fun string32(s: String): WireWriter = bytes32(s.toByteArray(StandardCharsets.UTF_8))

    fun wstring16(s: String): WireWriter = apply {
        if (s.length > 0xFFFF) throw WireException("${s.length} code units do not fit a u16 length")
        u16(s.length)
        bytes(s.toByteArray(StandardCharsets.UTF_16BE))
    }

    fun v3f(v: V3f): WireWriter = apply {
        f32(v.x)
        f32(v.y)
        f32(v.z)
    }

    fun v3s16(v: V3i): WireWriter = apply {
        s16(v.x)
        s16(v.y)
        s16(v.z)
    }

    fun v3s32(v: V3i): WireWriter = apply {
        s32(v.x)
        s32(v.y)
        s32(v.z)
    }

    fun toByteArray(): ByteArray = buf.copyOf(length)

    private fun ensure(extra: Int) {
        if (length + extra <= buf.size) return
        buf = buf.copyOf(maxOf(buf.size * 2, length + extra))
    }
}
