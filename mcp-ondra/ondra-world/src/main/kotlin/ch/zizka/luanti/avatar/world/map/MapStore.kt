package ch.zizka.luanti.avatar.world.map

import ch.zizka.luanti.avatar.world.geometry.BlockPos
import ch.zizka.luanti.avatar.world.geometry.NodePos
import java.util.concurrent.ConcurrentHashMap

const val NODES_PER_BLOCK = 16 * 16 * 16

data class MapNode(val content: Int, val param1: Int, val param2: Int)

/**
 * One block as BLOCKDATA delivers it: three planar arrays indexed by [NodePos.indexInBlock].
 * Immutable, so readers on other threads never see a half-updated block; a change replaces the whole block.
 */
class MapBlock(
    val pos: BlockPos,
    private val param0: ShortArray,
    private val param1: ByteArray,
    private val param2: ByteArray,
) {
    init {
        require(param0.size == NODES_PER_BLOCK && param1.size == NODES_PER_BLOCK && param2.size == NODES_PER_BLOCK) {
            "a block has $NODES_PER_BLOCK nodes"
        }
    }

    /** Content id at [index] without allocating. */
    fun content(index: Int): Int = param0[index].toInt() and 0xFFFF

    fun node(index: Int) = MapNode(
        param0[index].toInt() and 0xFFFF,
        param1[index].toInt() and 0xFF,
        param2[index].toInt() and 0xFF,
    )

    /** A copy with one node replaced, for ADDNODE and REMOVENODE. */
    fun with(index: Int, node: MapNode) = MapBlock(
        pos,
        param0.copyOf().also { it[index] = node.content.toShort() },
        param1.copyOf().also { it[index] = node.param1.toByte() },
        param2.copyOf().also { it[index] = node.param2.toByte() },
    )
}

/**
 * Blocks received so far. The server only sends blocks inside the camera cone, so a missing block means
 * "unknown", never "air": [node] returns null and path planning must treat that as unexplored.
 */
class MapStore {
    private val blocks = ConcurrentHashMap<BlockPos, MapBlock>()

    val blockCount: Int get() = blocks.size

    fun put(block: MapBlock) {
        blocks[block.pos] = block
    }

    fun block(pos: BlockPos): MapBlock? = blocks[pos]

    fun node(pos: NodePos): MapNode? = blocks[pos.block]?.node(pos.indexInBlock)

    /** Replaces one node; false when its block is not loaded, in which case nothing is stored. */
    fun setNode(pos: NodePos, node: MapNode): Boolean {
        val block = blocks[pos.block] ?: return false
        blocks[pos.block] = block.with(pos.indexInBlock, node)
        return true
    }

    fun clear() = blocks.clear()

    fun blocks(): Collection<MapBlock> = blocks.values

    /** Lowest node y of any loaded block, or null if nothing is loaded. */
    fun lowestLoadedY(): Int? = blocks.keys.minOfOrNull { it.y * 16 }

    /**
     * Loaded nodes within the box of half-width [radius] around [center] whose content id is in [ids], nearest first.
     * Also reports how many of the box's nodes lie in blocks we have not received.
     */
    fun find(ids: Set<Int>, center: NodePos, radius: Int, limit: Int): SearchResult {
        val hits = ArrayList<NodePos>()
        val minB = NodePos(center.x - radius, center.y - radius, center.z - radius).block
        val maxB = NodePos(center.x + radius, center.y + radius, center.z + radius).block
        var unknownBlocks = 0
        var totalBlocks = 0
        for (bx in minB.x..maxB.x) for (by in minB.y..maxB.y) for (bz in minB.z..maxB.z) {
            totalBlocks++
            val block = blocks[BlockPos(bx, by, bz)]
            if (block == null) {
                unknownBlocks++
                continue
            }
            val origin = BlockPos(bx, by, bz).minNode
            for (i in 0 until NODES_PER_BLOCK) {
                if (block.content(i) !in ids) continue
                val p = NodePos(origin.x + i % 16, origin.y + (i / 16) % 16, origin.z + i / 256)
                if (kotlin.math.abs(p.x - center.x) > radius || kotlin.math.abs(p.y - center.y) > radius || kotlin.math.abs(p.z - center.z) > radius) continue
                hits += p
            }
        }
        hits.sortBy { sq(it.x - center.x) + sq(it.y - center.y) + sq(it.z - center.z) }
        return SearchResult(hits.take(limit), hits.size, if (totalBlocks == 0) 0.0 else unknownBlocks.toDouble() / totalBlocks)
    }

    private fun sq(v: Int): Long = v.toLong() * v

    fun drop(pos: BlockPos) {
        blocks.remove(pos)
    }
}

/** [positions] are the nearest [total] matches cut to the caller's limit; [unknownFraction] is the share of searched blocks never received. */
class SearchResult(val positions: List<NodePos>, val total: Int, val unknownFraction: Double)
