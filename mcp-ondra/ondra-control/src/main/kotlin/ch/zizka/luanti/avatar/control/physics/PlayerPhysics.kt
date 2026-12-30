package ch.zizka.luanti.avatar.control.physics

import ch.zizka.luanti.avatar.control.InputState
import ch.zizka.luanti.avatar.protocol.command.MovementParams
import ch.zizka.luanti.avatar.protocol.defs.Box
import ch.zizka.luanti.avatar.world.geometry.NodePos
import ch.zizka.luanti.avatar.world.geometry.Vec3d
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Immutable kinematic state. [position] is the player's feet position in node units.
 *
 * [fallDistance] tracks downward travel since leaving the ground. [fallDamage] is non-zero only on the step that
 * lands; it uses the control layer's requested `max(0, fall height - 3)` estimate.
 */
data class PlayerBodyState(
    val position: Vec3d,
    val velocity: Vec3d = Vec3d.ZERO,
    val onGround: Boolean = false,
    val inLiquid: Boolean = false,
    val climbing: Boolean = false,
    val sneaking: Boolean = false,
    val fallDistance: Double = 0.0,
    val fallDamage: Double = 0.0,
)

/**
 * Deterministic, time-injected approximation of Luanti's `LocalPlayer::applyControl` and `LocalPlayer::move`.
 *
 * The body uses the common player box (0.6 wide and 1.77 high), sweeps each movement axis against actual node
 * collision boxes, and treats unloaded nodes as full cubes. It models the default 0.6-node step height, ground/air
 * acceleration, the engine's doubled gravity application, swimming, climbables, and sneak-edge protection.
 *
 * Fall-damage note: Luanti 5.18.1's client reports damage from impact velocity, not directly from height. It combines
 * the player's and landing-node's `fall_damage_add_percent` factors, requires the resulting impact speed to exceed
 * 14 nodes/s, and rounds `(impact speed - 14 nodes/s)` to the `TOSERVER_DAMAGE` amount. Mineclonia applies its own
 * server-side fall handling from the streamed movement, so sending both that result and a separate engine damage
 * report can double-apply damage. This model has neither impact-group nor Mineclonia state; [PlayerBodyState.fallDamage]
 * exposes the requested height estimate (`fallDistance - 3`) as a planning/local-event signal, not as an exact damage
 * packet amount.
 */
