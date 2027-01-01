package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.AvatarState
import kotlinx.coroutines.flow.Flow

/** Why an action did not complete. Front-ends map these to tool errors; the LLM sees [Outcome.detail]. */
enum class FailureReason {
    NOT_CONNECTED,
    DEAD,
    UNREACHABLE,
    OUT_OF_RANGE,
    NO_SUCH_ITEM,
    NO_SUCH_TARGET,
    NOT_ALLOWED,
    SERVER_REJECTED,
    TIMEOUT,
    NOT_IMPLEMENTED,
    BUSY,
    CANCELLED,
    NO_EFFECT,
    INVALID_ARGUMENT,
    INTERNAL,
}

/**
 * The result of any avatar operation. [data] holds the tool-specific result keys with plain values only
 * (numbers, strings, booleans, lists, maps, null), so every front-end can render it without knowing the action.
 * `ok = false` with a [reason] is a normal gameplay outcome; whether it is also a refusal is the front-end's call
 * ([FailureReason.refusal]).
 */
data class Outcome(
    val ok: Boolean,
    val reason: FailureReason? = null,
    val detail: String? = null,
    val data: Map<String, Any?> = emptyMap(),
) {
    companion object {
        fun done(data: Map<String, Any?> = emptyMap()) = Outcome(true, data = data)

        fun fail(reason: FailureReason, detail: String, data: Map<String, Any?> = emptyMap()) = Outcome(false, reason, detail, data)
    }
}

/** True for failures where the call was refused or could not start, as opposed to an action that ran and fell short. */
val FailureReason.refusal: Boolean
    get() = when (this) {
        FailureReason.NOT_CONNECTED, FailureReason.DEAD, FailureReason.NO_SUCH_ITEM, FailureReason.NO_SUCH_TARGET,
        FailureReason.NOT_ALLOWED, FailureReason.NOT_IMPLEMENTED, FailureReason.BUSY, FailureReason.INVALID_ARGUMENT,
        FailureReason.INTERNAL -> true
        else -> false
    }

/** Receives a human-readable progress line from a long action, about every two seconds. */
fun interface Progress {
    fun report(message: String)

    companion object {
        val NONE = Progress { }
    }
}

data class ConnectRequest(
    val host: String? = null,
    val port: Int? = null,
    val username: String? = null,
    val password: String? = null,
    /** Seconds to wait for the map around the avatar to arrive after joining. */
    val waitForMap: Double = 15.0,
)

/** One slot of the player's inventory as named on the wire: list name and 0-based index. */
data class SlotRef(val list: String, val index: Int)

/** Where a node container lives; null means the player's own inventory. */
data class ContainerRef(val pos: NodePos)

enum class MapView { TOP, SLICE_X, SLICE_Z }

/**
 * The port every front-end drives: MCP today, the fast stream and in-process reflexes later. Actions suspend until
 * the outcome is observed on the wire ([docs/04-actions.md]); cancelling the calling coroutine aborts the action
 * and releases any keys it held. Coordinates are node positions (x east, y up, z north).
 */
interface AvatarApi {
    // ---- lifecycle ------------------------------------------------------------------------------------------
    suspend fun connect(request: ConnectRequest = ConnectRequest()): Outcome

    suspend fun disconnect(): Outcome

    // ---- observation (never suspend long, never move the avatar) --------------------------------------------
    /** Latest snapshot; cheap. */
    fun state(): AvatarState

    /** Everything that happens to the avatar, as it happens. Hot: collectors see events from the moment they subscribe. */
    val events: Flow<AvatarEvent>

    fun status(): Outcome

    fun inventory(): Outcome

    fun entities(radius: Double = 24.0): Outcome

