package ch.zizka.luanti.avatar.protocol.objects

import ch.zizka.luanti.avatar.protocol.command.ObjectsAddRemove
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ActiveObjectDecoderTest {
    @Test
    fun `add remove properties and wield item are decoded`() {
        val props = properties()
        val propertiesMessage = WireWriter().u8(0).bytes(props).toByteArray()
        val init = WireWriter().u8(1).string16("mobs_mc:zombie").u8(0).u16(41)
            .v3f(V3f(10f, 20f, 30f)).v3f(V3f(0f, 90f, 0f)).u16(17).u8(1)
            .bytes32(propertiesMessage).toByteArray()
        val packet = WireWriter().u16(1).u16(9).u16(1).u16(41).u8(7).bytes32(init).toByteArray()
        val decoded = ActiveObjectDecoder.addRemove(WireReader(packet))
        assertEquals(listOf(9), decoded.removed)
        val entity = decoded.added.single()
        assertEquals(41, entity.id)
        assertEquals(7, entity.type)
        assertEquals("mobs_mc:zombie", entity.name)
        assertEquals(V3f(1f, 2f, 3f), entity.position)
        assertEquals(90f, entity.rotation.y)
        assertEquals(17, entity.hp)
        val propsMessage = assertIs<ObjectMessage.Properties>(entity.messages.single())
        assertEquals(20, propsMessage.props.hpMax)
        assertEquals("mesh", propsMessage.props.visual)
        assertEquals("mcl_tools:pick_iron", propsMessage.props.wieldItem)
        assertEquals(1.62f, propsMessage.props.eyeHeight)
    }

    @Test
    fun `messages scale position velocity and parse punched attach and physics`() {
        val position = WireWriter().u8(1)
            .v3f(V3f(20f, 30f, 40f)).v3f(V3f(10f, 0f, -10f)).v3f(V3f(0f, 0f, 0f))
            .v3f(V3f(0f, 180f, 0f)).u8(0).u8(0).f32(0.1f).toByteArray()
        val messages = WireWriter()
            .u16(2).bytes16(position)
            .u16(2).bytes16(WireWriter().u8(4).u16(7).toByteArray())
            .u16(2).bytes16(WireWriter().u8(8).s16(-1).string16("").v3f(V3f(0f, 0f, 0f)).v3f(V3f(0f, 0f, 0f)).toByteArray())
            .u16(2).bytes16(WireWriter().u8(9).f32(1.5f).f32(0.75f).f32(0.5f).u8(1).u8(0).toByteArray())
            .toByteArray()
        val decoded = ActiveObjectDecoder.messages(WireReader(messages)).messages
        assertEquals(4, decoded.size)
        val moved = assertIs<ObjectMessage.Position>(decoded[0].second)
        assertEquals(V3f(2f, 3f, 4f), moved.pos)
        assertEquals(V3f(1f, 0f, -1f), moved.velocity)
        assertEquals(180f, moved.rotation.y)
        assertEquals(ObjectMessage.Punched(7), decoded[1].second)
        assertEquals(ObjectMessage.AttachTo(-1), decoded[2].second)
        assertEquals(ObjectMessage.PhysicsOverride(1.5f, 0.75f, 0.5f), decoded[3].second)
    }

    private fun properties(): ByteArray {
        val w = WireWriter().u8(4).u16(20).u8(1).f32(0f)
            .v3f(V3f(-0.3f, -0.5f, -0.3f)).v3f(V3f(0.3f, 0.5f, 0.3f))
            .v3f(V3f(-0.5f, -0.5f, -0.5f)).v3f(V3f(0.5f, 0.5f, 0.5f))
            .u8(0).string16("mesh").v3f(V3f(1f, 1f, 1f))
            .u16(1).string16("zombie.png").s16(1).s16(1).s16(0).s16(0)
            .u8(1).u8(1).f32(0f).string16("mesh.obj")
            .u16(1).u32(0xffffffffL).u8(1).f32(0.5f).u8(0).f32(0f).u8(1)
            .string16("Zombie").u32(0xffffffffL).f32(0f).string16("Info")
            .string16("mcl_tools:pick_iron").u8(0).u16(10).f32(1.62f)
        return w.toByteArray()
    }
}
