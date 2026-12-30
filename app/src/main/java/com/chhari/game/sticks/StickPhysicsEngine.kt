package com.chhari.game.sticks

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Per-stick interpolated physical pose at normalized progress `t in 0f..1f`.
 * Guarantees that at `t == 1f`, each stick settles cleanly displaying
 * `targetWhiteUp` with zero visual/engine mismatch.
 */
data class StickPose(
    val stickIndex: Int,
    /** Horizontal center normalized in -1f..1f within the throwing tray. */
    val x: Float,
    /** Vertical center normalized in -1f..1f within the throwing tray. */
    val y: Float,
    /** Simulated elevation above board (0 = resting on wood surface). */
    val z: Float,
    /** Rotation around vertical axis (degrees) on the board plane. */
    val yawDeg: Float,
    /** Apparent face flip cosine in -1f..1f (+1 = white/flat up, -1 = wood/straight up). */
    val flipCos: Float,
    val showingWhite: Boolean,
    val settled: Boolean,
)

data class StickTrajectory(
    val stickIndex: Int,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val startYawDeg: Float,
    val endYawDeg: Float,
    val peakHeight: Float,
    val totalHalfFlips: Int,
    val targetWhiteUp: Boolean,
    val bounceCount: Int,
    val phaseOffset: Float,
)

/**
 * Deterministic physics animation generator driven solely by [StickThrow.seed],
 * [StickThrow.stickWhiteSidesUp], and [ThrowStyle].
 */
object StickPhysicsEngine {

    fun buildTrajectories(
        stickThrow: StickThrow,
        arrangement: StickArrangement = StickArrangement.DEFAULT,
    ): List<StickTrajectory> {
        val rng = Random(stickThrow.seed xor 0x5EED_CAFE_1234L)
        val style = stickThrow.throwStyle
        val order = arrangement.stickOrder.takeIf { it.size == 4 } ?: listOf(0, 1, 2, 3)

        // Spread final X positions so sticks never overlap confusingly
        val slotTargets = listOf(-0.66f, -0.22f, 0.22f, 0.66f)
        val shuffledSlots = slotTargets.shuffled(rng)

        return (0 until 4).map { i ->
            val arrangedPos = order.indexOf(i).coerceAtLeast(0)
            val startX = -0.45f + arrangedPos * 0.30f
            val startY = 0.62f
            val targetWhite = stickThrow.stickWhiteSidesUp[i]
            val endX = (shuffledSlots[i] + (rng.nextFloat() - 0.5f) * 0.14f * style.horizontalSpread)
                .coerceIn(-0.76f, 0.76f)
            val endY = ((rng.nextFloat() - 0.5f) * 0.42f * style.horizontalSpread)
                .coerceIn(-0.46f, 0.44f)
            val endYaw = (rng.nextFloat() - 0.5f) * 44f
            val startYaw = (rng.nextFloat() - 0.5f) * 14f

            // Choose half-flips count matching targetWhite when starting from arranged side
            val baseHalfFlips = (style.spinTurns * 2f).toInt().coerceAtLeast(2)
            val startWhite = arrangement.flipPreview.getOrNull(i) ?: false
            var halfFlips = baseHalfFlips + rng.nextInt(0, 3)
            val endsWhite = if (halfFlips % 2 == 0) startWhite else !startWhite
            if (endsWhite != targetWhite) halfFlips += 1

            StickTrajectory(
                stickIndex = i,
                startX = startX,
                startY = startY,
                endX = endX,
                endY = endY,
                startYawDeg = startYaw,
                endYawDeg = endYaw,
                peakHeight = (0.75f + rng.nextFloat() * 0.30f) * style.initialLift,
                totalHalfFlips = halfFlips,
                targetWhiteUp = targetWhite,
                bounceCount = style.bounceCount,
                phaseOffset = rng.nextFloat() * 0.06f,
            )
        }
    }

    fun evaluate(
        trajectories: List<StickTrajectory>,
        progress: Float,
        arrangement: StickArrangement = StickArrangement.DEFAULT,
    ): List<StickPose> {
        val clamped = progress.coerceIn(0f, 1f)
        return trajectories.map { tr ->
            val localT = ((clamped - tr.phaseOffset) / (1f - tr.phaseOffset)).coerceIn(0f, 1f)
            if (localT >= 0.999f) {
                StickPose(
                    stickIndex = tr.stickIndex,
                    x = tr.endX,
                    y = tr.endY,
                    z = 0f,
                    yawDeg = tr.endYawDeg,
                    flipCos = if (tr.targetWhiteUp) 1f else -1f,
                    showingWhite = tr.targetWhiteUp,
                    settled = true,
                )
            } else {
                // Smooth deceleration on plane
                val ease = 1f - (1f - localT) * (1f - localT) * (1f - localT)
                val x = tr.startX + (tr.endX - tr.startX) * ease
                val y = tr.startY + (tr.endY - tr.startY) * ease
                val yaw = tr.startYawDeg + (tr.endYawDeg - tr.startYawDeg) * ease

                // Parabolic toss + damped bounces
                val z = when {
                    localT < 0.52f -> {
                        val u = localT / 0.52f
                        4f * u * (1f - u) * tr.peakHeight
                    }
                    localT < 0.78f && tr.bounceCount >= 1 -> {
                        val u = (localT - 0.52f) / 0.26f
                        4f * u * (1f - u) * tr.peakHeight * 0.34f
                    }
                    localT < 0.92f && tr.bounceCount >= 2 -> {
                        val u = (localT - 0.78f) / 0.14f
                        4f * u * (1f - u) * tr.peakHeight * 0.14f
                    }
                    localT < 0.985f && tr.bounceCount >= 3 -> {
                        val u = (localT - 0.92f) / 0.065f
                        4f * u * (1f - u) * tr.peakHeight * 0.055f
                    }
                    else -> 0f
                }

                // Exact face-flip interpolation ending precisely on targetWhiteUp
                val startWhite = arrangement.flipPreview.getOrNull(tr.stickIndex) ?: false
                val startAngle = if (startWhite) 0.0 else PI
                val spinEase = 1.0 - Math.pow((1.0 - localT.toDouble()), 2.4)
                val angle = startAngle + spinEase * tr.totalHalfFlips * PI
                val flipCos = cos(angle).toFloat()
                val showingWhite = if (abs(flipCos) < 0.001f) tr.targetWhiteUp else flipCos >= 0f

                StickPose(
                    stickIndex = tr.stickIndex,
                    x = x,
                    y = y,
                    z = z,
                    yawDeg = yaw,
                    flipCos = flipCos,
                    showingWhite = showingWhite,
                    settled = false,
                )
            }
        }
    }

    /** Resting poses displayed while idle / arranging sticks before a throw. */
    fun idlePoses(arrangement: StickArrangement): List<StickPose> {
        val order = arrangement.stickOrder.takeIf { it.size == 4 } ?: listOf(0, 1, 2, 3)
        return order.mapIndexed { slot, stickIdx ->
            val whiteUp = arrangement.flipPreview.getOrNull(stickIdx) ?: (stickIdx % 2 == 1)
            StickPose(
                stickIndex = stickIdx,
                x = -0.57f + slot * 0.38f,
                y = 0.08f,
                z = 0f,
                yawDeg = 0f,
                flipCos = if (whiteUp) 1f else -1f,
                showingWhite = whiteUp,
                settled = true,
            )
        }
    }
}
