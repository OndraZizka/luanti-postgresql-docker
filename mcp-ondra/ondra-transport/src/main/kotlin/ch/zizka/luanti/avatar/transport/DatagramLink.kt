package ch.zizka.luanti.avatar.transport

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketException

/** One UDP conversation as the transport sees it; tests plug in lossy in-memory pairs. */
interface DatagramLink : AutoCloseable {
    fun send(data: ByteArray)

    /** Blocks for the next datagram; null once the link is closed. */
    fun receive(): ByteArray?
}

class UdpLink(host: String, port: Int) : DatagramLink {
    private val socket = DatagramSocket().also { it.connect(InetSocketAddress(host, port)) }
    private val buffer = ByteArray(65536)

    override fun send(data: ByteArray) {
        try {
            socket.send(DatagramPacket(data, data.size))
        } catch (_: SocketException) {
            // closed, or the peer's port is unreachable right now: reliability resends
        }
    }

    override fun receive(): ByteArray? {
        while (true) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (_: java.net.PortUnreachableException) {
                continue
            } catch (_: SocketException) {
                return null
            }
            return buffer.copyOfRange(0, packet.length)
        }
    }

    override fun close() = socket.close()
}
