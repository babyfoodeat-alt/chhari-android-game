package com.chhari.game.game_engine

import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.NoMoveReason
import com.chhari.game.game_rules.PointSource
import com.chhari.game.players.PlayerColor
import com.chhari.game.sticks.StickArrangement
import com.chhari.game.sticks.StickThrow
import com.chhari.game.sticks.ThrowStyle
import kotlinx.serialization.Serializable

/**
 * Serializable actions accepted by [ChhariGameEngine].
 * Designing state transitions as explicit Actions keeps the engine decoupled
 * from UI and directly ready for future online multiplayer synchronization.
 */
@Serializable
sealed interface GameAction {
    @Serializable
    data class ArrangeSticks(val arrangement: StickArrangement) : GameAction

    @Serializable
    data class SelectThrowStyle(val throwStyle: ThrowStyle) : GameAction

    @Serializable
    data class ThrowSticks(val throwId: String? = null) : GameAction

    @Serializable
    data class ExecuteMove(
        val gotiId: String,
        val steps: Int,
        val pointSource: PointSource,
        val routeChoice: MoveRouteChoice,
    ) : GameAction

    @Serializable
    data object AdvanceTurn : GameAction

    @Serializable
    data object PauseGame : GameAction

    @Serializable
    data object ResumeGame : GameAction
}

/**
 * Domain events emitted by [ChhariGameEngine] so the UI/animation/audio layers
 * react cleanly without ever calculating rules themselves.
 */
@Serializable
sealed interface GameEvent {
    @Serializable
    data class TurnStarted(val playerId: String, val color: PlayerColor, val turnNumber: Int) : GameEvent

    @Serializable
    data class SticksArranged(val arrangement: StickArrangement) : GameEvent

    @Serializable
    data class SticksThrown(
        val playerId: String,
        val stickThrow: StickThrow,
        val totalAccumulatedPoints: Int,
    ) : GameEvent

    @Serializable
    data class GotiEntered(val gotiId: String, val playerId: String, val nodeId: String) : GameEvent

    @Serializable
    data class GotiMoved(
        val gotiId: String,
        val playerId: String,
        val pathNodeIds: List<String>,
        val steps: Int,
        val pointSource: PointSource,
        val routeChoice: MoveRouteChoice,
    ) : GameEvent

    @Serializable
    data class GotiCaptured(
        val attackerPlayerId: String,
        val attackerGotiId: String,
        val capturedGotiIds: List<String>,
        val capturedOwnerIds: List<String>,
        val bonusAwarded: Boolean,
        val bonusPoints: Int,
        val nodeId: String,
    ) : GameEvent

    @Serializable
    data class GotiBecamePakki(val gotiId: String, val playerId: String, val nodeId: String) : GameEvent

    @Serializable
    data class InnerRouteUnlocked(val playerId: String, val color: PlayerColor) : GameEvent

    @Serializable
    data class InnerRouteLockReset(val playerId: String, val color: PlayerColor) : GameEvent

    @Serializable
    data class TeamStackFormed(val nodeId: String, val gotiIds: List<String>) : GameEvent

    @Serializable
    data class GotiFinished(val gotiId: String, val playerId: String, val finishedCount: Int) : GameEvent

    @Serializable
    data class NoLegalMoves(val playerId: String, val reason: NoMoveReason) : GameEvent

    @Serializable
    data class GameWon(
        val winnerPlayerId: String?,
        val winnerTeamId: String?,
        val totalCaptures: Int,
    ) : GameEvent

    @Serializable
    data class ActionRejected(val reason: String) : GameEvent
}

data class EngineResult(
    val state: GameState,
    val events: List<GameEvent>,
    val accepted: Boolean,
)
