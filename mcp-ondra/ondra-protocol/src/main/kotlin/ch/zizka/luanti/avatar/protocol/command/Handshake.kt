package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.Versions
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireReader
import ch.zizka.luanti.avatar.protocol.wire.WireWriter

/** A client-to-server command. [encode] yields the payload of an MTP ORIGINAL packet. */
interface ToServerCommand {
    val id: ToServer

    fun write(w: WireWriter)
}

fun ToServerCommand.encode(): ByteArray = WireWriter().u16(id.id).also { write(it) }.toByteArray()

/** What the server said, decoded as far as the avatar cares. Everything else is [Unhandled], never an error. */
sealed interface ToClientCommand {
    class Unhandled(val id: Int, val body: ByteArray) : ToClientCommand
}

/** `u16 command id` then the body, as found in an MTP ORIGINAL payload. */
class RawCommand(val id: Int, val body: WireReader) {
    companion object {
        fun parse(payload: ByteArray): RawCommand {
            val r = WireReader(payload)
            return RawCommand(r.u16(), r)
        }
    }
}

/** Bit flags of `auth_mechs` in TOCLIENT_HELLO. */
object AuthMechanism {
    const val LEGACY_PASSWORD = 1
    const val SRP = 2
    const val FIRST_SRP = 4
}

/** TOSERVER_INIT: first command after the MTP connect. */
data class ClientInit(
    val playerName: String,
    val minProtocol: Int = Versions.PROTOCOL,
    val maxProtocol: Int = Versions.PROTOCOL,
) : ToServerCommand {
    override val id = ToServer.INIT

    override fun write(w: WireWriter) {
        w.u8(Versions.SERIALIZATION).u16(0).u16(minProtocol).u16(maxProtocol).string16(playerName)
    }
}

/** TOCLIENT_HELLO: the negotiated versions and which login mechanisms are on offer. */
data class ServerHello(val serialization: Int, val protocol: Int, val authMechanisms: Long) : ToClientCommand {
    fun offers(mechanism: Int) = authMechanisms and mechanism.toLong() != 0L

    companion object {
        fun read(r: WireReader): ServerHello {
            val serialization = r.u8()
            r.u16() // compression mode, unused
            val protocol = r.u16()
            val mechanisms = r.u32()
            r.string16() // legacy name, unused
            return ServerHello(serialization, protocol, mechanisms)
        }
    }
}

/** TOCLIENT_AUTH_ACCEPT. The position is ignored by the real client; MOVE_PLAYER delivers the spawn. */
data class AuthAccept(val position: V3f, val mapSeed: Long, val sendIntervalSeconds: Float, val sudoMechanisms: Long) :
    ToClientCommand {
    companion object {
        fun read(r: WireReader) = AuthAccept(r.v3f(), r.u64(), r.f32(), r.u32())
    }
}

/** TOCLIENT_SRP_BYTES_S_B. */
class SrpSaltAndB(val salt: ByteArray, val b: ByteArray) : ToClientCommand

/** TOCLIENT_ACCESS_DENIED. [reason] and [reconnect] are absent on very old servers. */
data class AccessDenied(val code: AccessDeniedCode?, val rawCode: Int, val reason: String, val reconnect: Boolean) :
    ToClientCommand {
    companion object {
        fun read(r: WireReader): AccessDenied {
            val raw = r.u8()
            val reason = if (r.remaining > 0) r.string16() else ""
            val reconnect = r.remaining > 0 && r.u8() != 0
            return AccessDenied(AccessDeniedCode.of(raw), raw, reason, reconnect)
        }
    }
}

/** `AccessDeniedCode` from `networkprotocol.h`. The Python luantibot carried a different, wrong table. */
enum class AccessDeniedCode {
    WRONG_PASSWORD,
    UNEXPECTED_DATA,
    SINGLEPLAYER,
    WRONG_VERSION,
    WRONG_CHARS_IN_NAME,
    WRONG_NAME,
    TOO_MANY_USERS,
    EMPTY_PASSWORD,
    ALREADY_CONNECTED,
    SERVER_FAIL,
    CUSTOM_STRING,
    SHUTDOWN,
    CRASH,
    ;

    companion object {
        fun of(code: Int): AccessDeniedCode? = entries.getOrNull(code)
    }
}

