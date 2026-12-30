package ch.zizka.luanti.avatar.session

import ch.zizka.luanti.avatar.protocol.command.MovementParams
import ch.zizka.luanti.avatar.protocol.defs.InventoryData
import ch.zizka.luanti.avatar.protocol.defs.ItemDefs
import ch.zizka.luanti.avatar.world.nodes.NodeTable
import ch.zizka.luanti.avatar.world.state.AvatarState

/** Everything the server has told us about the avatar, as one immutable value that any thread may read. */
data class SessionData(
    val avatar: AvatarState = AvatarState(),
    val inventory: InventoryData = InventoryData.EMPTY,
    val privileges: Set<String> = emptySet(),
    val movement: MovementParams? = null,
    val players: Set<String> = emptySet(),
    val hotbarSize: Int = 8,
    val nodes: NodeTable = NodeTable.EMPTY,
    val items: ItemDefs = ItemDefs(emptyMap(), emptyMap()),
    /** Seconds between PLAYERPOS packets, from AUTH_ACCEPT. */
    val sendInterval: Float = 0.09f,
    val mapSeed: Long = 0,
    /** Name of the formspec the server last opened for us, cleared when we answer it. */
    val openForm: String? = null,
    val spawned: Boolean = false,
    /** Speed, jump and gravity multipliers the game applies to us (sprint, potions, ...). */
    val physics: ch.zizka.luanti.avatar.protocol.objects.ObjectMessage.PhysicsOverride? = null,
    /** Our own collision box and eye height, from our player object's properties. */
    val selfProps: ch.zizka.luanti.avatar.protocol.objects.ObjectProperties? = null,
)

data class ChatLine(val seq: Long, val timeMillis: Long, val type: Int, val sender: String, val text: String)

/** Bounded log of chat lines with a monotonically increasing sequence number so readers can ask "what is new". */
class ChatLog(private val capacity: Int = 200) {
    private val lines = ArrayDeque<ChatLine>()
    private var next = 1L

    @Synchronized
    fun add(type: Int, sender: String, text: String, timeMillis: Long = System.currentTimeMillis()): ChatLine {
        val line = ChatLine(next++, timeMillis, type, sender, text)
        lines.addLast(line)
        while (lines.size > capacity) lines.removeFirst()
        return line
    }

    /** Lines newer than [afterSeq], oldest first. */
    @Synchronized
    fun since(afterSeq: Long, limit: Int = 50): List<ChatLine> = lines.filter { it.seq > afterSeq }.takeLast(limit)

    @Synchronized
    fun lastSeq(): Long = next - 1
}
