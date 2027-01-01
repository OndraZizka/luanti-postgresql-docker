package ch.zizka.luanti.avatar.skills.impl

/**
 * Encoding of the `area_heightmap` tool: one character per x/z column, the height of the ground relative to where the avatar stands.
 * `0` is the same height, `A`..`Z` are 1..26 higher, `a`..`z` are 1..26 lower; `?` marks a column that is not loaded or has no ground in range.
 */
object HeightMap {
    const val MAX_DIAMETER = 99
    const val MAX_DELTA = 26
    const val UNKNOWN = '?'

    fun char(delta: Int): Char = when {
        delta == 0 -> '0'
        delta > 0 -> 'A' + (delta.coerceAtMost(MAX_DELTA) - 1)
        else -> 'a' + ((-delta).coerceAtMost(MAX_DELTA) - 1)
    }

    /** The reverse of [char]; null for [UNKNOWN]. */
    fun delta(c: Char): Int? = when (c) {
        '0' -> 0
        in 'A'..'Z' -> c - 'A' + 1
        in 'a'..'z' -> -(c - 'a' + 1)
        else -> null
    }
}
