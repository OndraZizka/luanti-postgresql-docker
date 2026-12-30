package ch.zizka.luanti.avatar.protocol.wire

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WireRoundTripTest {
    @Test
    fun `integers are big-endian`() {
        val bytes = WireWriter().u16(0x0102).u32(0x03040506L).toByteArray()
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 5, 6), bytes)
    }

    @Test
    fun `signed values survive the round trip`() {
        val w = WireWriter().s16(-2).s32(-100_000).u64(-1L).f32(-1.5f)
        val r = WireReader(w.toByteArray())
        assertEquals(-2, r.s16())
        assertEquals(-100_000, r.s32())
        assertEquals(-1L, r.u64())
        assertEquals(-1.5f, r.f32())
        assertEquals(0, r.remaining)
    }

    @Test
    fun `strings and vectors round trip`() {
        val w = WireWriter()
            .string16("Ondra")
            .string32("long é")
            .wstring16("chat €")
            .v3f(V3f(1f, 2.5f, -3f))
            .v3s16(V3i(-1, 0, 7))
            .v3s32(V3i(-100, 200, -300))
        val r = WireReader(w.toByteArray())
        assertEquals("Ondra", r.string16())
        assertEquals("long é", r.string32())
        assertEquals("chat €", r.wstring16())
        assertEquals(V3f(1f, 2.5f, -3f), r.v3f())
        assertEquals(V3i(-1, 0, 7), r.v3s16())
        assertEquals(V3i(-100, 200, -300), r.v3s32())
    }

    @Test
    fun `wstring counts UTF-16 code units, not bytes`() {
        val bytes = WireWriter().wstring16("ab").toByteArray()
        assertContentEquals(byteArrayOf(0, 2, 0, 'a'.code.toByte(), 0, 'b'.code.toByte()), bytes)
    }

    @Test
    fun `short input is a WireException`() {
        assertFailsWith<WireException> { WireReader(byteArrayOf(1)).u16() }
        assertFailsWith<WireException> { WireReader(byteArrayOf(0, 5, 1)).string16() }
        assertFailsWith<WireException> { WireReader(byteArrayOf(-1, -1, -1, -1)).bytes32() }
    }

    @Test
    fun `writer grows past its initial capacity`() {
        val payload = ByteArray(1000) { it.toByte() }
        val bytes = WireWriter(4).bytes16(payload).toByteArray()
        assertContentEquals(payload, WireReader(bytes).bytes16())
    }
}
