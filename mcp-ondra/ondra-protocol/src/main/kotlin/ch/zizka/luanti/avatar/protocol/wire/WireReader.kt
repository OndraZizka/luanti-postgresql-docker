package ch.zizka.luanti.avatar.protocol.wire

import java.nio.charset.StandardCharsets

class WireException(message: String) : RuntimeException(message)

/** Big-endian cursor over a byte range. Every read is bounds-checked and throws [WireException]. */
class WireReader(private val buf: ByteArray, offset: Int = 0, private val end: Int = buf.size) {
    var position: Int = offset
        private set

    val remaining: Int get() = end - position

    fun u8(): Int {
        need(1)
        return buf[position++].toInt() and 0xFF
    }

    fun u16(): Int = (u8() shl 8) or u8()

    fun s16(): Int = u16().toShort().toInt()

    fun u32(): Long = (u16().toLong() shl 16) or u16().toLong()

    fun s32(): Int = u32().toInt()

    /** Raw 64 bits; unsigned values above 2^63 come back negative. */
    fun u64(): Long = (u32() shl 32) or u32()

    fun f32(): Float = Float.fromBits(s32())

    fun bytes(count: Int): ByteArray {
        need(count)
        val out = buf.copyOfRange(position, position + count)
        position += count
        return out
    }

    fun rest(): ByteArray = bytes(remaining)

    fun skip(count: Int) {
        need(count)
        position += count
    }

    /** `u16` length followed by that many bytes. Also used for binary blobs such as SRP values. */
    fun bytes16(): ByteArray = bytes(u16())

    fun bytes32(): ByteArray {
        val length = u32()
        if (length > remaining) throw WireException("long string of $length bytes, only $remaining left")
        return bytes(length.toInt())
    }

    fun string16(): String = String(bytes16(), StandardCharsets.UTF_8)

    fun string32(): String = String(bytes32(), StandardCharsets.UTF_8)

    /** `u16` count of UTF-16 code units, each big-endian (chat uses this). */
    fun wstring16(): String {
        val units = u16()
        need(units * 2)
        val out = String(buf, position, units * 2, StandardCharsets.UTF_16BE)
        position += units * 2
        return out
    }

    fun v3f(): V3f = V3f(f32(), f32(), f32())

    fun v3s16(): V3i = V3i(s16(), s16(), s16())

    fun v3s32(): V3i = V3i(s32(), s32(), s32())

    private fun need(count: Int) {
        if (count < 0 || count > remaining) {
            throw WireException("need $count bytes at offset $position, only $remaining left")
        }
    }
}
