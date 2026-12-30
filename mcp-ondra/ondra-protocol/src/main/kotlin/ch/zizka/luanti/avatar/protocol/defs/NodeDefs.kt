package ch.zizka.luanti.avatar.protocol.defs

import ch.zizka.luanti.avatar.protocol.Versions
import ch.zizka.luanti.avatar.protocol.compress.Zstd
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import org.slf4j.LoggerFactory

/** Axis-aligned box in node units relative to the node centre (a full node is -0.5 .. +0.5). */
data class Box(val minX: Double, val minY: Double, val minZ: Double, val maxX: Double, val maxY: Double, val maxZ: Double) {
    companion object {
        val FULL = Box(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5)
    }
}

enum class Pointability { POINTABLE, NOT_POINTABLE, BLOCKING }

enum class LiquidType { NONE, FLOWING, SOURCE }

/** The parts of `ContentFeatures` the avatar acts on; visuals and sounds are parsed past and dropped. */
data class NodeDef(
    val id: Int,
    val name: String,
    val groups: Map<String, Int> = emptyMap(),
    val paramType2: Int = 0,
    val drawType: Int = 0,
    val lightSource: Int = 0,
    val walkable: Boolean = false,
    val pointable: Pointability = Pointability.POINTABLE,
    val diggable: Boolean = true,
    val climbable: Boolean = false,
    val buildableTo: Boolean = false,
    val rightClickable: Boolean = false,
    val damagePerSecond: Int = 0,
    val liquidType: LiquidType = LiquidType.NONE,
    val liquidViscosity: Int = 0,
    val drowning: Int = 0,
    val floodable: Boolean = false,
    /** Collision shape in node units; empty means nothing to collide with. */
    val collisionBoxes: List<Box> = emptyList(),
    val digPrediction: String = "air",
    val moveResistance: Int = 0,
) {
    fun group(name: String): Int = groups[name] ?: 0

    val isLiquid: Boolean get() = liquidType != LiquidType.NONE
    val isAir: Boolean get() = name == "air"
}

/** NODEDEF (0x3A). */
object NodeDefParser {
    private val log = LoggerFactory.getLogger(NodeDefParser::class.java)

    const val AIR = 126
    const val IGNORE = 127
    const val UNKNOWN = 125

    /** The three ids the server never sends. Air is walkable-through and buildable-to; ignore is solid until known. */
    fun builtins(): List<NodeDef> = listOf(
        NodeDef(AIR, "air", walkable = false, pointable = Pointability.NOT_POINTABLE, diggable = false, buildableTo = true, drawType = 1),
        NodeDef(IGNORE, "ignore", walkable = false, pointable = Pointability.NOT_POINTABLE, diggable = false, buildableTo = true),
        NodeDef(UNKNOWN, "unknown", walkable = true, collisionBoxes = listOf(Box.FULL)),
    )

    /** [payload] is the command body after the `u16` id: `string32` of a zstd frame. */
    fun parse(payload: WireReader): List<NodeDef> {
        val compressed = payload.bytes32()
        val data = WireReader(Zstd.decompressFrame(compressed).data)
        val version = data.u8()
        if (version != 1) throw WireException("NODEDEF version $version")
        val count = data.u16()
        val body = WireReader(data.bytes32())
        val out = ArrayList<NodeDef>(count)
        repeat(count) {
            val id = body.u16()
            val blob = body.bytes16()
            try {
                out += parseOne(id, WireReader(blob))
            } catch (e: WireException) {
                log.warn("node {} did not parse ({}); treating as a plain solid block", id, e.message)
                out += NodeDef(id, "unparsed:$id", walkable = true, collisionBoxes = listOf(Box.FULL))
            }
        }
        return out
    }