class PlayerPhysics {
    /**
     * Advance the body by [dt] seconds using the supplied input and node view.
     *
     * [fast] represents the `fast` privilege; `aux1` alone never enables sprinting.
     */
    fun step(
        state: PlayerBodyState,
        input: InputState,
        yawDegrees: Double,
        dt: Double,
        params: MovementParams,
        world: WorldView,
        fast: Boolean = false,
    ): PlayerBodyState {
        if (dt <= 0.0) return state.copy(fallDamage = 0.0, sneaking = input.sneak)

        val initialPosition = state.position
        val wasOnGround = state.onGround
        val liquidNode = world.node(nodeAt(initialPosition.x, initialPosition.y + 0.5, initialPosition.z))
        val inLiquid = liquidNode?.isLiquid == true
        val climbing = isClimbing(initialPosition, world)
        val sprinting = fast && input.aux1 && !climbing

        val speed = if (sprinting) params.speedFast.toDouble()
        else if (input.sneak && !inLiquid && !climbing) params.speedCrouch.toDouble()
        else params.speedWalk.toDouble()

        val relativeAngle = input.moveAngle.toDouble()
        val yaw = Math.toRadians(yawDegrees)
        val targetX = if (input.moving) speed * (-sin(yaw) * cos(relativeAngle) + cos(yaw) * sin(relativeAngle)) else 0.0
        val targetZ = if (input.moving) speed * (cos(yaw) * cos(relativeAngle) + sin(yaw) * sin(relativeAngle)) else 0.0

        var velocityX = state.velocity.x
        var velocityY = state.velocity.y
        var velocityZ = state.velocity.z
        val horizontalAcceleration = when {
            sprinting -> params.accelFast.toDouble()
            !wasOnGround && !inLiquid && !climbing -> params.accelAir.toDouble()
            else -> params.accelDefault.toDouble()
        }
        val horizontalDeltaX = targetX - velocityX
        val horizontalDeltaZ = targetZ - velocityZ
        val horizontalDeltaLength = hypot(horizontalDeltaX, horizontalDeltaZ)
        val maxHorizontalDelta = max(0.0, horizontalAcceleration * dt)
        if (horizontalDeltaLength > maxHorizontalDelta && horizontalDeltaLength > 0.0) {
            val scale = maxHorizontalDelta / horizontalDeltaLength
            velocityX += horizontalDeltaX * scale
            velocityZ += horizontalDeltaZ * scale
        } else {
            velocityX = targetX
            velocityZ = targetZ
        }

        if (input.jump && wasOnGround && !climbing && !inLiquid && velocityY >= -0.5) {
            velocityY = params.speedJump.toDouble()
        } else if (climbing && input.jump && !input.sneak) {
            velocityY = approach(velocityY, params.speedClimb.toDouble(), params.accelDefault * dt)
        } else if (climbing && input.sneak && !input.jump) {
            velocityY = approach(velocityY, -params.speedClimb.toDouble(), params.accelDefault * dt)
        } else if (inLiquid && input.jump && !input.sneak) {
            velocityY = approach(velocityY, params.speedWalk.toDouble(), params.accelDefault * dt)
        } else if (inLiquid && input.sneak && !input.jump) {
            velocityY = approach(velocityY, -params.speedWalk.toDouble(), params.accelDefault * dt)
        } else if (climbing) {
            velocityY = approach(velocityY, 0.0, params.accelDefault * dt)
        } else {
            val gravity = if (inLiquid) 2.0 * params.liquidSink else 2.0 * params.gravity
            velocityY -= gravity * dt
        }

        val resistance = liquidNode?.let { if (it.moveResistance > 0) it.moveResistance else it.liquidViscosity } ?: 0
        if (resistance > 0) {
            val fluidity = max(0.001, params.fluidity.toDouble())
            val desiredX = -velocityX / fluidity
            val desiredY = -velocityY / fluidity
            val desiredZ = -velocityZ / fluidity
            val desiredLength = sqrt3(desiredX, desiredY, desiredZ)
            if (desiredLength > 0.0) {
                val cap = if (inLiquid) max(0.0, params.fluiditySmooth.toDouble()) else desiredLength
                val amount = min(desiredLength, cap) * 10.0 * dt * (0.7 + 0.3 * resistance)
                val scale = amount / desiredLength
                velocityX += desiredX * scale
                velocityY += desiredY * scale
                velocityZ += desiredZ * scale
            }
        }

        val previousFall = if (wasOnGround || velocityY > 0.0) 0.0 else state.fallDistance
        var position = initialPosition
        var onGround = false
        var landed = false
        var fallDistance = previousFall

        val intendedDx = velocityX * dt
        val intendedDz = velocityZ * dt
        if (input.sneak && wasOnGround && !inLiquid && !climbing && (intendedDx != 0.0 || intendedDz != 0.0)) {
            val (safeDx, safeDz) = limitSneakEdge(position, intendedDx, intendedDz, world)
            position = position.copy(x = position.x + safeDx)
            position = position.copy(z = position.z + safeDz)
            if (abs(safeDx - intendedDx) > EPSILON) velocityX = 0.0
            if (abs(safeDz - intendedDz) > EPSILON) velocityZ = 0.0
        } else {
            val moveX = moveAxis(position, intendedDx, Axis.X, world, wasOnGround)
            position = moveX.position
            if (moveX.collided) velocityX = 0.0
            if (moveX.stepped) onGround = true

            val moveZ = moveAxis(position, intendedDz, Axis.Z, world, wasOnGround)
            position = moveZ.position
            if (moveZ.collided) velocityZ = 0.0
            if (moveZ.stepped) onGround = true
        }

        val intendedDy = velocityY * dt
        val moveY = moveAxis(position, intendedDy, Axis.Y, world, false)
        position = moveY.position
        if (moveY.collided) {
            if (intendedDy < 0.0) {
                onGround = true
                landed = !wasOnGround && previousFall > 0.0
                fallDistance += max(0.0, initialPosition.y - position.y)
            }
            velocityY = 0.0
        } else {
            if (intendedDy < 0.0) fallDistance += -intendedDy
            if (wasOnGround && intendedDy <= 0.0 && hasSupport(position, world, 0.05)) onGround = true
            if (onGround) fallDistance = 0.0
        }

        if (!onGround && moveY.collided && intendedDy >= 0.0) {
            velocityY = 0.0
        }

        val fallDamage = if (landed) max(0.0, fallDistance - 3.0) else 0.0
        if (landed) fallDistance = 0.0

        return PlayerBodyState(
            position = position,
            velocity = Vec3d(velocityX, velocityY, velocityZ),
            onGround = onGround,
            inLiquid = inLiquid,
            climbing = climbing,
            sneaking = input.sneak,
            fallDistance = fallDistance,
            fallDamage = fallDamage,
        )
    }

