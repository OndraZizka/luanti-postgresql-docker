package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class ToServerCommandsTest {
    @Test
    fun `all implemented command encoders match protocol 54 wire layouts`() {
        val pose = PlayerPose(
            x = 1.25, y = -2.0, z = 3.5,
            vx = 0.1, vy = -0.2, vz = 0.3,
            pitchDegrees = 12.34, yawDegrees = -90.12,
            keys = 0x125, fovByte = 255, wantedRangeBlocks = 9,
            movementSpeed = 0.75f, movementDirection = 1.25f,
        )
        val poseBytes = WireWriter()
            .v3s32(V3i(1250, -2000, 3500)).v3s32(V3i(100, -200, 300))
            .s32(1234).s32(-9012).u32(0x125).u8(255).u8(9).u8(0).f32(0.75f).f32(1.25f)
            .toByteArray()
        val pointed = WireWriter().u8(0).u8(1).v3s16(V3i(1, 2, 3)).v3s16(V3i(1, 3, 3)).toByteArray()
        val commands = listOf(
            ClientInit("Ada") to WireWriter().u16(ToServer.INIT.id).u8(29).u16(0).u16(54).u16(54).string16("Ada").toByteArray(),
            SrpBytesA(byteArrayOf(1, 2, 3), true) to WireWriter().u16(ToServer.SRP_BYTES_A.id).bytes16(byteArrayOf(1, 2, 3)).u8(1).toByteArray(),
            SrpBytesA(byteArrayOf(4), false) to WireWriter().u16(ToServer.SRP_BYTES_A.id).bytes16(byteArrayOf(4)).u8(0).toByteArray(),
            SrpBytesM(byteArrayOf(8, 9)) to WireWriter().u16(ToServer.SRP_BYTES_M.id).bytes16(byteArrayOf(8, 9)).toByteArray(),
            FirstSrp(byteArrayOf(1), byteArrayOf(2, 3), true) to WireWriter().u16(ToServer.FIRST_SRP.id).bytes16(byteArrayOf(1)).bytes16(byteArrayOf(2, 3)).u8(1).toByteArray(),
            Init2("fr") to WireWriter().u16(ToServer.INIT2.id).string16("fr").toByteArray(),
            RequestMedia(listOf("a.png", "b.ogg")) to WireWriter().u16(ToServer.REQUEST_MEDIA.id).u16(2).string16("a.png").string16("b.ogg").toByteArray(),
            ClientReady(5, 18, 1, "test-client") to WireWriter().u16(ToServer.CLIENT_READY.id).u8(5).u8(18).u8(1).u8(0).string16("test-client").u16(8).toByteArray(),
            PlayerPos(pose) to WireWriter().u16(ToServer.PLAYERPOS.id).bytes(poseBytes).toByteArray(),
            Interact(InteractAction.PLACE, 2, PointedThing.Node(V3i(1, 2, 3), V3i(1, 3, 3)), pose) to
                WireWriter().u16(ToServer.INTERACT.id).u8(3).u16(2).bytes32(pointed).bytes(poseBytes).toByteArray(),
            GotBlocks(listOf(V3i(1, -2, 3))) to WireWriter().u16(ToServer.GOTBLOCKS.id).u8(1).v3s16(V3i(1, -2, 3)).toByteArray(),
            DeletedBlocks(listOf(V3i(4, 5, 6), V3i(-1, -2, -3))) to WireWriter().u16(ToServer.DELETEDBLOCKS.id).u8(2)
                .v3s16(V3i(4, 5, 6)).v3s16(V3i(-1, -2, -3)).toByteArray(),
            SendChat("hi 🌎") to WireWriter().u16(ToServer.CHAT_MESSAGE.id).wstring16("hi 🌎").toByteArray(),
            InventoryAction("Move 1 current_player main 0 current_player main 1") to WireWriter().u16(ToServer.INVENTORY_ACTION.id)
                .bytes("Move 1 current_player main 0 current_player main 1".toByteArray()).toByteArray(),
            PlayerItem(7) to WireWriter().u16(ToServer.PLAYERITEM.id).u16(7).toByteArray(),
            ReportDamage(13) to WireWriter().u16(ToServer.DAMAGE.id).u16(13).toByteArray(),
            InventoryFields("__builtin:death", mapOf("quit" to "true")) to WireWriter().u16(ToServer.INVENTORY_FIELDS.id)
                .string16("__builtin:death").u16(1).string16("quit").string32("true").toByteArray(),
            NodeMetaFields(V3i(-5, 4, 3), "formspec", mapOf("text" to "hello")) to WireWriter().u16(ToServer.NODEMETA_FIELDS.id)
                .v3s16(V3i(-5, 4, 3)).string16("formspec").u16(1).string16("text").string32("hello").toByteArray(),
        )
        commands.forEach { (command, expected) -> assertContentEquals(expected, command.encode(), command.id.name) }

        assertContentEquals(WireWriter().u8(0).u8(0).toByteArray(), PointedThing.Nothing.encode())
        assertContentEquals(WireWriter().u8(0).u8(2).u16(34).toByteArray(), PointedThing.Entity(34).encode())
    }

    @Test
    fun `route table matches the engine opcode channels and reliability`() {
        val channelOneReliable = setOf(
            ToServer.INIT2, ToServer.REQUEST_MEDIA, ToServer.CLIENT_READY,
            ToServer.FIRST_SRP, ToServer.SRP_BYTES_A, ToServer.SRP_BYTES_M,
        )
        val channelTwoReliable = setOf(
            ToServer.GOTBLOCKS, ToServer.DELETEDBLOCKS, ToServer.REMOVED_SOUNDS,
            ToServer.HAVE_MEDIA, ToServer.UPDATE_CLIENT_INFO,
        )
        ToServer.entries.forEach { command ->
            val expected = when {
                command == ToServer.INIT -> Route(1, false)
                command in channelOneReliable -> Route(1, true)
                command == ToServer.PLAYERPOS -> Route(0, false)
                command in channelTwoReliable -> Route(2, true)
                else -> Route(0, true)
            }
            assertEquals(expected, command.route(), command.name)
        }
    }
}
