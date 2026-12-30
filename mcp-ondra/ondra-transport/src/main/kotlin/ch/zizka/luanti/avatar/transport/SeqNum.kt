package ch.zizka.luanti.avatar.transport

/** `u16` sequence numbers on a ring, shared by reliable packets and split messages. */
object SeqNum {
    fun next(seq: Int): Int = (seq + 1) and 0xFFFF

    /** Signed distance from [from] to [to]: positive when [to] is ahead of [from]. */
    fun distance(from: Int, to: Int): Int = ((to - from) shl 16) shr 16

    fun isNewer(candidate: Int, than: Int): Boolean = distance(than, candidate) > 0
}
