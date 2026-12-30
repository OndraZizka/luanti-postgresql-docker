package ch.zizka.luanti.avatar.protocol

import ch.zizka.luanti.avatar.protocol.auth.Srp
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class SrpTest {
    private val salt = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)

    @Test
    fun `client and server agree on the proof`() {
        val server = Srp.Server("OndraBot", "secret", salt)
        val client = Srp.Client("OndraBot", "secret")
        val m = client.proof(salt, Srp.bytes(server.publicB))
        assertContentEquals(server.expectedProof("OndraBot", client.publicABytes), m)
    }

    @Test
    fun `a wrong password gives a different proof`() {
        val server = Srp.Server("OndraBot", "secret", salt)
        val client = Srp.Client("OndraBot", "wrong")
        val m = client.proof(salt, Srp.bytes(server.publicB))
        assertNotEquals(server.expectedProof("OndraBot", client.publicABytes).toList(), m.toList())
    }

    @Test
    fun `the name is lowercased for x but not for the proof`() {
        val server = Srp.Server("McpTest", "McpTest", salt)
        val client = Srp.Client("McpTest", "McpTest")
        assertContentEquals(server.expectedProof("McpTest", client.publicABytes), client.proof(salt, Srp.bytes(server.publicB)))
    }

    @Test
    fun `B equal to zero is refused`() {
        assertFailsWith<IllegalArgumentException> { Srp.Client("a", "b").proof(salt, Srp.bytes(Srp.N)) }
        assertFailsWith<IllegalArgumentException> { Srp.Client("a", "b").proof(salt, ByteArray(0)) }
    }

    @Test
    fun `bytes and pad`() {
        assertContentEquals(byteArrayOf(0x12, 0x34), Srp.bytes(BigInteger.valueOf(0x1234)))
        assertContentEquals(ByteArray(0), Srp.bytes(BigInteger.ZERO))
        kotlin.test.assertEquals(256, Srp.pad(BigInteger.ONE).size)
    }
}
