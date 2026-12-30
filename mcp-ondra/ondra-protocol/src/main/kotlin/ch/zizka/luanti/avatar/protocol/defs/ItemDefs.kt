package ch.zizka.luanti.avatar.protocol.defs

import ch.zizka.luanti.avatar.protocol.compress.Zstd
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader

enum class ItemType { NONE, NODE, CRAFT, TOOL }

/** Dig capabilities of one group: time by level, as `ToolCapabilities` carries them. */
data class GroupCap(val uses: Int, val maxLevel: Int, val times: Map<Int, Float>)

data class ToolCapabilities(
    val fullPunchInterval: Float,
    val maxDropLevel: Int,
    val groupCaps: Map<String, GroupCap>,
    val damageGroups: Map<String, Int>,
)

data class ItemDef(
    val name: String,
    val type: ItemType,
    val stackMax: Int,
    val groups: Map<String, Int>,
    val tool: ToolCapabilities?,
    /** Reach of this item in nodes, or null when the definition did not carry it. */
    val range: Float?,
    val description: String = "",
) {
    fun group(name: String): Int = groups[name] ?: 0
}

class ItemDefs(val items: Map<String, ItemDef>, val aliases: Map<String, String>) {
    fun resolve(name: String): String {
        var n = name
        var hops = 0
        while (hops++ < 8) n = aliases[n] ?: return n
        return n
    }

    operator fun get(name: String): ItemDef? = items[resolve(name)]
}

object ItemDefParser {
    /** [payload] is the command body after the `u16` id: `string32` of a zstd frame. */
    fun parse(payload: WireReader): ItemDefs {
        val data = WireReader(Zstd.decompressFrame(payload.bytes32()).data)
        val version = data.u8()
        if (version != 0) throw WireException("ITEMDEF version $version")
        val items = LinkedHashMap<String, ItemDef>()
        repeat(data.u16()) {
            val def = parseOne(WireReader(data.bytes16()))
            items[def.name] = def
        }
        val aliases = LinkedHashMap<String, String>()
        repeat(data.u16()) { aliases[data.string16()] = data.string16() }
        return ItemDefs(items, aliases)
    }

    internal fun parseOne(r: WireReader): ItemDef {
        r.u8() // version
        val type = ItemType.entries.getOrElse(r.u8()) { ItemType.NONE }
        val name = r.string16()
        val description = r.string16()
        repeat(2) { skipImage(r) }
        r.skip(12) // wield_scale
        val stackMax = r.s16()
        r.u8() // usable
        r.u8() // liquids_pointable
        val toolBlob = r.bytes16()
        val groups = LinkedHashMap<String, Int>()
        repeat(r.u16()) { groups[r.string16()] = r.s16() }
        r.string16() // node_placement_prediction
        repeat(2) {
            r.string16()
            r.skip(12)
        }
        val range = try {
            r.f32()
        } catch (_: WireException) {
            null
        }
        val tool = if (toolBlob.isEmpty()) null else runCatching { parseTool(WireReader(toolBlob)) }.getOrNull()
        return ItemDef(name, type, stackMax, groups, tool, range, description)
    }

    private fun skipImage(r: WireReader) {
        r.string16()
        NodeDefParser.skipAnimation(r)
    }

    internal fun parseTool(r: WireReader): ToolCapabilities {
        r.u8() // version
        val interval = r.f32()
        val maxDrop = r.s16()
        val caps = LinkedHashMap<String, GroupCap>()
        repeat(r.u32().toInt()) {
            val group = r.string16()
            val uses = r.s16()
            val maxLevel = r.s16()
            val times = LinkedHashMap<Int, Float>()
            repeat(r.u32().toInt()) { times[r.s16()] = r.f32() }
            caps[group] = GroupCap(uses, maxLevel, times)
        }
        val damage = LinkedHashMap<String, Int>()
        repeat(r.u32().toInt()) { damage[r.string16()] = r.s16() }
        return ToolCapabilities(interval, maxDrop, caps, damage)
    }
}
