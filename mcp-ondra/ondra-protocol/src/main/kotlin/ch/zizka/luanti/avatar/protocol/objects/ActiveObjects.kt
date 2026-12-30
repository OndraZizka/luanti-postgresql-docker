package ch.zizka.luanti.avatar.protocol.objects

import ch.zizka.luanti.avatar.protocol.command.ObjectMessages
import ch.zizka.luanti.avatar.protocol.command.ObjectsAddRemove
import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireException
import ch.zizka.luanti.avatar.protocol.wire.WireReader

/** `ObjectProperties` reduced to what the avatar uses. Boxes are in node units; absent fields keep defaults. */
data class ObjectProperties(
    val hpMax: Int = 0,
    val physical: Boolean = false,
    val collisionMin: V3f = V3f(-0.5f, -0.5f, -0.5f),
    val collisionMax: V3f = V3f(0.5f, 0.5f, 0.5f),
    val pointable: Boolean = true,
    val visual: String = "",
    val mesh: String = "",
    val textures: List<String> = emptyList(),
    val nametag: String = "",
    val infotext: String = "",
    /** The item string of a dropped item (`__builtin:item`) or the held item of a visual. */
    val wieldItem: String = "",
    val eyeHeight: Float = 1.625f,
)

sealed interface ObjectMessage {
    data class Properties(val props: ObjectProperties) : ObjectMessage

    /** Position and velocity in node units. */
    data class Position(val pos: V3f, val velocity: V3f, val rotation: V3f) : ObjectMessage

    data class Punched(val resultHp: Int) : ObjectMessage

    data class AttachTo(val parent: Int) : ObjectMessage

    data class PhysicsOverride(val speed: Float, val jump: Float, val gravity: Float) : ObjectMessage

    data class ArmorGroups(val groups: Map<String, Int>) : ObjectMessage

    data class Other(val command: Int) : ObjectMessage
}

class AddedObject(
    val id: Int,
    val type: Int,
    val name: String,
    val isPlayer: Boolean,
    val position: V3f,
    val rotation: V3f,
    val hp: Int,
    val messages: List<ObjectMessage>,
)

object ActiveObjectDecoder {
    private const val BS = 10f

    fun addRemove(r: WireReader): ObjectsAddRemove {
        val removed = List(r.u16()) { r.u16() }
        val added = ArrayList<AddedObject>()
        repeat(r.u16()) {
            val id = r.u16()
            val type = r.u8()
            val init = WireReader(r.bytes32())
            runCatching { added += parseInit(id, type, init) }
        }
        return ObjectsAddRemove(removed, added)
    }

    private fun parseInit(id: Int, type: Int, r: WireReader): AddedObject {
        val version = r.u8()
        if (version < 1) throw WireException("init data version $version")
        val name = r.string16()
        val isPlayer = r.u8() != 0
        r.u16() // id again
        val pos = r.v3f()
        val rot = r.v3f()
        val hp = r.u16()
        val messages = List(r.u8()) { parseMessage(WireReader(r.bytes32())) }
        return AddedObject(id, type, name, isPlayer, scaled(pos), rot, hp, messages)
    }

    fun messages(r: WireReader): ObjectMessages {
        val out = ArrayList<Pair<Int, ObjectMessage>>()
        while (r.remaining >= 4) {
            val id = r.u16()
            val message = r.bytes16()
            runCatching { out += id to parseMessage(WireReader(message)) }
        }
        return ObjectMessages(out)
    }

    internal fun parseMessage(r: WireReader): ObjectMessage = when (val cmd = r.u8()) {
        0 -> ObjectMessage.Properties(parseProperties(r))
        1 -> {
            val pos = scaled(r.v3f())
            val vel = scaled(r.v3f())
            r.v3f() // acceleration
            ObjectMessage.Position(pos, vel, r.v3f())
        }
        4 -> ObjectMessage.Punched(r.u16())
        5 -> ObjectMessage.ArmorGroups(buildMap { repeat(r.u16()) { put(r.string16(), r.s16()) } })
        8 -> ObjectMessage.AttachTo(r.s16())
        9 -> ObjectMessage.PhysicsOverride(r.f32(), r.f32(), r.f32())
        else -> ObjectMessage.Other(cmd)
    }

    private fun scaled(v: V3f) = V3f(v.x / BS, v.y / BS, v.z / BS)

    /** Stops quietly where an older server's properties end; the leading fields are what we need. */
    internal fun parseProperties(r: WireReader): ObjectProperties {
        val version = r.u8()
        if (version != 4) throw WireException("ObjectProperties version $version")
        val hpMax = r.u16()
        val physical = r.u8() != 0
        r.u32()
        val cMin = r.v3f()
        val cMax = r.v3f()
        r.v3f()
        r.v3f()
        val pointable = r.u8() != 1
        val visual = r.string16()
        r.v3f()
        val textures = List(r.u16()) { r.string16() }
        r.skip(8)
        r.u8()
        r.u8()
        r.f32()
        val mesh = r.string16()
        r.skip(r.u16() * 4)
        r.u8()
        r.f32()
        r.u8()
        r.f32()
        r.u8()
        val nametag = r.string16()
        r.u32()
        r.f32()
        val infotext = r.string16()
        val wield = r.string16()
        r.u8()
        r.u16()
        val eye = r.f32()
        return ObjectProperties(hpMax, physical, cMin, cMax, pointable, visual, mesh, textures, nametag, infotext, wield, eye)
    }
}
