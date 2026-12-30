package ch.zizka.luanti.avatar.protocol.map

import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import ch.zizka.luanti.avatar.protocol.defs.ItemStack
import com.github.luben.zstd.Zstd
import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BlockDataDecoderTest {
    @Test
    fun `decodes block arrays and node metadata inventory`() {
        val body = blockBody(contentWidth = 2, paramsWidth = 2, withMeta = true)
        val block = BlockDataDecoder.decode(body)
        assertEquals(V3i(-2, 3, 4), block.pos)
        assertEquals(1, block.flags)
        assertTrue(block.isGenerated)
        assertEquals(0x1234, block.param0[0].toInt() and 0xffff)
        assertEquals(4095, block.param0[4095].toInt() and 0xffff)
        assertEquals(0x7f, block.param1[0].toInt() and 0xff)
        assertEquals(0x42, block.param2[4095].toInt() and 0xff)
        val meta = block.meta[513]!!
        assertEquals("Chest", meta.fields["infotext"])
        assertEquals(ItemStack("mcl_core:stone", 12), meta.inventory["main"]!!.slots[0])
        assertEquals(9, meta.inventory["main"]!!.width)
    }

    @Test
    fun `rejects invalid content or parameter widths`() {
        assertFailsWith<WireException> { BlockDataDecoder.decode(blockBody(contentWidth = 1, paramsWidth = 2, withMeta = false)) }
        assertFailsWith<WireException> { BlockDataDecoder.decode(blockBody(contentWidth = 2, paramsWidth = 1, withMeta = false)) }
    }

    @Test
    fun `decodes nodemeta changed from zlib rather than zstd`() {
        val raw = WireWriter().u8(1).u16(1).v3s16(V3i(-4, 5, 6))
            .u32(1).string16("formspec").string32("size[8,8]").u8(0)
            .bytes("EndInventory\n".toByteArray())
            .toByteArray()
        val compressed = ByteArrayOutputStream().also { out ->
            DeflaterOutputStream(out).use { it.write(raw) }
        }.toByteArray()
        val decoded = BlockDataDecoder.decodeMetaChanged(WireReader(WireWriter().bytes32(compressed).toByteArray()))
        assertEquals("size[8,8]", decoded[V3i(-4, 5, 6)]!!.fields["formspec"])
    }

    private fun blockBody(contentWidth: Int, paramsWidth: Int, withMeta: Boolean): ByteArray {
        val raw = WireWriter().u8(1).u16(0xffff).u8(contentWidth).u8(paramsWidth)
        repeat(4096) { i -> raw.u16(if (i == 0) 0x1234 else if (i == 4095) 4095 else 0) }
        repeat(4096) { raw.u8(if (it == 0) 0x7f else 0) }
        repeat(4096) { raw.u8(if (it == 4095) 0x42 else 0) }
        if (withMeta) {
            raw.u8(2).u16(1).u16(513)
                .u32(1).string16("infotext").string32("Chest").u8(0)
                .bytes("List main 2\nWidth 9\nItem mcl_core:stone 12\nEmpty\nEndInventoryList\nEndInventory\n".toByteArray())
        } else {
            raw.u8(0)
        }
        return WireWriter().v3s16(V3i(-2, 3, 4)).bytes(Zstd.compress(raw.toByteArray())).u8(2).toByteArray()
    }
}
