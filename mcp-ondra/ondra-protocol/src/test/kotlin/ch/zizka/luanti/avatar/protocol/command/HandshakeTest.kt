package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HandshakeTest {
    @Test
    fun `init encodes ser version, protocol range and name`() {
        val bytes = ClientInit("Bot").encode()
        val expected = byteArrayOf(0, 0x02, 29, 0, 0, 0, 54, 0, 54, 0, 3, 'B'.code.toByte(), 'o'.code.toByte(), 't'.code.toByte())
        assertContentEquals(expected, bytes)
    }

    @Test
    fun `hello decodes and offers SRP`() {
        val payload = WireWriter().u16(ToClient.HELLO.id).u8(29).u16(0).u16(54).u32(2L).string16("").toByteArray()
        val hello = assertIs<ServerHello>(ToClientDecoder.decode(payload))
        assertEquals(54, hello.protocol)
        assertEquals(29, hello.serialization)
        assertTrue(hello.offers(AuthMechanism.SRP))
        assertTrue(!hello.offers(AuthMechanism.FIRST_SRP))
    }

    @Test
    fun `auth accept decodes seed and send interval`() {
        val payload = WireWriter().u16(ToClient.AUTH_ACCEPT.id)
            .v3f(V3f(1f, 2f, 3f)).u64(0x1122334455667788L).f32(0.09f).u32(2L).toByteArray()
        val accept = assertIs<AuthAccept>(ToClientDecoder.decode(payload))
        assertEquals(0x1122334455667788L, accept.mapSeed)
        assertEquals(0.09f, accept.sendIntervalSeconds)
    }

    @Test
    fun `access denied uses the engine's enum order`() {
        val payload = WireWriter().u16(ToClient.ACCESS_DENIED.id).u8(8).string16("Player already connected").u8(0).toByteArray()
        val denied = assertIs<AccessDenied>(ToClientDecoder.decode(payload))
        assertEquals(AccessDeniedCode.ALREADY_CONNECTED, denied.code)
        assertEquals("Player already connected", denied.reason)
    }

    @Test
    fun `unknown commands are kept raw instead of failing`() {
        val payload = WireWriter().u16(ToClient.SET_SKY.id).u8(1).u8(2).toByteArray()
        val unhandled = assertIs<ToClientCommand.Unhandled>(ToClientDecoder.decode(payload))
        assertEquals(ToClient.SET_SKY.id, unhandled.id)
        assertContentEquals(byteArrayOf(1, 2), unhandled.body)
    }

    @Test
    fun `command id tables have no duplicate ids`() {
        assertEquals(ToServer.entries.size, ToServer.entries.map { it.id }.toSet().size)
        assertEquals(ToClient.entries.size, ToClient.entries.map { it.id }.toSet().size)
    }

    @Test
    fun `direction bits follow the engine's three-eighths-pi rule`() {
        assertEquals(KeyBits.FORWARD, KeyBits.directions(0f, moving = true))
        assertEquals(KeyBits.RIGHT, KeyBits.directions((PI / 2).toFloat(), moving = true))
        assertEquals(KeyBits.FORWARD or KeyBits.RIGHT, KeyBits.directions((PI / 4).toFloat(), moving = true))
        assertEquals(KeyBits.BACKWARD, KeyBits.directions(PI.toFloat(), moving = true))
        assertEquals(KeyBits.LEFT, KeyBits.directions((-PI / 2).toFloat(), moving = true))
        assertEquals(0, KeyBits.directions(0f, moving = false))
    }
}
