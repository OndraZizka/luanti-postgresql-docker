package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.wire.V3i
import ch.zizka.luanti.avatar.protocol.wire.WireWriter
import kotlin.math.roundToInt

data class SrpBytesA(val a: ByteArray, val basedOnSrp: Boolean = true) : ToServerCommand {
    override val id = ToServer.SRP_BYTES_A

    override fun write(w: WireWriter) {
        w.bytes16(a).u8(if (basedOnSrp) 1 else 0)
    }
}

class SrpBytesM(val m: ByteArray) : ToServerCommand {
    override val id = ToServer.SRP_BYTES_M

    override fun write(w: WireWriter) {
        w.bytes16(m)
    }
}

class FirstSrp(val salt: ByteArray, val verifier: ByteArray, val emptyPassword: Boolean) : ToServerCommand {
    override val id = ToServer.FIRST_SRP

    override fun write(w: WireWriter) {
        w.bytes16(salt).bytes16(verifier).u8(if (emptyPassword) 1 else 0)
    }
}

class Init2(val language: String = "en") : ToServerCommand {
    override val id = ToServer.INIT2

    override fun write(w: WireWriter) {
        w.string16(language)
    }
}

class RequestMedia(val names: List<String> = emptyList()) : ToServerCommand {
    override val id = ToServer.REQUEST_MEDIA

    override fun write(w: WireWriter) {
        w.u16(names.size)
        names.forEach { w.string16(it) }
    }
}

class ClientReady(val major: Int = 5, val minor: Int = 18, val patch: Int = 1, val versionString: String = "ondra-avatar") :
    ToServerCommand {
    override val id = ToServer.CLIENT_READY

    override fun write(w: WireWriter) {
        w.u8(major).u8(minor).u8(patch).u8(0).string16(versionString).u16(FORMSPEC_API_VERSION)
    }

    companion object {
        const val FORMSPEC_API_VERSION = 8
    }
}

/** The position and look block shared by PLAYERPOS and INTERACT. Positions in nodes, speeds in nodes per second. */
data class PlayerPose(
    val x: Double, val y: Double, val z: Double,
    val vx: Double = 0.0, val vy: Double = 0.0, val vz: Double = 0.0,
    val pitchDegrees: Double = 0.0,
    val yawDegrees: Double = 0.0,
    val keys: Int = 0,
    /** Wire byte; 255 asks the server for blocks in almost every direction. */
    val fovByte: Int = 255,
    val wantedRangeBlocks: Int = 8,
    val movementSpeed: Float = 0f,
    val movementDirection: Float = 0f,
) {
    fun write(w: WireWriter) {
        w.v3s32(V3i(milli(x), milli(y), milli(z)))
        w.v3s32(V3i(milli(vx), milli(vy), milli(vz)))
        w.s32((pitchDegrees * 100).roundToInt())
        w.s32((yawDegrees * 100).roundToInt())
        w.u32(keys.toLong())
        w.u8(fovByte)
        w.u8(wantedRangeBlocks)
        w.u8(0)
        w.f32(movementSpeed)
        w.f32(movementDirection)
    }

    private fun milli(v: Double) = (v * 1000).roundToInt()
}

class PlayerPos(val pose: PlayerPose) : ToServerCommand {
    override val id = ToServer.PLAYERPOS

    override fun write(w: WireWriter) = pose.write(w)
}

sealed interface PointedThing {
    data object Nothing : PointedThing

    data class Node(val under: V3i, val above: V3i) : PointedThing

    data class Entity(val id: Int) : PointedThing

    fun encode(): ByteArray {
        val w = WireWriter().u8(0)
        when (this) {
            Nothing -> w.u8(0)
            is Node -> w.u8(1).v3s16(under).v3s16(above)
            is Entity -> w.u8(2).u16(id)
        }
        return w.toByteArray()
    }
}

enum class InteractAction(val code: Int) { START_DIGGING(0), STOP_DIGGING(1), DIGGING_COMPLETED(2), PLACE(3), USE(4), ACTIVATE(5) }

class Interact(val action: InteractAction, val wieldIndex: Int, val pointed: PointedThing, val pose: PlayerPose) : ToServerCommand {
    override val id = ToServer.INTERACT

    override fun write(w: WireWriter) {
        w.u8(action.code).u16(wieldIndex).bytes32(pointed.encode())
        pose.write(w)
    }
}

class GotBlocks(val blocks: List<V3i>) : ToServerCommand {
    override val id = ToServer.GOTBLOCKS

    override fun write(w: WireWriter) {
        w.u8(blocks.size)
        blocks.forEach { w.v3s16(it) }
    }
}

class DeletedBlocks(val blocks: List<V3i>) : ToServerCommand {
    override val id = ToServer.DELETEDBLOCKS

    override fun write(w: WireWriter) {
        w.u8(blocks.size)
        blocks.forEach { w.v3s16(it) }
    }
}

class SendChat(val message: String) : ToServerCommand {
    override val id = ToServer.CHAT_MESSAGE

    override fun write(w: WireWriter) {
        w.wstring16(message)
    }
}

class InventoryAction(val text: String) : ToServerCommand {
    override val id = ToServer.INVENTORY_ACTION

    override fun write(w: WireWriter) {
        w.bytes(text.toByteArray(Charsets.UTF_8))
    }
}

class PlayerItem(val index: Int) : ToServerCommand {
    override val id = ToServer.PLAYERITEM

    override fun write(w: WireWriter) {
        w.u16(index)
    }
}

class ReportDamage(val amount: Int) : ToServerCommand {
    override val id = ToServer.DAMAGE

    override fun write(w: WireWriter) {
        w.u16(amount)
    }
}

class InventoryFields(val formName: String, val fields: Map<String, String>) : ToServerCommand {
    override val id = ToServer.INVENTORY_FIELDS

    override fun write(w: WireWriter) {
        w.string16(formName).u16(fields.size)
        fields.forEach { (k, v) -> w.string16(k).string32(v) }
    }
}

class NodeMetaFields(val pos: V3i, val formName: String, val fields: Map<String, String>) : ToServerCommand {
    override val id = ToServer.NODEMETA_FIELDS

    override fun write(w: WireWriter) {
        w.v3s16(pos).string16(formName).u16(fields.size)
        fields.forEach { (k, v) -> w.string16(k).string32(v) }
    }
}
