package ch.zizka.luanti.avatar.world.geometry

import ch.zizka.luanti.avatar.protocol.Versions
import kotlin.math.floor

private const val BLOCK = Versions.MAP_BLOCKSIZE

/** Continuous position in node units (the wire's BS multiplier is already divided out). */
data class Vec3d(val x: Double, val y: Double, val z: Double) {
    /** The node whose cube contains this point. Node centres sit on integer coordinates, hence the rounding. */
    fun toNodePos() = NodePos(nodeCoord(x), nodeCoord(y), nodeCoord(z))

    companion object {
        val ZERO = Vec3d(0.0, 0.0, 0.0)

        /** From wire units, where one node is [Versions.BS] long. */
        fun fromWire(x: Float, y: Float, z: Float) =
            Vec3d(x / Versions.BS.toDouble(), y / Versions.BS.toDouble(), z / Versions.BS.toDouble())
    }
}

/** Rounds half away from zero, like the engine's `floatToInt(f, BS)`. */
private fun nodeCoord(v: Double): Int = if (v >= 0) floor(v + 0.5).toInt() else -floor(-v + 0.5).toInt()

/** A node in world coordinates. */
data class NodePos(val x: Int, val y: Int, val z: Int) {
    val block: BlockPos get() = BlockPos(Math.floorDiv(x, BLOCK), Math.floorDiv(y, BLOCK), Math.floorDiv(z, BLOCK))

    /** Index into a block's arrays: `z*256 + y*16 + x`, each coordinate taken modulo 16. */
    val indexInBlock: Int
        get() = (Math.floorMod(z, BLOCK) * BLOCK + Math.floorMod(y, BLOCK)) * BLOCK + Math.floorMod(x, BLOCK)

    fun offset(dx: Int, dy: Int, dz: Int) = NodePos(x + dx, y + dy, z + dz)
}

/** A 16x16x16 block in block coordinates, the unit the server sends. */
data class BlockPos(val x: Int, val y: Int, val z: Int) {
    val minNode: NodePos get() = NodePos(x * BLOCK, y * BLOCK, z * BLOCK)
}
