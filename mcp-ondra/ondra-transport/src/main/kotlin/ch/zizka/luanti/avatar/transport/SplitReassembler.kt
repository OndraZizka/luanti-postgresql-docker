package ch.zizka.luanti.avatar.transport

import ch.zizka.luanti.avatar.protocol.mtp.MtpBody

/**
 * Collects the chunks of one channel's split messages, keyed by the split sequence number.
 * Stale partial messages are not expired yet; the UDP transport must call [clear] on reconnect.
 */
class SplitReassembler {
    private class Partial(val count: Int) {
        val chunks = arrayOfNulls<ByteArray>(count)
        var received = 0
    }

    private val partials = HashMap<Int, Partial>()

    /** Returns the whole payload when [chunk] completes its message, otherwise null. Duplicates are ignored. */
    fun accept(chunk: MtpBody.Split): ByteArray? {
        require(chunk.chunkCount > 0 && chunk.chunkNum < chunk.chunkCount) { "bad split chunk $chunk" }
        val partial = partials.getOrPut(chunk.seq) { Partial(chunk.chunkCount) }
        require(partial.count == chunk.chunkCount) { "split ${chunk.seq} changed its chunk count" }
        if (partial.chunks[chunk.chunkNum] != null) return null

        partial.chunks[chunk.chunkNum] = chunk.data
        partial.received++
        if (partial.received < partial.count) return null

        partials.remove(chunk.seq)
        val out = ByteArray(partial.chunks.sumOf { it!!.size })
        var offset = 0
        for (part in partial.chunks) {
            part!!.copyInto(out, offset)
            offset += part.size
        }
        return out
    }

    fun clear() = partials.clear()
}
