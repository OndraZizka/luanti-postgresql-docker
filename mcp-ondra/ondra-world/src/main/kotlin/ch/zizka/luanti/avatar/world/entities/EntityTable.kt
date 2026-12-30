package ch.zizka.luanti.avatar.world.entities

import ch.zizka.luanti.avatar.protocol.objects.AddedObject
import ch.zizka.luanti.avatar.protocol.objects.ObjectMessage
import ch.zizka.luanti.avatar.protocol.objects.ObjectProperties
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import java.util.concurrent.ConcurrentHashMap

/** Type ids of active objects (`activeobject.h`). */
const val TYPE_LUAENTITY = 7
const val TYPE_PLAYER = 100

/**
 * One active object as last reported. Position is the object's base in node units; [updatedAtMillis] is when we last
 * heard about it (the wire has no server step counter), so velocity extrapolation is the caller's choice.
 */
data class Entity(
    val id: Int,
    val type: Int,
    val name: String,
    val isPlayer: Boolean,
    val position: Vec3d,
    val velocity: Vec3d = Vec3d.ZERO,
    val yawDegrees: Double = 0.0,
    val hp: Int = 0,
    val props: ObjectProperties = ObjectProperties(),
    val attachedTo: Int? = null,
    val updatedAtMillis: Long = 0,
) {
    /** True for a dropped item entity; [itemString] is then what lies there. */
    val isItem: Boolean get() = name == "__builtin:item"
    val itemString: String get() = props.wieldItem

    /** Centre of the collision box, where a ray should aim at it. */
    val center: Vec3d
        get() = Vec3d(
            position.x + (props.collisionMin.x + props.collisionMax.x) / 2.0,
            position.y + (props.collisionMin.y + props.collisionMax.y) / 2.0,
            position.z + (props.collisionMin.z + props.collisionMax.z) / 2.0,
        )
}

/** Entities by id. Written by the session's single reader, read from anywhere (values are immutable). */
class EntityTable {
    private val entities = ConcurrentHashMap<Int, Entity>()

    @Volatile
    var selfId: Int? = null
        private set

    val size: Int get() = entities.size

    operator fun get(id: Int): Entity? = entities[id]

    fun all(): Collection<Entity> = entities.values

    fun clear() {
        entities.clear()
        selfId = null
    }

    /** Returns the entities that appeared, so the caller can raise events. */
    fun add(added: AddedObject, ownName: String, nowMillis: Long): Entity {
        var entity = Entity(
            added.id, added.type, added.name, added.isPlayer, Vec3d(added.position.x.toDouble(), added.position.y.toDouble(), added.position.z.toDouble()),
            yawDegrees = added.rotation.y.toDouble(), hp = added.hp, updatedAtMillis = nowMillis,
        )
        added.messages.forEach { entity = apply(entity, it, nowMillis) }
        entities[added.id] = entity
        if (added.isPlayer && added.name == ownName) selfId = added.id
        return entity
    }

    fun remove(id: Int): Entity? = entities.remove(id).also { if (id == selfId) selfId = null }

    /** Applies one message; returns the new value, or null if the id is unknown. */
    fun message(id: Int, message: ObjectMessage, nowMillis: Long): Entity? {
        val old = entities[id] ?: return null
        val new = apply(old, message, nowMillis)
        entities[id] = new
        return new
    }

    private fun apply(e: Entity, m: ObjectMessage, now: Long): Entity = when (m) {
        is ObjectMessage.Properties -> e.copy(props = m.props, updatedAtMillis = now)
        is ObjectMessage.Position -> e.copy(
            position = Vec3d(m.pos.x.toDouble(), m.pos.y.toDouble(), m.pos.z.toDouble()),
            velocity = Vec3d(m.velocity.x.toDouble(), m.velocity.y.toDouble(), m.velocity.z.toDouble()),
            yawDegrees = m.rotation.y.toDouble(),
            updatedAtMillis = now,
        )
        is ObjectMessage.Punched -> e.copy(hp = m.resultHp, updatedAtMillis = now)
        is ObjectMessage.AttachTo -> e.copy(attachedTo = m.parent.takeIf { it >= 0 })
        else -> e
    }
}
