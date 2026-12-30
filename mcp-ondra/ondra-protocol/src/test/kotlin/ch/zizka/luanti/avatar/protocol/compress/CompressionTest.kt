package ch.zizka.luanti.avatar.protocol.compress

import ch.zizka.luanti.avatar.protocol.wire.WireException
import com.github.luben.zstd.ZstdOutputStream
import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CompressionTest {
    private fun zlib(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        DeflaterOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    /** The streaming encoder writes no content size, like the server's `ZSTD_compressStream` loop. */
    private fun zstdStreaming(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        ZstdOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    @Test
    fun `zlib decompresses`() {
        val data = ByteArray(50_000) { (it % 251).toByte() }
        assertContentEquals(data, Zlib.decompress(zlib(data)))
    }

    @Test
    fun `truncated zlib is a WireException`() {
        val packed = zlib(ByteArray(5_000) { (it * 7).toByte() })
        assertFailsWith<WireException> { Zlib.decompress(packed, 0, packed.size / 2) }
    }

    @Test
    fun `zstd frame without content size reports its length so trailing bytes stay readable`() {
        val data = Random(1).nextBytes(300_000) + ByteArray(300_000)
        val frame = zstdStreaming(data)
        val withTrailer = frame + byteArrayOf(2)

        val decoded = Zstd.decompressFrame(withTrailer)

        assertContentEquals(data, decoded.data)
        assertEquals(frame.size, decoded.consumed)
        assertEquals(2, withTrailer[decoded.consumed].toInt())
    }

    @Test
    fun `zstd handles tiny and offset input`() {
        val frame = zstdStreaming(byteArrayOf(1, 2, 3))
        val padded = byteArrayOf(9, 9) + frame
        val decoded = Zstd.decompressFrame(padded, offset = 2)
        assertContentEquals(byteArrayOf(1, 2, 3), decoded.data)
        assertEquals(frame.size, decoded.consumed)
    }

    @Test
    fun `truncated zstd is a WireException`() {
        val frame = zstdStreaming(Random(2).nextBytes(10_000))
        assertFailsWith<WireException> { Zstd.decompressFrame(frame, 0, frame.size - 5) }
    }

    @Test
    fun `a zstd bomb hits the output ceiling instead of exhausting memory`() {
        val bomb = zstdStreaming(ByteArray(4 * 1024 * 1024)) // a few hundred bytes that expand to 4 MiB
        assertFailsWith<WireException> { Zstd.decompressFrame(bomb, maxOutput = 1024 * 1024) }
        assertEquals(4 * 1024 * 1024, Zstd.decompressFrame(bomb, maxOutput = 8 * 1024 * 1024).data.size)
    }

    @Test
    fun `a zlib bomb hits the output ceiling`() {
        val bomb = zlib(ByteArray(4 * 1024 * 1024))
        assertFailsWith<WireException> { Zlib.decompress(bomb, maxOutput = 1024 * 1024) }
        assertEquals(4 * 1024 * 1024, Zlib.decompress(bomb, maxOutput = 8 * 1024 * 1024).size)
    }
}