    fun areaHeightmap(diameter: Int = 25): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "area_heightmap is not implemented by this avatar")

    fun cubeBitmap(diameter: Int = 15): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "cube_bitmap is not implemented by this avatar")

    fun nodeAt(pos: NodePos): Outcome

    fun findBlocks(name: String, radius: Int = 32, limit: Int = 20): Outcome

    fun map(y: Int? = null, radius: Int = 12, view: MapView = MapView.TOP): Outcome

    fun lookAround(radius: Int = 16): Outcome

    fun pathCheck(target: NodePos): Outcome

    fun recipes(output: String? = null, ingredient: String? = null, craftableOnly: Boolean = false): Outcome

    fun describe(item: String): Outcome

    /**
     * For each set of materials (`item` or `group:name` mapped to a count) whether the carried items cover it:
     * `data["covered"]` is a list of booleans in the same order.
     */
    fun covers(needs: List<Map<String, Int>>): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "covers is not implemented by this avatar")

    /** Drains unread chat lines (at most 100). */
    fun chatRead(): Outcome

    // ---- chat and waiting -----------------------------------------------------------------------------------
    suspend fun chat(message: String): Outcome

    /** Stays put for [seconds], returning early when hurt. */
    suspend fun wait(seconds: Double): Outcome

    // ---- movement (one at a time; a second call fails with BUSY unless [preempt]) ---------------------------
    suspend fun goto(target: NodePos, tolerance: Double = 1.0, timeoutSeconds: Double = 180.0, preempt: Boolean = false, progress: Progress = Progress.NONE, digThrough: Boolean = false): Outcome

    suspend fun lookAt(target: NodePos? = null, entityId: Int? = null): Outcome

    suspend fun look(yawDegrees: Double, pitchDegrees: Double): Outcome

    /** Holds raw keys (`forward`, `back`, `left`, `right`, `jump`, `sneak`, `sprint`, `dig`, `place`, `zoom`) for [seconds]. */
    suspend fun holdKeys(keys: Set<String>, seconds: Double): Outcome

    /** Cancels the running movement job and releases every key. */
    suspend fun stop(): Outcome

    // ---- acting on the world --------------------------------------------------------------------------------
    suspend fun dig(pos: NodePos, timeoutSeconds: Double = 30.0, tool: String? = null, collect: Boolean = true, progress: Progress = Progress.NONE): Outcome

    suspend fun digBatch(positions: List<NodePos>, timeoutSeconds: Double = 30.0, progress: Progress = Progress.NONE): Outcome

    /** Fills the cell [pos] with [item] (default: the item in the selected slot). */
    suspend fun place(pos: NodePos, item: String? = null, against: NodePos? = null, sneak: Boolean = false, facingYaw: Double? = null): Outcome

    suspend fun placeBatch(positions: List<NodePos>, item: String? = null, progress: Progress = Progress.NONE): Outcome

    /** Right-clicks a node: doors, levers, buttons, chests, crafting tables. */
    suspend fun setRespawn(): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "set_respawn is not implemented by this avatar")

    suspend fun interact(pos: NodePos, sneak: Boolean = false, item: String? = null): Outcome

    suspend fun mineToDepth(targetY: Int, timeoutSeconds: Double = 900.0, progress: Progress = Progress.NONE): Outcome

    suspend fun respawn(): Outcome

    // ---- items ----------------------------------------------------------------------------------------------
    suspend fun selectSlot(slot: Int): Outcome

    suspend fun moveItem(from: SlotRef, to: SlotRef, count: Int? = null, container: ContainerRef? = null): Outcome

    suspend fun craft(item: String, times: Int = 1): Outcome

    suspend fun openCraftingTable(pos: NodePos): Outcome

    suspend fun smelt(pos: NodePos, item: String, fuel: String, count: Int = 1, timeoutSeconds: Double = 180.0, progress: Progress = Progress.NONE): Outcome

    suspend fun equipArmor(item: String? = null, unequip: Boolean = false): Outcome

    suspend fun eat(item: String? = null): Outcome

    suspend fun useItem(item: String? = null, mode: String = "use", seconds: Double = 0.0, target: NodePos? = null, entityId: Int? = null): Outcome

    suspend fun drop(item: String, count: Int? = null, all: Boolean = false): Outcome

    suspend fun give(player: String, item: String, count: Int? = null, timeoutSeconds: Double = 60.0, progress: Progress = Progress.NONE): Outcome

    suspend fun container(pos: NodePos, action: String, item: String? = null, count: Int? = null): Outcome

    /**
     * Opens several containers (the given [positions], or every chest within [radius] nodes when null) and returns the
     * contents of all of them at once with totals per item. [action] is `list`, or `sort` to merge partial stacks
     * of the same item and pack the stacks to the front of each container first.
     */
    suspend fun containers(positions: List<NodePos>? = null, radius: Double = 8.0, action: String = "list"): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "containers is not implemented by this avatar")

    /** Reads the text of signs (and other text labels) within [radius] nodes (at most 10) of the avatar. */
    fun readSigns(radius: Int): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "read_signs is not implemented by this avatar")

    /** Dumps a cuboid as a material legend plus slices from the bottom to the top (a blueprint of what stands there). */
    fun scanRegion(from: NodePos, to: NodePos, ignore: List<String>): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "scan_region is not implemented by this avatar")

    /** Places blocks on the non-solid nodes of a cuboid (solid, hollow, walls, floor or roof), bottom layer first. */
    suspend fun fillRegion(from: NodePos, to: NodePos, mode: String, item: String?, timeoutSeconds: Double, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "fill_region is not implemented by this avatar")

    /** Gets logs from the nearest reachable tree (walks up, cuts the lowest log, collects; a dirt column for a floating trunk). */
    /** Walks next to the nearest reachable tree (only the walking). */
    suspend fun gotoTree(radius: Int, timeoutSeconds: Double, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "goto_tree is not implemented by this avatar")

    suspend fun chopTree(radius: Int, timeoutSeconds: Double, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "chop_tree is not implemented by this avatar")

    /** Jumps and places a block under the feet [height] times: a one-wide column to get out of a pit or reach something above. */
    suspend fun columnBelow(height: Int, item: String?, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "column_below is not implemented by this avatar")

    /** Bridges a gap at the level of the feet to x,z (x first, then z): sneaks and places blocks ahead by coordinates, stepping onto each. */
    suspend fun buildBridge(x: Int, z: Int, item: String?, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "build_bridge is not implemented by this avatar")

    /** Digs a straight tunnel (2 high, 1 wide) forward, reporting ores and hanging torches on the right wall. */
    suspend fun digForward(direction: String, length: Int, torchEvery: Int, timeoutSeconds: Double, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "dig_forward is not implemented by this avatar")

    /** Digs out the selected nodes of a cuboid, top layer first. */
    suspend fun digRegion(from: NodePos, to: NodePos, mode: String, timeoutSeconds: Double, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "dig_region is not implemented by this avatar")

    /** Ranks nearby patches by how many nodes must change to make them a flat floor with free headroom. */
    fun findFlatPatch(width: Int, depth: Int, height: Int, radius: Int, centre: NodePos?, limit: Int, maxCost: Int?, levelY: Int? = null): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "find_flat_patch is not implemented by this avatar")

    suspend fun recoverItems(timeoutSeconds: Double = 60.0, progress: Progress = Progress.NONE): Outcome

    // ---- fighting -------------------------------------------------------------------------------------------
    /** Right-clicks an entity with the wielded item (shear a sheep, feed an animal). */
    suspend fun useEntity(entityId: Int?, name: String?, item: String?): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "use_entity is not implemented by this avatar")

    suspend fun attack(entityId: Int? = null, name: String? = null, hits: Int = 20, timeoutSeconds: Double = 30.0, retreatHp: Int = 6, progress: Progress = Progress.NONE): Outcome

    suspend fun shoot(entityId: Int? = null, target: NodePos? = null, weapon: String? = null, charge: Double = 1.0): Outcome

    suspend fun defend(radius: Double = 8.0, timeoutSeconds: Double = 60.0, progress: Progress = Progress.NONE): Outcome

    /** Like [defend] but by the given threat strategies (see [reactToThreats]), repeated until the mobs are gone. */
    suspend fun defendWith(strategies: List<String>, radius: Double = 8.0, timeoutSeconds: Double = 60.0, progress: Progress = Progress.NONE): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "defend with strategies is not implemented by this avatar")

    /**
     * If a hostile mob is within [triggerDistance], performs the first of [strategies] that is possible now
     * (hit_if_weapon_then_run, run_away, call_for_help, build_wall, dig_and_hide, build_column). With
     * [watchSeconds] > 0 the same order also stays armed as a reflex for that long.
     */
    /**
     * The standing combat policy (ATTACK_ON_SPOT, ATTACK_ENEMIES, ATTACK_APPROACHING, RUN_AWAY, or DEFAULT for the built-in reflexes): the avatar
     * carries it out by itself, taking the body from any running action, until the mobs are dead or gone. With a null [policy] it only reports.
     */
    fun combatPolicy(policy: String?, distance: Double?, retreatHp: Int?): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "combat_policy is not implemented by this avatar")

    suspend fun reactToThreats(strategies: List<String>, triggerDistance: Double = 6.0, watchSeconds: Double = 0.0): Outcome =
        Outcome.fail(FailureReason.NOT_IMPLEMENTED, "threat strategies are not implemented by this avatar")
}
