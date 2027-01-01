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
import kotlin.math.abs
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
    /**
     * The node the avatar's feet are in. The body is 0.6 wide, so it can stand on the edge of a column and be held up
     * by the neighbour (the rounded column then has a plant or air under it): in that case the neighbour is the cell.
     */
    fun feetCell(): NodePos {
        val pos = body.state.position
        val base = Vec3d(pos.x, pos.y + 0.05, pos.z).toNodePos()
        fun walkable(c: NodePos) = session.map.node(c)?.let { data.nodes[it.content] }?.let { it.walkable && !it.isLiquid } == true
        if (walkable(base.offset(0, -1, 0))) return base
        var best: NodePos? = null
        var bestDist = Double.MAX_VALUE
        for (dx in -1..1) for (dz in -1..1) {
            if (dx == 0 && dz == 0) continue
            val c = base.offset(dx, 0, dz)
            // does the 0.6 wide box overlap this column?
            if (abs(pos.x - c.x) >= 0.8 || abs(pos.z - c.z) >= 0.8) continue
            if (!walkable(c.offset(0, -1, 0)) || walkable(c) || walkable(c.offset(0, 1, 0))) continue
            val d = (pos.x - c.x) * (pos.x - c.x) + (pos.z - c.z) * (pos.z - c.z)
            if (d < bestDist) { bestDist = d; best = c }
        }
        return best ?: base
    }

    fun itemDef(name: String): ItemDef? = data.items[name]

    fun nodeName(pos: NodePos): String? = session.map.node(pos)?.let { data.nodes[it.content]?.name }

    fun dist(a: Vec3d, b: Vec3d): Double {
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dz = a.z - b.z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    val hotbarSize: Int get() = data.hotbarSize

    /** Texts of the server's HUD (type text or waypoint): the areas mod names the protected area under the player here. */
    fun hudTexts(): List<String> = session.hud.values.filter { it.first == 1 || it.first == 4 }
        .map { (_, name, text) -> listOf(name, text).filter { it.isNotBlank() }.joinToString(": ") }.map(::stripEscapes).filter { it.isNotBlank() }.distinct()

    val observation by lazy { Observation(this) }
    val movement by lazy { Movement(this) }
    val inventory by lazy { InventoryOps(this) }
    val interaction by lazy { Interaction(this, movement, inventory) }
    val batches by lazy { Batches(this) }
    val items by lazy { Items(this) }
    val combat by lazy { Combat(this) }
    val regions by lazy { Regions(this) }
    val tunnels by lazy { Tunnels(this) }
    val columns by lazy { Columns(this) }
    val bridges by lazy { Bridges(this) }
    val trees by lazy { Trees(this) }
    val threatResponse by lazy { ThreatResponse(this) }
    val reflexes by lazy { Reflexes(this, scope) }
}

internal fun round1(v: Double) = (v * 10).roundToInt() / 10.0

internal fun round2(v: Double) = (v * 100).roundToInt() / 100.0

internal fun cell(p: NodePos) = listOf(p.x, p.y, p.z)

internal fun floorInt(v: Double) = floor(v).toInt()

private val ESCAPES = Regex("\u001b\\([^)]*\\)|\u001b[A-Za-z]")

/** Removes Luanti's translation and colour escape sequences (`ESC (T@mod)`, `ESC F`, `ESC E`) from a HUD text. */
internal fun stripEscapes(text: String): String = text.replace(ESCAPES, "").trim()
