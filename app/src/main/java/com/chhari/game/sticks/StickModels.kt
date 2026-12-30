package com.chhari.game.sticks

import kotlinx.serialization.Serializable
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Physical wooden stick arrangement order chosen by the player before throwing.
 * Visual arrangement only — never biases the random outcome.
 */
@Serializable
data class StickArrangement(
    val stickOrder: List<Int> = listOf(0, 1, 2, 3),
    val flipPreview: List<Boolean> = listOf(false, true, false, true),
) {
    companion object {
        val DEFAULT = StickArrangement()
    }
}

@Serializable
enum class ThrowStyle(
    val initialLift: Float,
    val horizontalSpread: Float,
    val spinTurns: Float,
    val bounceCount: Int,
    val durationMs: Int,
) {
    NORMAL(initialLift = 1.0f, horizontalSpread = 1.0f, spinTurns = 3.0f, bounceCount = 2, durationMs = 1150),
    GENTLE_DROP(initialLift = 0.65f, horizontalSpread = 0.65f, spinTurns = 1.8f, bounceCount = 1, durationMs = 950),
    STRONG_THROW(initialLift = 1.38f, horizontalSpread = 1.35f, spinTurns = 4.6f, bounceCount = 3, durationMs = 1350),
    FAST_THROW(initialLift = 0.85f, horizontalSpread = 1.15f, spinTurns = 4.2f, bounceCount = 2, durationMs = 700),
}

@Serializable
enum class StickAnimationState {
    IDLE,
    ARRANGING,
    THROWING,
    SETTLED,
}

@Serializable
data class StickThrow(
    val throwId: String,
    /** Which of the 4 sticks landed with white/flat side facing UP. Always matches whiteSideCount! */
    val stickWhiteSidesUp: List<Boolean>,
    val whiteSideCount: Int,
    val score: Int,
    val isChari: Boolean,
    val isExtraThrow: Boolean,
    val throwStyle: ThrowStyle = ThrowStyle.NORMAL,
    val animationState: StickAnimationState = StickAnimationState.SETTLED,
    val seed: Long = 0L,
) {
    val isEntryQualifying: Boolean
        get() = score == 1 || score == 4 || score == 8
}

/** Injectable random interface for deterministic unit tests and fair runtime RNG. */
interface StickRandomSource {
    fun nextBoolean(): Boolean
    fun nextLong(): Long
    fun nextFloat(): Float
}

class FairStickRandomSource : StickRandomSource {
    private val secureRandom = SecureRandom()
    override fun nextBoolean(): Boolean = secureRandom.nextBoolean()
    override fun nextLong(): Long = secureRandom.nextLong()
    override fun nextFloat(): Float = secureRandom.nextFloat()
}

class SeededStickRandomSource(seed: Long) : StickRandomSource {
    private val random = Random(seed)
    override fun nextBoolean(): Boolean = random.nextBoolean()
    override fun nextLong(): Long = random.nextLong()
    override fun nextFloat(): Float = random.nextFloat()
}
