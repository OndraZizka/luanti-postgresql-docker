package ch.zizka.luanti.avatar.skills.impl

import java.math.BigInteger

/**
 * Encoding of the `cube_bitmap` tool: every column of the scanned cube becomes one number (bit i is 1 when the node at
 * `y_min + i` cannot be passed through, 0 when it is air, water, a plant or anything else passable), written in base 62
 * with the digits `0-9a-zA-Z`, padded to a fixed width so the rows can be cut into cells.
 */
object CubeBitmap {
    const val DIGITS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val MAX_DIAMETER = 49

    /** Number of base-62 digits that hold a column of [bits] bits. */
    fun cellWidth(bits: Int): Int {
        val max = BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.ONE)
        var width = 1
        var cap = BigInteger.valueOf(62)
        while (cap <= max) { cap = cap.multiply(BigInteger.valueOf(62)); width++ }
        return width
    }

    /** One column, lowest node first (bit 0), as exactly [width] base-62 digits. */
    fun encodeColumn(solid: BooleanArray, width: Int): String {
        var n = BigInteger.ZERO
        for (i in solid.indices) if (solid[i]) n = n.setBit(i)
        val base = BigInteger.valueOf(62)
        val sb = StringBuilder()
        repeat(width) {
            val (q, r) = n.divideAndRemainder(base)
            sb.append(DIGITS[r.toInt()])
            n = q
        }
        return sb.reverse().toString()
    }

    /** The reverse of [encodeColumn]: bit i of the result is true when the node [i] above the lowest is solid. */
    fun decodeColumn(text: String, bits: Int): BooleanArray {
        var n = BigInteger.ZERO
        val base = BigInteger.valueOf(62)
        for (c in text) n = n.multiply(base).add(BigInteger.valueOf(DIGITS.indexOf(c).toLong()))
        return BooleanArray(bits) { n.testBit(it) }
    }
}
