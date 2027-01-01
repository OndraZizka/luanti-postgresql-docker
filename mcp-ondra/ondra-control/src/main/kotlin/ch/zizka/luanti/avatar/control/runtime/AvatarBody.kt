package ch.zizka.luanti.avatar.control.runtime

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.control.physics.PlayerBodyState
import ch.zizka.luanti.avatar.control.physics.PlayerPhysics
import ch.zizka.luanti.avatar.control.physics.WorldView
import ch.zizka.luanti.avatar.protocol.command.MovementParams
import ch.zizka.luanti.avatar.protocol.command.PlayerPos
import ch.zizka.luanti.avatar.protocol.command.PlayerPose
import ch.zizka.luanti.avatar.session.AvatarSession
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import ch.zizka.luanti.avatar.world.state.AvatarEvent
import ch.zizka.luanti.avatar.world.state.LinkState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/** What a controller wants for the next tick. */
sealed interface Drive {
    data class Go(val input: InputState, val yawDegrees: Double, val pitchDegrees: Double? = null) : Drive

    data class Finish(val note: String = "") : Drive
}

/** Steers the body from inside the tick loop, so inputs are applied with the exact `dt` of each step. */
fun interface TickController {
    fun tick(body: PlayerBodyState, dt: Double): Drive
}

/**
 * The right to move the avatar. Exactly one lease exists at a time; the holder sets [input] and facing, or installs a
 * [controller] that does so every tick. Releasing restores a neutral input.
 */
class Lease internal constructor(val owner: String, private val body: AvatarBody) {
    @Volatile
    var input: InputState = InputState()

    @Volatile
    var controller: TickController? = null

    @Volatile
    internal var finished: CompletableDeferred<String> = CompletableDeferred()

    /** Completes with the controller's finish note, or "released" / "preempted". */
    val done: CompletableDeferred<String> get() = finished

    fun release(note: String = "released") = body.release(this, note)

    val active: Boolean get() = body.holder === this
}

/**
 * The avatar's physical presence: position, facing, held keys, and the 20 Hz loop that integrates physics and
 * sends PLAYERPOS. All movement goes through a [Lease]; reading [state] is free.
 */