    internal fun parseOne(id: Int, r: WireReader): NodeDef {
        r.u8() // version
        val name = r.string16()
        val groups = readGroups(r)
        r.u8()
        val paramType2 = r.u8()
        val drawType = r.u8()
        r.string16() // mesh
        r.f32() // visual_scale
        require6(r.u8())
        repeat(12) { skipTile(r) }
        val special = r.u8()
        repeat(special) { skipTile(r) }
        r.u8() // alpha legacy
        r.skip(3) // colour
        r.string16() // palette
        r.u8() // waving
        r.u8() // connect_sides
        r.skip(r.u16() * 2) // connects_to_ids
        r.u32() // post effect colour
        r.u8() // leveled
        r.u8() // light_propagates
        r.u8() // sunlight_propagates
        val lightSource = r.u8()
        r.u8() // is_ground_content
        val walkable = r.u8() != 0
        val pointable = when (r.u8()) {
            0 -> Pointability.POINTABLE
            1 -> Pointability.NOT_POINTABLE
            else -> Pointability.BLOCKING
        }
        val diggable = r.u8() != 0
        val climbable = r.u8() != 0
        val buildableTo = r.u8() != 0
        val rightClickable = r.u8() != 0
        val damage = r.u32().toInt()
        val liquid = LiquidType.entries.getOrElse(r.u8()) { LiquidType.NONE }
        r.string16()
        r.string16()
        val viscosity = r.u8()
        r.u8() // renewable
        r.u8() // range
        val drowning = r.u8()
        val floodable = r.u8() != 0
        readNodeBox(r) // node_box
        readNodeBox(r) // selection_box
        val collision = readNodeBox(r)
        repeat(3) { skipSound(r) }
        r.u8()
        r.u8()
        val prediction = r.string16()
        r.u8() // leveled_max
        r.u8() // alpha
        val moveResistance = r.u8()
        r.u8() // liquid_move_physics
        r.u8() // post_effect_color_shaded
        return NodeDef(
            id, name, groups, paramType2, drawType, lightSource, walkable, pointable, diggable, climbable, buildableTo,
            rightClickable, damage, liquid, viscosity, drowning, floodable,
            if (walkable) collision else emptyList(), prediction.ifEmpty { "air" }, moveResistance,
        )
    }

    private fun require6(n: Int) {
        if (n != 6) throw WireException("tile count $n")
    }

    private fun readGroups(r: WireReader): Map<String, Int> {
        val n = r.u16()
        val m = LinkedHashMap<String, Int>(n)
        repeat(n) { m[r.string16()] = r.s16() }
        return m
    }

    private fun skipTile(r: WireReader) {
        r.u8()
        r.string16()
        skipAnimation(r)
        val flags = r.u16()
        if (flags and 8 != 0) r.skip(3)
        if (flags and 16 != 0) r.skip(1)
        if (flags and 32 != 0) r.skip(1)
    }

    internal fun skipAnimation(r: WireReader) {
        when (r.u8()) {
            1 -> r.skip(2 + 2 + 4)
            2 -> r.skip(1 + 1 + 4)
        }
    }

    private fun skipSound(r: WireReader) {
        r.string16()
        r.skip(12)
    }

    private fun box(r: WireReader): Box {
        val a = r.v3f()
        val b = r.v3f()
        val s = Versions.BS.toDouble()
        return Box(
            minOf(a.x, b.x) / s, minOf(a.y, b.y) / s, minOf(a.z, b.z) / s,
            maxOf(a.x, b.x) / s, maxOf(a.y, b.y) / s, maxOf(a.z, b.z) / s,
        )
    }

    private fun boxes(r: WireReader): List<Box> = List(r.u16()) { box(r) }

    /** Collision shape of a node box. Wall-mounted boxes depend on param2, so the side box is used as an approximation. */
    private fun readNodeBox(r: WireReader): List<Box> {
        r.u8() // version
        return when (val type = r.u8()) {
            0 -> listOf(Box.FULL)
            1, 3 -> boxes(r)
            2 -> {
                box(r)
                box(r)
                listOf(box(r))
            }
            4 -> {
                val fixed = boxes(r)
                repeat(14) { boxes(r) }
                fixed
            }
            else -> throw WireException("node box type $type")
        }
    }
}
