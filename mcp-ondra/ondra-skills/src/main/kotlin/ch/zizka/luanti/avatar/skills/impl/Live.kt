package ch.zizka.luanti.avatar.skills.impl

import ch.zizka.luanti.avatar.control.runtime.AvatarBody
import ch.zizka.luanti.avatar.control.runtime.MapWorldView
import ch.zizka.luanti.avatar.game.GameProfile
import ch.zizka.luanti.avatar.protocol.defs.ItemDef
import ch.zizka.luanti.avatar.session.AvatarSession
import ch.zizka.luanti.avatar.session.SessionData
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlinx.coroutines.CoroutineScope
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One live connection and everything the skills need from it. Created by `connect`, dropped by `disconnect`. */
class Live(
    val session: AvatarSession,
    val body: AvatarBody,
    val profile: GameProfile,
    val scope: CoroutineScope,
    val connectedAtMillis: Long = System.currentTimeMillis(),
) {
    val data: SessionData get() = session.data.value
    val world = MapWorldView(session.map) { session.data.value.nodes }

    /** The node cell the avatar's feet are in. Feet at y = 10.5 stand on node 10, so the cell is y = 11. */
    fun feetCell(): NodePos = body.state.position.let { Vec3d(it.x, it.y + 0.05, it.z) }.toNodePos()

    fun itemDef(name: String): ItemDef? = data.items[name]

    fun nodeName(pos: NodePos): String? = session.map.node(pos)?.let { data.nodes[it.content]?.name }

    fun dist(a: Vec3d, b: Vec3d): Double {
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dz = a.z - b.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    val hotbarSize: Int get() = data.hotbarSize

    val observation by lazy { Observation(this) }
    val movement by lazy { Movement(this) }
    val inventory by lazy { InventoryOps(this) }
    val interaction by lazy { Interaction(this, movement, inventory) }
    val batches by lazy { Batches(this) }
    val items by lazy { Items(this) }
    val combat by lazy { Combat(this) }
    val building by lazy { Building(this) }
    val reflexes by lazy { Reflexes(this, scope) }
}

internal fun round1(v: Double) = (v * 10).roundToInt() / 10.0

internal fun round2(v: Double) = (v * 100).roundToInt() / 100.0

internal fun cell(p: NodePos) = listOf(p.x, p.y, p.z)

internal fun floorInt(v: Double) = floor(v).toInt()
