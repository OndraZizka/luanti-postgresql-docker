package ch.zizka.luanti.avatar.protocol.command

import ch.zizka.luanti.avatar.protocol.wire.V3f
import ch.zizka.luanti.avatar.protocol.wire.WireReader

/** Plain state packets, decoded as far as the avatar cares. */
data class Hp(val hp: Int, val damageEffect: Boolean) : ToClientCommand {
    companion object {
        fun read(r: WireReader) = Hp(r.u16(), r.remaining > 0 && r.u8() != 0)
    }
}

data class Breath(val breath: Int) : ToClientCommand

data class MovePlayer(val position: V3f, val pitch: Float, val yaw: Float) : ToClientCommand

data class MovePlayerRel(val delta: V3f) : ToClientCommand

data class PlayerSpeed(val velocity: V3f) : ToClientCommand

data class TimeOfDay(val time: Int, val speed: Float) : ToClientCommand

data class Privileges(val names: Set<String>) : ToClientCommand

data class ChatMessage(val type: Int, val sender: String, val text: String, val timestamp: Long) : ToClientCommand {
    companion object {
        fun read(r: WireReader): ChatMessage {
            r.u8() // version
            val type = r.u8()
            return ChatMessage(type, r.wstring16(), r.wstring16(), r.u64())
        }
    }
}

data class PlayerList(val type: Int, val names: List<String>) : ToClientCommand

data class ShowFormspec(val formspec: String, val formName: String) : ToClientCommand

data class InventoryUpdate(val text: String) : ToClientCommand

data class DetachedInventory(val name: String, val keep: Boolean, val text: String) : ToClientCommand

/** The 12 movement constants of MOVEMENT, in node units (the engine multiplies by BS on receipt; we keep nodes). */
data class MovementParams(
    val accelDefault: Float, val accelAir: Float, val accelFast: Float,
    val speedWalk: Float, val speedCrouch: Float, val speedFast: Float, val speedClimb: Float, val speedJump: Float,
    val fluidity: Float, val fluiditySmooth: Float, val liquidSink: Float, val gravity: Float,
) : ToClientCommand {
    companion object {
        fun read(r: WireReader): MovementParams {
            val f = { r.f32() }
            return MovementParams(f(), f(), f(), f(), f(), f(), f(), f(), f(), f(), f(), f())
        }
    }
}

data class NodeChange(val x: Int, val y: Int, val z: Int, val content: Int, val param1: Int, val param2: Int, val removed: Boolean) :
    ToClientCommand

/** HUD_SET_PARAM: only the hotbar size (param 1) matters. */
data class HudParam(val param: Int, val value: ByteArray) : ToClientCommand

/**
 * HUD_ADD: a HUD element appeared. Only the id, the type (1 = text, 4 = waypoint), name and text are kept; the areas mod shows
 * the protected area under the player as such a text.
 */
data class HudAdd(val id: Long, val type: Int, val name: String, val text: String) : ToClientCommand

/** HUD_CHANGE of the name (stat 1) or text (stat 3 and 12); other stats are not decoded. */
data class HudChange(val id: Long, val stat: Int, val value: String) : ToClientCommand

data class HudRemove(val id: Long) : ToClientCommand

data object DeathScreenLegacy : ToClientCommand

/** BLOCKDATA is decoded by the session so the zstd work can run off the packet thread. */
class BlockDataRaw(val body: ByteArray) : ToClientCommand

class NodeDefsReceived(val defs: List<ch.zizka.luanti.avatar.protocol.defs.NodeDef>) : ToClientCommand

class ItemDefsReceived(val defs: ch.zizka.luanti.avatar.protocol.defs.ItemDefs) : ToClientCommand

class ObjectsAddRemove(val removed: List<Int>, val added: List<ch.zizka.luanti.avatar.protocol.objects.AddedObject>) : ToClientCommand

class ObjectMessages(val messages: List<Pair<Int, ch.zizka.luanti.avatar.protocol.objects.ObjectMessage>>) : ToClientCommand

class NodeMetaChanged(val metas: Map<ch.zizka.luanti.avatar.protocol.wire.V3i, ch.zizka.luanti.avatar.protocol.map.NodeMeta>) : ToClientCommand