/** Decodes the commands the skeleton knows; grows one `when` branch per implemented packet. */
object ToClientDecoder {
    fun decode(payload: ByteArray): ToClientCommand {
        val raw = RawCommand.parse(payload)
        return when (ToClient.of(raw.id)) {
            ToClient.HELLO -> ServerHello.read(raw.body)
            ToClient.AUTH_ACCEPT -> AuthAccept.read(raw.body)
            ToClient.ACCESS_DENIED -> AccessDenied.read(raw.body)
            ToClient.SRP_BYTES_S_B -> SrpSaltAndB(raw.body.bytes16(), raw.body.bytes16())
            ToClient.HP -> Hp.read(raw.body)
            ToClient.BREATH -> Breath(raw.body.u16())
            ToClient.MOVE_PLAYER -> MovePlayer(raw.body.v3f(), raw.body.f32(), raw.body.f32())
            ToClient.MOVE_PLAYER_REL -> MovePlayerRel(raw.body.v3f())
            ToClient.PLAYER_SPEED -> PlayerSpeed(raw.body.v3f())
            ToClient.TIME_OF_DAY -> TimeOfDay(raw.body.u16(), if (raw.body.remaining >= 4) raw.body.f32() else 0f)
            ToClient.PRIVILEGES -> Privileges(buildSet { repeat(raw.body.u16()) { add(raw.body.string16()) } })
            ToClient.CHAT_MESSAGE -> ChatMessage.read(raw.body)
            ToClient.UPDATE_PLAYER_LIST -> PlayerList(raw.body.u8(), List(raw.body.u16()) { raw.body.string16() })
            ToClient.SHOW_FORMSPEC -> ShowFormspec(raw.body.string32(), raw.body.string16())
            ToClient.INVENTORY -> InventoryUpdate(raw.body.string32())
            ToClient.DETACHED_INVENTORY -> {
                val name = raw.body.string16()
                val keep = raw.body.u8() != 0
                if (keep) raw.body.u16()
                DetachedInventory(name, keep, if (keep) raw.body.rest().toString(Charsets.UTF_8) else "")
            }
            ToClient.ACTIVE_OBJECT_REMOVE_ADD -> ch.zizka.luanti.avatar.protocol.objects.ActiveObjectDecoder.addRemove(raw.body)
            ToClient.ACTIVE_OBJECT_MESSAGES -> ch.zizka.luanti.avatar.protocol.objects.ActiveObjectDecoder.messages(raw.body)
            ToClient.NODEMETA_CHANGED -> NodeMetaChanged(ch.zizka.luanti.avatar.protocol.map.BlockDataDecoder.decodeMetaChanged(raw.body))
            ToClient.NODEDEF -> NodeDefsReceived(ch.zizka.luanti.avatar.protocol.defs.NodeDefParser.parse(raw.body))
            ToClient.ITEMDEF -> ItemDefsReceived(ch.zizka.luanti.avatar.protocol.defs.ItemDefParser.parse(raw.body))
            ToClient.HUD_SET_PARAM -> HudParam(raw.body.u16(), raw.body.bytes16())
            ToClient.HUDADD -> {
                val b = raw.body
                val id = b.u32(); val type = b.u8()
                b.f32(); b.f32()
                val name = b.string16()
                b.f32(); b.f32()
                HudAdd(id, type, name, b.string16())
            }
            ToClient.HUDCHANGE -> {
                val b = raw.body
                val id = b.u32(); val stat = b.u8()
                HudChange(id, stat, if (stat == 1 || stat == 3 || stat == 12) b.string16() else "")
            }
            ToClient.HUDRM -> HudRemove(raw.body.u32())
            ToClient.DEATHSCREEN_LEGACY -> DeathScreenLegacy
            ToClient.BLOCKDATA -> BlockDataRaw(raw.body.rest())
            ToClient.MOVEMENT -> MovementParams.read(raw.body)
            ToClient.ADDNODE -> {
                val p = raw.body.v3s16()
                NodeChange(p.x, p.y, p.z, raw.body.u16(), raw.body.u8(), raw.body.u8(), false)
            }
            ToClient.REMOVENODE -> raw.body.v3s16().let { NodeChange(it.x, it.y, it.z, 0, 0, 0, true) }
            else -> ToClientCommand.Unhandled(raw.id, raw.body.rest())
        }
    }
}
