package com.chhari.game.game_engine

import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.game_rules.NoMoveReason
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerRuntimeState
import com.chhari.game.sticks.StickArrangement
import com.chhari.game.sticks.StickThrow
import com.chhari.game.sticks.ThrowStyle
import com.chhari.game.teams.Team
import kotlinx.serialization.Serializable

@Serializable
enum class GotiStatus {
    HOME,
    KACHI,
    PAKKI,
    FINISHED,
}

@Serializable
data class Goti(
    val gotiId: String,
    val ownerPlayerId: String,
    val slotIndex: Int,
    val currentNodeId: String? = null,
    val status: GotiStatus = GotiStatus.HOME,
    val isStacked: Boolean = false,
    val stackPartnerGotiId: String? = null,
    val isProtected: Boolean = false,
    val completedOuterCircuits: Int = 0,
    /** Steps completed along the outer circuit since leaving HOME (0..outerCircuitLength). */
    val outerStepsTaken: Int = 0,
    /** True once the goti has turned into its player-exclusive inner route. */
    val isInInnerRoute: Boolean = false,
)

@Serializable
enum class GameStatus {
    NOT_STARTED,
    IN_PROGRESS,
    PAUSED,
    FINISHED,
}

@Serializable
enum class TurnPhase {
    /** Waiting for active player to arrange/throw sticks (or throw again after 4/8). */
    THROWING,

    /** Sticks settled; player is distributing accumulated points and/or capture bonus. */
    MOVING,

    /** No legal move exists; awaiting auto/tap advance to next player. */
    NO_LEGAL_MOVES,

    /** Match finished. */
    GAME_OVER,
}

/**
 * Complete serializable game state (independent of UI and ready for local save/resume
 * or future online multiplayer synchronization).
 */
@Serializable
data class GameState(
    val matchId: String,
    val gameMode: GameMode,
    val kuttMode: KuttMode,
    val captureBonusMode: CaptureBonusMode,
    val players: List<Player>,
    val teams: List<Team> = emptyList(),
    val activePlayerIndex: Int = 0,
    val turnPhase: TurnPhase = TurnPhase.THROWING,
    val gameStatus: GameStatus = GameStatus.IN_PROGRESS,
    val turnNumber: Int = 1,
    /** Individual throws in the current turn sequence (e.g. Chari=4, 8, 2). */
    val currentTurnThrows: List<StickThrow> = emptyList(),
    /** Total ordinary points rolled in the current turn. */
    val currentTurnPoints: Int = 0,
    /** Remaining ordinary points left to distribute this turn. */
    val remainingPoints: Int = 0,
    /** Unspent entry-qualifying throw triggers (1, 4, or 8) in the current turn. */
    val remainingEntryTriggers: Int = 0,
    /** Separate +4 capture bonus pool (never merged with ordinary points). */
    val captureBonusPoints: Int = 0,
    /** If captureBonusMode == SAME_GOTI_ONLY, restricts bonus spending to this goti. */
    val captureBonusGotiId: String? = null,
    /** Ensures at most ONE +4 capture bonus is awarded per turn/movement. */
    val captureBonusAwardedThisTurn: Boolean = false,
    /** Per-player runtime stats & independent inner-route locks. */
    val playerStates: Map<String, PlayerRuntimeState> = emptyMap(),
    /** Convenience mirror of route lock states (playerId -> unlocked). */
    val routeLockStates: Map<String, Boolean> = emptyMap(),
    /** All 16 gotiyan across all 4 players. */
    val gotiStates: List<Goti> = emptyList(),
    /** Current stick arrangement order before next throw. */
    val stickArrangement: StickArrangement = StickArrangement.DEFAULT,
    /** Selected throwing style for visual physics (does not bias RNG). */
    val selectedThrowStyle: ThrowStyle = ThrowStyle.NORMAL,
    val noMoveReason: NoMoveReason? = null,
    val winnerId: String? = null,
    val winnerTeamId: String? = null,
    val matchStartTimeMillis: Long = 0L,
    val matchDurationMillis: Long = 0L,
    val totalCapturesInMatch: Int = 0,
    val actionSequence: Long = 0L,
) {
    val activePlayer: Player
        get() = players[activePlayerIndex.coerceIn(players.indices)]

    val activePlayerId: String
        get() = activePlayer.playerId

    val activePlayerState: PlayerRuntimeState
        get() = playerStates[activePlayerId] ?: PlayerRuntimeState(activePlayerId)

    fun isInnerRouteUnlocked(playerId: String): Boolean =
        kuttMode == KuttMode.NO_KUTT_REQUIRED || (routeLockStates[playerId] == true)

    fun gotiyanFor(playerId: String): List<Goti> =
        gotiStates.filter { it.ownerPlayerId == playerId }.sortedBy { it.slotIndex }

    fun gotiById(gotiId: String): Goti? =
        gotiStates.find { it.gotiId == gotiId }

    fun activeGotiyanOnBoard(playerId: String): List<Goti> =
        gotiStates.filter {
            it.ownerPlayerId == playerId &&
                (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI)
        }

    fun finishedCount(playerId: String): Int =
        gotiStates.count { it.ownerPlayerId == playerId && it.status == GotiStatus.FINISHED }
}
