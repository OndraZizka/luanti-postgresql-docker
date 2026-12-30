package ch.zizka.luanti.avatar.protocol.map

import ch.zizka.luanti.avatar.protocol.compress.Zstd
import ch.zizka.luanti.avatar.protocol.compress.Zlib
import ch.zizka.luanti.avatar.protocol.defs.InventoryData
import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader

const val NODES_IN_BLOCK = 4096

/** Metadata of one node: its string fields and its inventory (chests, furnaces). */
data class NodeMeta(val fields: Map<String, String>, val inventory: InventoryData)

/** BLOCKDATA after decompression. [meta] is keyed by the node's index in the block (`z*256 + y*16 + x`). */
class DecodedBlock(
    val pos: V3i,
    val flags: Int,
    val param0: ShortArray,
    val param1: ByteArray,
    val param2: ByteArray,
    val meta: Map<Int, NodeMeta>,
) {
    val isGenerated: Boolean get() = flags and 0x08 == 0
}

object BlockDataDecoder {
    /** [body] is the command body after the id: `v3s16 pos`, a zstd frame, `u8 network version`. */
    fun decode(body: ByteArray): DecodedBlock {
        val r = WireReader(body)
        val pos = r.v3s16()
        val frame = Zstd.decompressFrame(body, r.position, body.size - r.position)
        return parseBlock(pos, WireReader(frame.data))
    }

    internal fun parseBlock(pos: V3i, d: WireReader): DecodedBlock {
        val flags = d.u8()
        d.u16() // lighting_complete
        val contentWidth = d.u8()
        val paramsWidth = d.u8()
        if (contentWidth != 2 || paramsWidth != 2) throw WireException("block widths $contentWidth/$paramsWidth")
        val p0 = ShortArray(NODES_IN_BLOCK) { d.u16().toShort() }
        val p1 = d.bytes(NODES_IN_BLOCK)
        val p2 = d.bytes(NODES_IN_BLOCK)
        val meta = if (d.remaining > 0) parseMeta(d) else emptyMap()
        return DecodedBlock(pos, flags, p0, p1, p2, meta)
    }

    internal fun parseMeta(d: WireReader): Map<Int, NodeMeta> {
        val version = d.u8()
        if (version == 0) return emptyMap()
        if (version != 2) throw WireException("node metadata version $version")
        val out = LinkedHashMap<Int, NodeMeta>()
        repeat(d.u16()) {
            val index = d.u16()
            out[index] = readMeta(d)
        }
        return out
    }

    /** One metadata entry: variables, then the inventory text up to `EndInventory`. */
    internal fun readMeta(d: WireReader): NodeMeta {
        val fields = LinkedHashMap<String, String>()
        repeat(d.u32().toInt()) {
            val key = d.string16()
            val value = d.string32()
            d.u8() // private flag
            fields[key] = value
        }
        return NodeMeta(fields, InventoryData.parse(readInventoryText(d)))
    }

    private fun readInventoryText(d: WireReader): String {
        val sb = StringBuilder()
        while (d.remaining > 0) {
            val line = StringBuilder()
            while (d.remaining > 0) {
                val c = d.u8()
                if (c == '\n'.code) break
                line.append(c.toChar())
            }
            if (line.toString() == "EndInventory") break
            sb.append(line).append('\n')
        }
        return sb.toString()
    }

    /** NODEMETA_CHANGED: `string32` of zlib data, then entries keyed by absolute position. */
    fun decodeMetaChanged(body: WireReader): Map<V3i, NodeMeta> {
        val d = WireReader(Zlib.decompress(body.bytes32()))
        val version = d.u8()
        if (version == 0) return emptyMap()
        val out = LinkedHashMap<V3i, NodeMeta>()
        repeat(d.u16()) {
            val pos = d.v3s16()
            out[pos] = readMeta(d)
        }
        return out
    }
}
