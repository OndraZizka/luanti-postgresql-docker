package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import java.io.ByteArrayOutputStream
import java.util.zip.DeflaterOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ToClientDecoderTest {
    @Test
    fun `decodes player state chat lists inventory and movement`() {
        assertEquals(Hp(15, true), decode(ToClient.HP, WireWriter().u16(15).u8(1)))
        assertEquals(Breath(8), decode(ToClient.BREATH, WireWriter().u16(8)))
        assertEquals(
            MovePlayer(V3f(1.25f, -2f, 3f), 12.5f, 90f),
            decode(ToClient.MOVE_PLAYER, WireWriter().v3f(V3f(1.25f, -2f, 3f)).f32(12.5f).f32(90f)),
        )
        val chat = WireWriter().u8(1).u8(2).wstring16("Émile").wstring16("hello 🌎").u64(123456L)
        assertEquals(ChatMessage(2, "Émile", "hello 🌎", 123456L), decode(ToClient.CHAT_MESSAGE, chat))
        val privs = WireWriter().u16(2).string16("interact").string16("shout")
        assertEquals(Privileges(setOf("interact", "shout")), decode(ToClient.PRIVILEGES, privs))
        val players = WireWriter().u8(1).u16(2).string16("OndraBot").string16("Ada")
        assertEquals(PlayerList(1, listOf("OndraBot", "Ada")), decode(ToClient.UPDATE_PLAYER_LIST, players))
        val inventoryText = "List main 1\nEmpty\nEndInventoryList\nEndInventory\n"
        assertEquals(InventoryUpdate(inventoryText), decode(
            ToClient.INVENTORY, WireWriter().string32(inventoryText).u8(0),
        ))
        val movementValues = (1..12).map { it.toFloat() }
        val movement = movementValues.fold(WireWriter()) { writer, value -> writer.f32(value) }
        assertEquals(
            MovementParams(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f),
            decode(ToClient.MOVEMENT, movement),
        )
    }

    @Test
    fun `decodes node changes and hotbar hud parameter`() {
        assertEquals(
            NodeChange(-1, 2, 3, 400, 5, 6, false),
            decode(ToClient.ADDNODE, WireWriter().v3s16(V3i(-1, 2, 3)).u16(400).u8(5).u8(6)),
        )
        assertEquals(NodeChange(4, 5, 6, 0, 0, 0, true),
            decode(ToClient.REMOVENODE, WireWriter().v3s16(V3i(4, 5, 6))))
        val hud = assertIs<HudParam>(decode(ToClient.HUD_SET_PARAM, WireWriter().u16(1).bytes16(byteArrayOf(0, 0, 0, 8))))
        assertEquals(1, hud.param)
        assertEquals(listOf<Byte>(0, 0, 0, 8), hud.value.toList())
    }

    @Test
    fun `nodemeta changed uses zlib and absolute coordinates`() {
        val raw = WireWriter().u8(1).u16(1).v3s16(V3i(7, -8, 9))
            .u32(1).string16("owner").string32("Ada").u8(1)
            .bytes("EndInventory\n".toByteArray()).toByteArray()
        val compressed = ByteArrayOutputStream().also { out ->
            DeflaterOutputStream(out).use { it.write(raw) }
        }.toByteArray()
        val decoded = decode(ToClient.NODEMETA_CHANGED, WireWriter().bytes32(compressed))
        val metas = assertIs<NodeMetaChanged>(decoded).metas
        assertEquals("Ada", metas[V3i(7, -8, 9)]!!.fields["owner"])
    }

    private fun decode(id: ToClient, body: WireWriter): ToClientCommand =
        ToClientDecoder.decode(WireWriter().u16(id.id).bytes(body.toByteArray()).toByteArray())
}
