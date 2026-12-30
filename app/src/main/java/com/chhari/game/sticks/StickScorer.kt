package com.chhari.game.sticks

import java.util.UUID

/**
 * Traditional Chhari 4-stick scoring system:
 * - 1 white side up -> 1 point  (ends extra-throw sequence)
 * - 2 white sides   -> 2 points (ends extra-throw sequence)
 * - 3 white sides   -> 3 points (ends extra-throw sequence)
 * - 4 white sides   -> 8 points (grants extra throw!)
 * - 0 white sides   -> Chari = 4 points (grants extra throw!)
 */
object StickScorer {

    fun calculateScore(whiteSideCount: Int): Int = when (whiteSideCount) {
        0 -> 4 // Chari
        1 -> 1
        2 -> 2
        3 -> 3
        4 -> 8
        else -> throw IllegalArgumentException("Invalid white side count: $whiteSideCount (must be 0..4)")
    }

    fun isExtraThrow(score: Int): Boolean = score == 4 || score == 8

    fun isEntryQualifying(score: Int): Boolean = score == 1 || score == 4 || score == 8

    /**
     * Produces a fair stick throw where the returned score STRICTLY matches
     * the count of `true` values in [StickThrow.stickWhiteSidesUp].
     */
    fun generateThrow(
        random: StickRandomSource = FairStickRandomSource(),
        throwStyle: ThrowStyle = ThrowStyle.NORMAL,
        throwId: String = UUID.randomUUID().toString(),
    ): StickThrow {
        val faces = List(4) { random.nextBoolean() }
        return fromFaces(
            stickWhiteSidesUp = faces,
            throwStyle = throwStyle,
            throwId = throwId,
            seed = random.nextLong(),
        )
    }

    fun fromFaces(
        stickWhiteSidesUp: List<Boolean>,
        throwStyle: ThrowStyle = ThrowStyle.NORMAL,
        throwId: String = UUID.randomUUID().toString(),
        seed: Long = 0L,
    ): StickThrow {
        require(stickWhiteSidesUp.size == 4) { "Chhari uses exactly 4 sticks" }
        val whiteCount = stickWhiteSidesUp.count { it }
        val score = calculateScore(whiteCount)
        return StickThrow(
            throwId = throwId,
            stickWhiteSidesUp = stickWhiteSidesUp.toList(),
            whiteSideCount = whiteCount,
            score = score,
            isChari = whiteCount == 0,
            isExtraThrow = isExtraThrow(score),
            throwStyle = throwStyle,
            animationState = StickAnimationState.SETTLED,
            seed = seed,
        )
    }
}
