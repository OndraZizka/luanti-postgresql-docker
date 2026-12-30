package ch.zizka.luanti.avatar.protocol.compress

import ch.zizka.luanti.avatar.protocol.wire.WireException
import com.github.luben.zstd.ZstdDecompressCtx
import com.github.luben.zstd.ZstdException
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Compression is keyed on the negotiated *protocol* version, not the serialization version:
 * protocol >= 48 uses zstd for NODEDEF, ITEMDEF, MEDIA and BLOCKDATA, but NODEMETA_CHANGED stays zlib.
 */
/** Largest decompressed payload we accept; a hostile server could otherwise send a tiny bomb. */
const val DEFAULT_MAX_OUTPUT: Int = 32 * 1024 * 1024

object Zlib {
    fun decompress(
        src: ByteArray,
        offset: Int = 0,
        length: Int = src.size - offset,
        maxOutput: Int = DEFAULT_MAX_OUTPUT,
    ): ByteArray {
        val inflater = Inflater()
        try {
            inflater.setInput(src, offset, length)
            val out = ByteArrayOutputStream(minOf(maxOf(length * 4, 256), maxOutput))
            val chunk = ByteArray(8192)
            while (!inflater.finished()) {
                val n = inflater.inflate(chunk)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    throw WireException("truncated zlib stream")
                }
                if (out.size() + n > maxOutput) throw WireException("zlib output exceeds $maxOutput bytes")
                out.write(chunk, 0, n)
            }
            return out.toByteArray()
        } catch (e: DataFormatException) {
            throw WireException("corrupt zlib stream: ${e.message}")
        } finally {
            inflater.end()
        }
    }
}

object Zstd {
    /** [data] is the decoded frame, [consumed] the input bytes it occupied, so trailing fields can be read after it. */
    class Frame(val data: ByteArray, val consumed: Int)

    /**
     * Decodes exactly one frame. Luanti compresses with the streaming API, so frames carry no content size
     * and a one-shot decompress with a known output size cannot be used.
     */
    fun decompressFrame(
        src: ByteArray,
        offset: Int = 0,
        length: Int = src.size - offset,
        maxOutput: Int = DEFAULT_MAX_OUTPUT,
    ): Frame {
        val input = ByteBuffer.allocateDirect(length)
        input.put(src, offset, length).flip()
        var output = ByteBuffer.allocateDirect(minOf(maxOf(length * 4, 4096), maxOutput))
        try {
            ZstdDecompressCtx().use { ctx ->
                while (true) {
                    if (ctx.decompressDirectByteBufferStream(output, input)) break
                    if (output.remaining() == 0) {
                        if (output.capacity() >= maxOutput) throw WireException("zstd output exceeds $maxOutput bytes")
                        val bigger = ByteBuffer.allocateDirect(minOf(output.capacity().toLong() * 2, maxOutput.toLong()).toInt())
                        output.flip()
                        bigger.put(output)
                        output = bigger
                    } else if (input.remaining() == 0) {
                        throw WireException("truncated zstd frame")
                    }
                }
            }
        } catch (e: ZstdException) {
            throw WireException("corrupt zstd frame: ${e.message}")
        }
        output.flip()
        val data = ByteArray(output.remaining())
        output.get(data)
        return Frame(data, input.position())
    }
}
