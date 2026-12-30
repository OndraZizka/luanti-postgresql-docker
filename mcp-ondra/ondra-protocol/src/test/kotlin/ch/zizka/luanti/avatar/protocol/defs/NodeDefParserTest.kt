package ch.zizka.luanti.avatar.protocol.defs

import ch.zizka.luanti.avatar.protocol.wire.WireReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NodeDefParserTest {
    @Test
    fun `parses supported fields and every collision node box shape`() {
        val defs = NodeDefParser.parse(WireReader(ProtocolFixtures.nodeDefPayload(
            (0..4).map { type -> (10 + type) to ProtocolFixtures.nodeDef("test:box_$type", boxType = type) },
        )))
        assertEquals(5, defs.size)
        defs.forEachIndexed { index, def ->
            assertEquals("test:box_$index", def.name)
            assertEquals(2, def.group("crumbly"))
            assertEquals(1, def.group("oddly_breakable_by_hand"))
            assertEquals(7, def.paramType2)
            assertEquals(4, def.drawType)
            assertEquals(11, def.lightSource)
            assertTrue(def.walkable)
            assertEquals(Pointability.POINTABLE, def.pointable)
            assertEquals(3, def.damagePerSecond)
            assertEquals("test:after_dig", def.digPrediction)
            assertEquals(6, def.moveResistance)
            assertEquals(listOf(Box.FULL), def.collisionBoxes)
        }
    }

    @Test
    fun `parses liquid state and non-walkable nodes have no collision boxes`() {
        val defs = NodeDefParser.parse(WireReader(ProtocolFixtures.nodeDefPayload(
            listOf(44 to ProtocolFixtures.nodeDef("test:water", walkable = false, liquid = 2)),
        )))
        assertEquals(LiquidType.SOURCE, defs.single().liquidType)
        assertTrue(defs.single().isLiquid)
        assertFalse(defs.single().walkable)
        assertTrue(defs.single().collisionBoxes.isEmpty())
    }

    @Test
    fun `registers builtin nodes and uses a solid fallback for a broken node`() {
        val defs = NodeDefParser.builtins()
        assertFalse(defs.single { it.id == NodeDefParser.AIR }.walkable)
        assertTrue(defs.single { it.id == NodeDefParser.AIR }.buildableTo)
        assertFalse(defs.single { it.id == NodeDefParser.IGNORE }.walkable)
        assertEquals(listOf(Box.FULL), defs.single { it.id == NodeDefParser.UNKNOWN }.collisionBoxes)

        val parsed = NodeDefParser.parse(WireReader(ProtocolFixtures.nodeDefPayload(listOf(88 to byteArrayOf(13)))))
        assertEquals("unparsed:88", parsed.single().name)
        assertTrue(parsed.single().walkable)
        assertEquals(listOf(Box.FULL), parsed.single().collisionBoxes)
    }
}
