package ch.zizka.luanti.avatar.protocol.auth

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

/** SRP-6a as Luanti uses it (`util/srp.cpp`): RFC 5054 2048-bit group, g = 2, SHA-256. See docs/02-protocol.md §2. */
object Srp {
    val N: BigInteger = BigInteger(
        "AC6BDB41324A9A9BF166DE5E1389582FAF72B6651987EE07FC3192943DB56050A37329CBB4A099ED8193E0757767A13DD52312AB4B03310D" +
            "CD7F48A9DA04FD50E8083969EDB767B0CF6095179A163AB3661A05FBD5FAAAE82918A9962F0B93B855F97993EC975EEAA80D740ADBF4FF74" +
            "7359D041D5C33EA71D281E446B14773BCA97B43A23FB801676BD207A436C6481F1D2B9078717461A5B9D32E688F87748544523B524B0D57D" +
            "5EA77A2775D2ECFA032CFBDBF52FB3786160279004E57AE6AF874E7303CE53299CCC041C7BC308D82A5698F3A8D0C38271AE35F8E9DBFBB6" +
            "94B5C803D89F7AE435DE236D525F54759B65E372FCD68EF20FA7111F9E4AFF73",
        16,
    )
    val G: BigInteger = BigInteger.TWO
    private const val WIDTH = 256

    private fun sha256(vararg parts: ByteArray): ByteArray {
        val d = MessageDigest.getInstance("SHA-256")
        parts.forEach { d.update(it) }
        return d.digest()
    }

    /** Minimal big-endian bytes (no sign byte, no padding). Zero is the empty array. */
    fun bytes(x: BigInteger): ByteArray {
        val raw = x.toByteArray()
        return if (raw.size > 1 && raw[0].toInt() == 0) raw.copyOfRange(1, raw.size) else if (x.signum() == 0) ByteArray(0) else raw
    }

    fun pad(x: BigInteger): ByteArray {
        val m = bytes(x)
        require(m.size <= WIDTH) { "value wider than the group" }
        return ByteArray(WIDTH - m.size) + m
    }

    private fun num(b: ByteArray) = BigInteger(1, b)

    private val k: BigInteger by lazy { num(sha256(pad(N), pad(G))) }

    /** `x = H(s | H(lower(I) ":" P))` */
    fun x(salt: ByteArray, name: String, password: String): BigInteger =
        num(sha256(salt, sha256((name.lowercase() + ":" + password).toByteArray(Charsets.UTF_8))))

    /** Registration data for `FIRST_SRP`: `bytes(g^x mod N)`. */
    fun verifier(salt: ByteArray, name: String, password: String): ByteArray = bytes(G.modPow(x(salt, name, password), N))

    /** Client side of one login. [a] is injectable for tests. */
    class Client(private val name: String, private val password: String, private val a: BigInteger = randomA()) {
        val publicA: BigInteger = G.modPow(a, N)
        val publicABytes: ByteArray get() = bytes(publicA)

        /** The proof `M` to send once the server's salt and `B` are known; throws if `B` is invalid. */
        fun proof(salt: ByteArray, serverB: ByteArray): ByteArray {
            val b = num(serverB)
            require(b.mod(N).signum() != 0) { "server sent B = 0 mod N" }
            val u = num(sha256(pad(publicA), pad(b)))
            require(u.signum() != 0) { "u is zero" }
            val x = x(salt, name, password)
            val base = (b - k * G.modPow(x, N)).mod(N)
            val s = base.modPow(a + u * x, N)
            val key = sha256(bytes(s))
            val hn = sha256(bytes(N))
            val hg = sha256(bytes(G))
            val xor = ByteArray(hn.size) { (hn[it].toInt() xor hg[it].toInt()).toByte() }
            return sha256(xor, sha256(name.toByteArray(Charsets.UTF_8)), salt, bytes(publicA), bytes(b), key)
        }
    }

    /** Server side, only for tests: proves the algebra without a real server. */
    class Server(name: String, password: String, val salt: ByteArray, private val b: BigInteger = randomA()) {
        private val v = num(verifier(salt, name, password))
        val publicB: BigInteger = (k * v + G.modPow(b, N)).mod(N)

        fun expectedProof(name: String, clientA: ByteArray): ByteArray {
            val a = num(clientA)
            val u = num(sha256(pad(a), pad(publicB)))
            val s = (a * v.modPow(u, N)).mod(N).modPow(b, N)
            val key = sha256(bytes(s))
            val hn = sha256(bytes(N))
            val hg = sha256(bytes(G))
            val xor = ByteArray(hn.size) { (hn[it].toInt() xor hg[it].toInt()).toByte() }
            return sha256(xor, sha256(name.toByteArray(Charsets.UTF_8)), salt, bytes(a), bytes(publicB), key)
        }
    }

    private fun randomA(): BigInteger = BigInteger(256, SecureRandom()).setBit(255)

    fun randomSalt(): ByteArray = ByteArray(10).also { SecureRandom().nextBytes(it) }
}
