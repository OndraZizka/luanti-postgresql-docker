package ch.zizka.luanti.avatar.mcp

import ch.zizka.luanti.avatar.world.geometry.NodePos

/**
 * Notices digging node by node along a line (up, down or sideways) and column_below calls of one or two blocks, and answers with a concrete
 * `dig_region` / `column_below` suggestion with coordinates: a general reminder was shown 23 times to a bot that dug 22 single nodes.
 */
internal class DigPatterns(private val now: () -> Long = System::currentTimeMillis) {
    private val digs = ArrayDeque<Pair<NodePos, Long>>()
    private val columns = ArrayDeque<Long>()

    /** Records a single dig; returns a suggestion when the last three digs were adjacent nodes in a straight line. */
    @Synchronized
    fun dug(pos: NodePos): String? {
        val t = now()
        digs.addLast(pos to t)
        while (digs.size > 3 || (digs.isNotEmpty() && t - digs.first().second > WINDOW_MILLIS)) digs.removeFirst()
        if (digs.size < 3) return null
        val (a, b, c) = digs.map { it.first }
        val dx = b.x - a.x; val dy = b.y - a.y; val dz = b.z - a.z
        if (kotlin.math.abs(dx) + kotlin.math.abs(dy) + kotlin.math.abs(dz) != 1) return null
        if (c.x - b.x != dx || c.y - b.y != dy || c.z - b.z != dz) return null
        val n = LENGTH
        val e = NodePos(c.x + dx * n, c.y + dy * n, c.z + dz * n)
        val from = NodePos(c.x + dx, c.y + dy, c.z + dz)
        return "you are digging node by node in a line: dig the next $n in one call: dig_region x1=${from.x} y1=${from.y} z1=${from.z} x2=${e.x} y2=${e.y} z2=${e.z}" +
            (if (dy > 0) ", then column_below height=4 to rise into the shaft (repeat)" else "")
    }

    /** Records a column_below call of [height]; returns a suggestion when short columns come one after another. [feet] is the avatar's feet cell. */
    @Synchronized
    fun column(height: Int, feet: NodePos): String? {
        val t = now()
        if (height > 2) { columns.clear(); return null }
        columns.addLast(t)
        while (columns.isNotEmpty() && t - columns.first() > 180_000L) columns.removeFirst()
        if (columns.size < 3) return null
        return "short columns one after another are slow: dig the shaft above you in ONE call, dig_region x1=${feet.x} y1=${feet.y + 2} z1=${feet.z} " +
            "x2=${feet.x} y2=${feet.y + 5} z2=${feet.z} (about 4 nodes, tool per node), then column_below height=4; repeat"
    }

    companion object {
        const val WINDOW_MILLIS = 90_000L
        const val LENGTH = 4
    }
}