    private fun isClimbing(position: Vec3d, world: WorldView): Boolean {
        val feet = world.node(nodeAt(position.x, position.y + 0.5, position.z))
        val lower = world.node(nodeAt(position.x, position.y - 0.2, position.z))
        return feet?.climbable == true || lower?.climbable == true
    }

    private fun limitSneakEdge(position: Vec3d, dx: Double, dz: Double, world: WorldView): Pair<Double, Double> {
        if (hasSupport(position.copy(x = position.x + dx, z = position.z + dz), world, STEP_HEIGHT)) return dx to dz
        var low = 0.0
        var high = 1.0
        repeat(12) {
            val middle = (low + high) * 0.5
            val candidate = position.copy(x = position.x + dx * middle, z = position.z + dz * middle)
            if (hasSupport(candidate, world, STEP_HEIGHT)) low = middle else high = middle
        }
        return dx * low to dz * low
    }

    private fun hasSupport(position: Vec3d, world: WorldView, maxDrop: Double): Boolean {
        val player = bodyBox(position)
        val nearby = boxesAround(
            world,
            position.x - HALF_WIDTH - 0.01,
            position.x + HALF_WIDTH + 0.01,
            position.y - maxDrop - 0.01,
            position.y + 0.02,
            position.z - HALF_WIDTH - 0.01,
            position.z + HALF_WIDTH + 0.01,
        )
        return nearby.any { box ->
            box.maxY <= position.y + 0.02 && box.maxY >= position.y - maxDrop - 0.01 &&
                overlaps(player.minX, player.maxX, box.minX, box.maxX) &&
                overlaps(player.minZ, player.maxZ, box.minZ, box.maxZ)
        }
    }

    private fun moveAxis(
        position: Vec3d,
        delta: Double,
        axis: Axis,
        world: WorldView,
        allowStep: Boolean,
    ): AxisMove {
        if (abs(delta) < EPSILON) return AxisMove(position, false, false)

        val current = bodyBox(position)
        val proposed = offsetBox(current, axis, delta)
        val candidates = boxesAround(
            world,
            min(current.minX, proposed.minX) - 0.01,
            max(current.maxX, proposed.maxX) + 0.01,
            min(current.minY, proposed.minY) - 0.01,
            max(current.maxY, proposed.maxY) + 0.01,
            min(current.minZ, proposed.minZ) - 0.01,
            max(current.maxZ, proposed.maxZ) + 0.01,
        )

        var allowed = delta
        var blocker: CollisionBox? = null
        for (box in candidates) {
            if (!overlapsOtherAxes(current, box, axis)) continue
            val edge = axisMin(current, axis)
            val opposite = axisMax(current, axis)
            val obstacleMin = axisMin(box, axis)
            val obstacleMax = axisMax(box, axis)
            if (delta > 0.0 && opposite <= obstacleMin + EPSILON && opposite + allowed > obstacleMin) {
                val distance = obstacleMin - opposite
                if (distance < allowed) {
                    allowed = max(0.0, distance)
                    blocker = box
                }
            } else if (delta < 0.0 && edge >= obstacleMax - EPSILON && edge + allowed < obstacleMax) {
                val distance = obstacleMax - edge
                if (distance > allowed) {
                    allowed = min(0.0, distance)
                    blocker = box
                }
            }
        }

        if (blocker != null && allowStep && axis != Axis.Y) {
            val rise = blocker.maxY - position.y
            if (rise > EPSILON && rise <= STEP_HEIGHT + EPSILON) {
                val raised = position.copy(y = position.y + rise)
                val raisedBody = bodyBox(raised)
                val movedBody = offsetBox(raisedBody, axis, delta)
                if (candidates.none { intersects(movedBody, it) }) {
                    return AxisMove(offsetPosition(position, axis, delta).copy(y = position.y + rise), false, true)
                }
            }
        }

        return AxisMove(offsetPosition(position, axis, allowed), blocker != null, false)
    }

