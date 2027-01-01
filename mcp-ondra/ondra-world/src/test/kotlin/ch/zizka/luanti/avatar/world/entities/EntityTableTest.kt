package ch.zizka.luanti.avatar.world.entities

import ch.zizka.luanti.avatar.protocol.objects.AddedObject
import ch.zizka.luanti.avatar.protocol.objects.ObjectMessage
import ch.zizka.luanti.avatar.protocol.objects.ObjectProperties
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EntityTableTest {
    @Test
    fun `add applies initial messages tracks self and remove clears self id`() {
        val table = EntityTable()
        val self = AddedObject(
            id = 12, type = TYPE_PLAYER, name = "Ada", isPlayer = true,
            position = V3f(1f, 2f, 3f), rotation = V3f(0f, 45f, 0f), hp = 20,
            messages = listOf(ObjectMessage.Properties(ObjectProperties(wieldItem = "test:tool"))),
        )
        val entity = table.add(self, ownName = "Ada", nowMillis = 123)
        assertEquals(12, table.selfId)
        assertEquals(Vec3d(1.0, 2.0, 3.0), entity.position)
        assertEquals(45.0, entity.yawDegrees)
        assertEquals(20, entity.hp)
        assertEquals("test:tool", entity.props.wieldItem)
        assertEquals(123, entity.updatedAtMillis)
        assertEquals(entity, table.remove(12))
        assertNull(table.selfId)
        assertEquals(0, table.size)
    }

    @Test
    fun `message updates position attachment and hit points`() {
        val table = EntityTable()
        table.add(
            AddedObject(3, TYPE_LUAENTITY, "mobs_mc:zombie", false, V3f(0f, 0f, 0f), V3f(0f, 0f, 0f), 20, emptyList()),
            "Ada", 0,
        )
        val moved = table.message(3, ObjectMessage.Position(V3f(5f, 6f, 7f), V3f(1f, 0f, -1f), V3f(0f, 180f, 0f)), 1)!!
        assertEquals(Vec3d(5.0, 6.0, 7.0), moved.position)
        assertEquals(Vec3d(1.0, 0.0, -1.0), moved.velocity)
        assertEquals(180.0, moved.yawDegrees)
        assertEquals(1, moved.updatedAtMillis)
        assertEquals(4, table.message(3, ObjectMessage.Punched(4), 2)!!.hp)
        assertEquals(22, table.message(3, ObjectMessage.AttachTo(22), 3)!!.attachedTo)
        // parent id 0 is how the server says "not attached": such an entity must still be listed by everything that skips riders
        assertNull(table.message(3, ObjectMessage.AttachTo(0), 3)!!.attachedTo)
        assertNull(table.message(999, ObjectMessage.Punched(1), 4))
    }
}
