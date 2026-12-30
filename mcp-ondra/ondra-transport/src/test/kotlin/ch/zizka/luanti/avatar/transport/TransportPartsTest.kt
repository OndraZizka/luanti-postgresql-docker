package ch.zizka.luanti.avatar.transport

import ch.zizka.luanti.avatar.protocol.mtp.MtpBody
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransportPartsTest {
    @Test
    fun `sequence numbers wrap at 16 bits`() {
        assertEquals(0, SeqNum.next(65535))
        assertEquals(1, SeqNum.distance(65535, 0))
        assertEquals(-1, SeqNum.distance(0, 65535))
        assertTrue(SeqNum.isNewer(3, 65500))
        assertFalse(SeqNum.isNewer(65500, 3))
        assertFalse(SeqNum.isNewer(7, 7))
    }

    @Test
    fun `split chunks reassemble in any order`() {
        val r = SplitReassembler()
        assertNull(r.accept(MtpBody.Split(9, 3, 2, byteArrayOf(5))))
        assertNull(r.accept(MtpBody.Split(9, 3, 0, byteArrayOf(1, 2))))
        assertNull(r.accept(MtpBody.Split(9, 3, 0, byteArrayOf(1, 2)))) // duplicate
        val whole = r.accept(MtpBody.Split(9, 3, 1, byteArrayOf(3, 4)))
        assertContentEquals(byteArrayOf(1, 2, 3, 4, 5), whole)
    }

    @Test
    fun `interleaved messages stay separate`() {
        val r = SplitReassembler()
        assertNull(r.accept(MtpBody.Split(1, 2, 0, byteArrayOf(1))))
        assertNull(r.accept(MtpBody.Split(2, 2, 1, byteArrayOf(8))))
        assertContentEquals(byteArrayOf(1, 2), r.accept(MtpBody.Split(1, 2, 1, byteArrayOf(2))))
        assertContentEquals(byteArrayOf(7, 8), r.accept(MtpBody.Split(2, 2, 0, byteArrayOf(7))))
    }

    @Test
    fun `inconsistent chunks are rejected`() {
        val r = SplitReassembler()
        r.accept(MtpBody.Split(4, 3, 0, byteArrayOf(1)))
        assertFailsWith<IllegalArgumentException> { r.accept(MtpBody.Split(4, 2, 1, byteArrayOf(1))) }
        assertFailsWith<IllegalArgumentException> { r.accept(MtpBody.Split(5, 2, 2, byteArrayOf(1))) }
    }
}