    private fun boxesAround(
        world: WorldView,
        minX: Double,
        maxX: Double,
        minY: Double,
        maxY: Double,
        minZ: Double,
        maxZ: Double,
    ): List<CollisionBox> {
        val minNodeX = floor(minX - 0.5).toInt()
        val maxNodeX = ceil(maxX + 0.5).toInt()
        val minNodeY = floor(minY - 0.5).toInt()
        val maxNodeY = ceil(maxY + 0.5).toInt()
        val minNodeZ = floor(minZ - 0.5).toInt()
        val maxNodeZ = ceil(maxZ + 0.5).toInt()
        val out = ArrayList<CollisionBox>(32)
        for (y in minNodeY..maxNodeY) {
            for (z in minNodeZ..maxNodeZ) {
                for (x in minNodeX..maxNodeX) {
                    val pos = NodePos(x, y, z)
                    val node = world.node(pos)
                    val boxes = node?.collisionBoxes ?: listOf(Box.FULL)
                    for (shape in boxes) {
                        val box = CollisionBox(
                            x + shape.minX, y + shape.minY, z + shape.minZ,
                            x + shape.maxX, y + shape.maxY, z + shape.maxZ,
                        )
                        if (box.maxX > minX && box.minX < maxX && box.maxY > minY && box.minY < maxY &&
                            box.maxZ > minZ && box.minZ < maxZ
                        ) out += box
                    }
                }
            }
        }
        return out
    }

    private fun bodyBox(position: Vec3d) = CollisionBox(
        position.x - HALF_WIDTH, position.y, position.z - HALF_WIDTH,
        position.x + HALF_WIDTH, position.y + BODY_HEIGHT, position.z + HALF_WIDTH,
    )

    private fun offsetBox(box: CollisionBox, axis: Axis, amount: Double) = when (axis) {
        Axis.X -> box.copy(minX = box.minX + amount, maxX = box.maxX + amount)
        Axis.Y -> box.copy(minY = box.minY + amount, maxY = box.maxY + amount)
        Axis.Z -> box.copy(minZ = box.minZ + amount, maxZ = box.maxZ + amount)
    }

    private fun offsetPosition(position: Vec3d, axis: Axis, amount: Double) = when (axis) {
        Axis.X -> position.copy(x = position.x + amount)
        Axis.Y -> position.copy(y = position.y + amount)
        Axis.Z -> position.copy(z = position.z + amount)
    }

    private fun overlapsOtherAxes(player: CollisionBox, box: CollisionBox, axis: Axis): Boolean = when (axis) {
        Axis.X -> overlaps(player.minY, player.maxY, box.minY, box.maxY) &&
            overlaps(player.minZ, player.maxZ, box.minZ, box.maxZ)
        Axis.Y -> overlaps(player.minX, player.maxX, box.minX, box.maxX) &&
            overlaps(player.minZ, player.maxZ, box.minZ, box.maxZ)
        Axis.Z -> overlaps(player.minX, player.maxX, box.minX, box.maxX) &&
            overlaps(player.minY, player.maxY, box.minY, box.maxY)
    }

    private fun intersects(a: CollisionBox, b: CollisionBox): Boolean =
        overlaps(a.minX, a.maxX, b.minX, b.maxX) &&
            overlaps(a.minY, a.maxY, b.minY, b.maxY) &&
            overlaps(a.minZ, a.maxZ, b.minZ, b.maxZ)

    private fun axisMin(box: CollisionBox, axis: Axis) = when (axis) {
        Axis.X -> box.minX
        Axis.Y -> box.minY
        Axis.Z -> box.minZ
    }

    private fun axisMax(box: CollisionBox, axis: Axis) = when (axis) {
        Axis.X -> box.maxX
        Axis.Y -> box.maxY
        Axis.Z -> box.maxZ
    }

    private fun overlaps(aMin: Double, aMax: Double, bMin: Double, bMax: Double) =
        aMax > bMin + EPSILON && aMin < bMax - EPSILON

    private fun nodeAt(x: Double, y: Double, z: Double) = Vec3d(x, y, z).toNodePos()

    private fun approach(current: Double, target: Double, amount: Double): Double = when {
        current < target -> min(target, current + amount)
        current > target -> max(target, current - amount)
        else -> current
    }

    private fun sqrt3(x: Double, y: Double, z: Double) = kotlin.math.sqrt(x * x + y * y + z * z)

    private data class CollisionBox(
        val minX: Double, val minY: Double, val minZ: Double,
        val maxX: Double, val maxY: Double, val maxZ: Double,
    )

    private data class AxisMove(val position: Vec3d, val collided: Boolean, val stepped: Boolean)

    private enum class Axis { X, Y, Z }

    private companion object {
        const val HALF_WIDTH = 0.3
        const val BODY_HEIGHT = 1.77
        const val STEP_HEIGHT = 0.6
        const val EPSILON = 1e-8
    }
}
