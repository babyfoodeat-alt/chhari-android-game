package com.chhari.game.game_rules

import kotlinx.serialization.Serializable

@Serializable
enum class GameMode {
    INDIVIDUAL_4P,
    TEAM_2V2,
}

@Serializable
enum class KuttMode {
    /** Players must capture at least one opponent goti before entering their inner route. */
    KUTT_REQUIRED,

    /** Inner route is unlocked without requiring a capture; capturing & +4 bonus still apply. */
    NO_KUTT_REQUIRED,
}

@Serializable
enum class CaptureBonusMode {
    /** The +4 capture bonus may only be used by the goti that performed the capture. */
    SAME_GOTI_ONLY,

    /** The +4 capture bonus may be used by any eligible goti owned by the player. */
    ANY_GOTI,
}

@Serializable
enum class PointSource {
    ORDINARY,
    CAPTURE_BONUS,
}

@Serializable
enum class MoveRouteChoice {
    /** Enter player's own Home yard -> HOME_SAFE square (uses 1 point + 1 entry trigger). */
    ENTER_FROM_HOME,

    /** Continue around the outer square route. */
    OUTER_LOOP,

    /** Turn inward from own HOME_SAFE into player-exclusive inner route (PAKKI + unlocked). */
    INNER_ROUTE,
}

@Serializable
data class LegalMoveOption(
    val gotiId: String,
    val pointSource: PointSource,
    val steps: Int,
    val routeChoice: MoveRouteChoice,
    val startNodeId: String,
    val destinationNodeId: String,
    val pathNodeIds: List<String>,
    val willCaptureGotiIds: List<String> = emptyList(),
    val willBecomePakki: Boolean = false,
    val willFinish: Boolean = false,
    val willEnterInnerRoute: Boolean = false,
    val willStackWithTeammate: Boolean = false,
)

@Serializable
enum class NoMoveReason {
    NEED_1_4_OR_8_TO_START,
    CANNOT_EXCEED_WINNING_BOX,
    INNER_ROUTE_LOCKED_NEED_KUTT,
    NO_ELIGIBLE_GOTI,
}
