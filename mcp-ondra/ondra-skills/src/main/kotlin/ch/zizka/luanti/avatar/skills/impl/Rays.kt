package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.protocol.defs.Pointability
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/** Result of walking a ray through the voxel grid: the first pointable node and the cell the ray came from. */
data class RayHit(val node: NodePos, val before: NodePos, val distance: Double)

object Rays {
    /**
     * Walks from [from] to [to] (node units, cells centred on integers) and returns the first cell for which
     * [blocks] is true, with the previous cell, or null when the segment is clear. Unknown cells block.
     */
    fun cast(from: Vec3d, to: Vec3d, blocks: (NodePos) -> Boolean): RayHit? {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val dz = to.z - from.z
        val length = sqrt(dx * dx + dy * dy + dz * dz)
        if (length < 1e-9) return null
        // shift so that cell (i) spans [i, i+1)
        val ox = from.x + 0.5
        val oy = from.y + 0.5
        val oz = from.z + 0.5
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()
        val stepX = if (dx > 0) 1 else -1
        val stepY = if (dy > 0) 1 else -1
        val stepZ = if (dz > 0) 1 else -1
        val tDeltaX = if (dx == 0.0) Double.MAX_VALUE else abs(1.0 / dx)
        val tDeltaY = if (dy == 0.0) Double.MAX_VALUE else abs(1.0 / dy)
        val tDeltaZ = if (dz == 0.0) Double.MAX_VALUE else abs(1.0 / dz)
        var tMaxX = if (dx == 0.0) Double.MAX_VALUE else (if (dx > 0) (x + 1 - ox) else (ox - x)) * tDeltaX
        var tMaxY = if (dy == 0.0) Double.MAX_VALUE else (if (dy > 0) (y + 1 - oy) else (oy - y)) * tDeltaY
        var tMaxZ = if (dz == 0.0) Double.MAX_VALUE else (if (dz > 0) (z + 1 - oz) else (oz - z)) * tDeltaZ
        var before = NodePos(x, y, z)
        var travelled = 0.0
        var guard = 0
        while (travelled <= 1.0 && guard++ < 512) {
            val here = NodePos(x, y, z)
            if (here != before || guard == 1) {
                if (blocks(here)) return RayHit(here, before, travelled * length)
            }
            before = here
            when {
                tMaxX <= tMaxY && tMaxX <= tMaxZ -> { travelled = tMaxX; tMaxX += tDeltaX; x += stepX }
                tMaxY <= tMaxZ -> { travelled = tMaxY; tMaxY += tDeltaY; y += stepY }
                else -> { travelled = tMaxZ; tMaxZ += tDeltaZ; z += stepZ }
            }
        }
        return null
    }

    /** Pointable, solid-enough nodes stop a dig or place ray; liquids and air do not. */
    fun pointableBlocks(live: Live): (NodePos) -> Boolean = { p ->
        val raw = live.session.map.node(p)
        if (raw == null) true else live.data.nodes[raw.content]?.let { it.pointable == Pointability.POINTABLE && !it.isAir && !it.isLiquid } ?: true
    }
}
