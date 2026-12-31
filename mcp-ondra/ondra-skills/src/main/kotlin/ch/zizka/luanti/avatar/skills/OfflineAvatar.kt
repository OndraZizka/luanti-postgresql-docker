package ch.zizka.luanti.avatar.skills

import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.AvatarState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** An avatar that is not in a world: every operation fails with NOT_CONNECTED. A stand-in before `connect`, and a test double. */
open class OfflineAvatar(protected val why: String = "not connected to a Luanti server; call connect first") : AvatarApi {
    override fun state() = AvatarState()

    override val events: Flow<AvatarEvent> = emptyFlow()

    protected fun refuse(): Outcome = Outcome.fail(FailureReason.NOT_CONNECTED, why)

    override suspend fun connect(request: ConnectRequest) = refuse()
    override suspend fun disconnect() = Outcome.done(mapOf("connected" to false))
    override fun status() = refuse()
    override fun inventory() = refuse()
    override fun entities(radius: Double) = refuse()
    override fun covers(needs: List<Map<String, Int>>) = refuse()
    override suspend fun reactToThreats(strategies: List<String>, triggerDistance: Double, watchSeconds: Double) = refuse()
    override fun nodeAt(pos: NodePos) = refuse()
    override fun findBlocks(name: String, radius: Int, limit: Int) = refuse()
    override fun map(y: Int?, radius: Int, view: MapView) = refuse()
    override fun lookAround(radius: Int) = refuse()
    override fun pathCheck(target: NodePos) = refuse()
    override fun recipes(output: String?, ingredient: String?, craftableOnly: Boolean) = refuse()
    override fun describe(item: String) = refuse()
    override fun chatRead() = refuse()
    override suspend fun chat(message: String) = refuse()
    override suspend fun wait(seconds: Double) = refuse()
    override suspend fun goto(target: NodePos, tolerance: Double, timeoutSeconds: Double, preempt: Boolean, progress: Progress, digThrough: Boolean) = refuse()
    override suspend fun lookAt(target: NodePos?, entityId: Int?) = refuse()
    override suspend fun look(yawDegrees: Double, pitchDegrees: Double) = refuse()
    override suspend fun holdKeys(keys: Set<String>, seconds: Double) = refuse()
    override suspend fun stop() = refuse()
    override suspend fun dig(pos: NodePos, timeoutSeconds: Double, tool: String?, collect: Boolean, progress: Progress) = refuse()
    override suspend fun digBatch(positions: List<NodePos>, timeoutSeconds: Double, progress: Progress) = refuse()
    override suspend fun place(pos: NodePos, item: String?, against: NodePos?, sneak: Boolean, facingYaw: Double?) = refuse()
    override suspend fun placeBatch(positions: List<NodePos>, item: String?, progress: Progress) = refuse()
    override suspend fun interact(pos: NodePos, sneak: Boolean, item: String?) = refuse()
    override suspend fun mineToDepth(targetY: Int, timeoutSeconds: Double, progress: Progress) = refuse()
    override suspend fun respawn() = refuse()
    override suspend fun selectSlot(slot: Int) = refuse()
    override suspend fun moveItem(from: SlotRef, to: SlotRef, count: Int?, container: ContainerRef?) = refuse()
    override suspend fun craft(item: String, times: Int) = refuse()
    override suspend fun openCraftingTable(pos: NodePos) = refuse()
    override suspend fun smelt(pos: NodePos, item: String, fuel: String, count: Int, timeoutSeconds: Double, progress: Progress) = refuse()
    override suspend fun equipArmor(item: String?, unequip: Boolean) = refuse()
    override suspend fun eat(item: String?) = refuse()
    override suspend fun useItem(item: String?, mode: String, seconds: Double, target: NodePos?, entityId: Int?) = refuse()
    override suspend fun drop(item: String, count: Int?, all: Boolean) = refuse()
    override suspend fun give(player: String, item: String, count: Int?, timeoutSeconds: Double, progress: Progress) = refuse()
    override suspend fun container(pos: NodePos, action: String, item: String?, count: Int?) = refuse()
    override suspend fun containers(positions: List<NodePos>?, radius: Double, action: String) = refuse()
    override suspend fun recoverItems(timeoutSeconds: Double, progress: Progress) = refuse()
    override suspend fun attack(entityId: Int?, name: String?, hits: Int, timeoutSeconds: Double, retreatHp: Int, progress: Progress) = refuse()
    override suspend fun shoot(entityId: Int?, target: NodePos?, weapon: String?, charge: Double) = refuse()
    override suspend fun defend(radius: Double, timeoutSeconds: Double, progress: Progress) = refuse()
}