class AvatarBody(
    private val session: AvatarSession,
    private val scope: CoroutineScope,
    private val world: WorldView,
    private val nowNanos: () -> Long = System::nanoTime,
    private val physics: PlayerPhysics = PlayerPhysics(),
) {
    @Volatile
    var state: PlayerBodyState = PlayerBodyState(Vec3d.ZERO)
        private set

    @Volatile
    var yawDegrees: Double = 0.0
        private set

    @Volatile
    var pitchDegrees: Double = 0.0
        private set

    @Volatile
    var holder: Lease? = null
        private set

    private var loop: Job? = null
    private var lastPoseSent = 0L
    private var lastKeys = -1
    private var sentIdentical = 0
    private val ticks = java.util.concurrent.atomic.AtomicLong()

    val tickCount: Long get() = ticks.get()

    /** Keys held right now (for the pose and for INTERACT packets). */
    val keys: Int get() = holder?.input?.keyBits() ?: 0

    fun start() {
        if (loop?.isActive == true) return
        session.poseSupplier = { null } // this loop sends the poses
        loop = scope.launch(CoroutineName("avatar-tick")) { runLoop() }
        scope.launch(CoroutineName("avatar-teleports")) {
            session.events.collect { e -> if (e is AvatarEvent.Teleported) teleport(e.position) }
        }
    }

    fun stop() {
        loop?.cancel()
        holder?.let { release(it, "body stopped") }
    }

    /** Takes the lease; null if someone else holds it and [preempt] is false. */
    @Synchronized
    fun acquire(owner: String, preempt: Boolean = false): Lease? {
        val current = holder
        if (current != null) {
            if (!preempt) return null
            current.finished.complete("preempted")
        }
        return Lease(owner, this).also { holder = it }
    }

    @Synchronized
    internal fun release(lease: Lease, note: String) {
        if (holder !== lease) return
        holder = null
        lease.controller = null
        lease.finished.complete(note)
    }

    /** Points the avatar. Allowed any time; a controller may override it on its next tick. */
    fun face(yaw: Double, pitch: Double) {
        yawDegrees = normalizeYaw(yaw)
        pitchDegrees = pitch.coerceIn(-90.0, 90.0)
    }

    /** Server teleport: adopt the position and forget momentum. */
    fun teleport(position: Vec3d) {
        val a = session.data.value.avatar
        state = PlayerBodyState(position)
        face(a.yawDegrees, a.pitchDegrees)
    }

    /** Eye position for rays; the real eye height comes from our player object's properties. */
    fun eye(): Vec3d {
        val eyeHeight = session.data.value.selfProps?.eyeHeight?.toDouble() ?: 1.625
        val p = state.position
        return Vec3d(p.x, p.y + eyeHeight, p.z)
    }

    fun pose(): PlayerPose {
        val s = state
        val input = (holder?.input ?: InputState()).sprintingWhenMoving()
        return PlayerPose(
            s.position.x, s.position.y, s.position.z, s.velocity.x, s.velocity.y, s.velocity.z,
            pitchDegrees = pitchDegrees, yawDegrees = yawDegrees, keys = input.keyBits(),
            movementSpeed = if (input.moving) 1f else 0f, movementDirection = input.moveAngle,
        )
    }

    private suspend fun runLoop() {
        var last = nowNanos()
        while (true) {
            delay(TICK_MILLIS)
            val now = nowNanos()
            val dt = ((now - last) / 1e9).coerceIn(0.0, MAX_DT)
            last = now
            tick(dt, now)
        }
    }

    private suspend fun tick(dt: Double, nowNanos: Long) {
        val data = session.data.value
        val link = data.avatar.link
        if (!data.spawned || (link != LinkState.IN_GAME && link != LinkState.DEAD)) return
        ticks.incrementAndGet()
        if (state.position == Vec3d.ZERO && data.avatar.position != Vec3d.ZERO) teleport(data.avatar.position)

        val lease = holder
        lease?.controller?.let { c ->
            when (val d = c.tick(state, dt)) {
                is Drive.Go -> {
                    lease.input = d.input
                    face(d.yawDegrees, d.pitchDegrees ?: pitchDegrees)
                }
                is Drive.Finish -> release(lease, d.note.ifEmpty { "finished" })
            }
        }
        val input = if (link == LinkState.DEAD) InputState() else (holder?.input ?: InputState()).sprintingWhenMoving()
        val params = data.movement
        if (params != null && link != LinkState.DEAD) {
            val o = data.physics
            val effective = if (o == null) params else scale(params, o.speed, o.gravity, o.jump)
            val fast = "fast" in data.privileges
            state = physics.step(state, input, yawDegrees, dt, effective, world, fast)
            if (state.fallDamage > 0) onLanded(state.fallDamage)
        }
        sendPose(nowNanos, data.sendInterval)
    }

    private suspend fun onLanded(damage: Double) {
        // Mineclonia applies fall damage on the server from the position stream; the engine's own TOSERVER_DAMAGE
        // report is not needed (and would double the damage), so this only exists as a hook for future games.
    }

    private suspend fun sendPose(now: Long, interval: Float) {
        val pose = pose()
        val dueNanos = (interval * 1e9).toLong()
        val changed = pose.keys != lastKeys
        if (!changed && now - lastPoseSent < dueNanos) return
        lastPoseSent = now
        lastKeys = pose.keys
        session.send(PlayerPos(pose))
    }

    private fun scale(p: MovementParams, speed: Float, gravity: Float, jump: Float) = p.copy(
        speedWalk = p.speedWalk * speed, speedCrouch = p.speedCrouch * speed, speedFast = p.speedFast * speed,
        speedClimb = p.speedClimb * speed, speedJump = p.speedJump * jump, gravity = p.gravity * gravity,
    )

    private fun normalizeYaw(y: Double): Double {
        var r = y % 360.0
        if (r < 0) r += 360.0
        return r
    }

    companion object {
        const val TICK_MILLIS = 50L
        const val MAX_DT = 0.1
    }
}
