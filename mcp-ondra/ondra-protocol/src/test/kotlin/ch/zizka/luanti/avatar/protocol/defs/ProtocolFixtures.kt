package ch.zizka.luanti.avatar.protocol.defs

import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import com.github.luben.zstd.Zstd

/** Small engine-shaped wire fixtures. Layouts follow docs/02-protocol.md §3 and §4. */
internal object ProtocolFixtures {
    fun nodeDef(
        name: String,
        boxType: Int = 1,
        walkable: Boolean = true,
        groups: Map<String, Int> = mapOf("crumbly" to 2, "oddly_breakable_by_hand" to 1),
        liquid: Int = 0,
    ): ByteArray {
        val w = WireWriter().u8(13).string16(name)
            .u16(groups.size)
        groups.forEach { (key, value) -> w.string16(key).s16(value) }
        w.u8(0).u8(7).u8(4).string16("").f32(1f)
        w.u8(6)
        repeat(12) { tile(w) }
        w.u8(0) // special tiles
            .u8(0).u8(255).u8(128).u8(64).string16("")
            .u8(0).u8(0).u16(0).u32(0)
            .u8(0).u8(1).u8(0).u8(11).u8(1)
            .u8(if (walkable) 1 else 0).u8(0).u8(1).u8(0).u8(0).u8(1)
            .u32(3).u8(liquid).string16("test:flowing").string16("test:source")
            .u8(4).u8(1).u8(8).u8(1).u8(0)
        nodeBox(w, 0)
        nodeBox(w, 0)
        nodeBox(w, boxType)
        repeat(3) { w.string16("").f32(0f).f32(1f).f32(0f) }
        w.u8(0).u8(0).string16("test:after_dig")
            .u8(0).u8(0).u8(6).u8(0).u8(0)
        return w.toByteArray()
    }

    private fun tile(w: WireWriter) {
        // TileDef v6 with HAS_COLOR, HAS_SCALE and HAS_ALIGN_STYLE plus vertical-frame animation.
        w.u8(6).string16("test_tile.png").u8(1).u16(16).u16(32).f32(0.25f)
            .u16(8 or 16 or 32).u8(1).u8(2).u8(3).u8(4).u8(1)
    }

    private fun nodeBox(w: WireWriter, type: Int) {
        w.u8(6).u8(type)
        fun oneBox() {
            w.v3f(V3f(-5f, -5f, -5f)).v3f(V3f(5f, 5f, 5f))
        }
        when (type) {
            0 -> Unit
            1, 3 -> { w.u16(1); oneBox() }
            2 -> repeat(3) { oneBox() }
            4 -> repeat(15) { i -> w.u16(if (i == 0) 1 else 0); if (i == 0) oneBox() }
            else -> error("unsupported node box fixture type $type")
        }
    }

    fun nodeDefPayload(defs: List<Pair<Int, ByteArray>>): ByteArray {
        val body = WireWriter()
        defs.forEach { (id, blob) -> body.u16(id).bytes16(blob) }
        val raw = WireWriter().u8(1).u16(defs.size).bytes32(body.toByteArray()).toByteArray()
        return WireWriter().bytes32(Zstd.compress(raw)).toByteArray()
    }

    fun itemDef(
        name: String = "test:pick",
        description: String = "Test pick",
        stackMax: Int = 1,
        range: Float = 5.5f,
        tool: ByteArray = toolCapabilities(),
    ): ByteArray {
        val w = WireWriter().u8(6).u8(3).string16(name).string16(description)
        repeat(2) { w.string16("").u8(0) } // two ItemImageDef values, empty animation
        w.f32(1f).f32(1f).f32(1f).s16(stackMax).u8(0).u8(0).bytes16(tool)
            .u16(2).string16("pickaxe").s16(1).string16("metal").s16(1)
            .string16("air")
        repeat(2) { w.string16("").f32(0f).f32(1f).f32(0f) }
        return w.f32(range).toByteArray()
    }

    fun toolCapabilities(): ByteArray = WireWriter()
        .u8(5).f32(1.25f).s16(2).u32(1)
        .string16("cracky").s16(30).s16(3).u32(2)
        .s16(1).f32(2.5f).s16(2).f32(1.25f)
        .u32(1).string16("fleshy").s16(4).u16(0)
        .toByteArray()

    fun itemDefPayload(): ByteArray {
        val raw = WireWriter().u8(0).u16(1).bytes16(itemDef())
            .u16(2).string16("test:old_pick").string16("test:pick")
            .string16("test:older_pick").string16("test:old_pick")
            .toByteArray()
        return WireWriter().bytes32(Zstd.compress(raw)).toByteArray()
    }
}
