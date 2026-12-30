package com.chhari.game.game_rules

import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.Goti
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.movement.PathTracer
import com.chhari.game.players.PlayerColor
import com.chhari.game.teams.TeamManager

/**
 * Central rules authority for traditional Chhari.
 * Pure functions independent of UI and animations.
 */
object ChhariRules {

    const val GOTIYAN_PER_PLAYER = 4
    const val CAPTURE_BONUS_POINTS = 4
    const val ENTRY_COST_POINTS = 1

    fun canStartGotiFromHome(state: GameState, playerId: String, pointSource: PointSource): Boolean {
        if (pointSource != PointSource.ORDINARY) return false
        if (state.activePlayerId != playerId) return false
        return state.remainingEntryTriggers > 0 && state.remainingPoints >= ENTRY_COST_POINTS
    }

    fun availablePointsFor(state: GameState, goti: Goti, pointSource: PointSource): Int {
        if (goti.ownerPlayerId != state.activePlayerId) return 0
        return when (pointSource) {
            PointSource.ORDINARY -> state.remainingPoints
            PointSource.CAPTURE_BONUS -> {
                if (state.captureBonusPoints <= 0) return 0
                when (state.captureBonusMode) {
                    CaptureBonusMode.ANY_GOTI -> state.captureBonusPoints
                    CaptureBonusMode.SAME_GOTI_ONLY ->
                        if (state.captureBonusGotiId == goti.gotiId) state.captureBonusPoints else 0
                }
            }
        }
    }

    /**
     * Returns ALL legal moves available for the active player across all own gotiyan
     * and both point pools (ordinary remainingPoints + separate captureBonusPoints).
     */
    fun getLegalMoves(
        state: GameState,
        board: BoardGraph = BoardGraph.Default,
        filterGotiId: String? = null,
    ): List<LegalMoveOption> {
        val playerId = state.activePlayerId
        val ownGotiyan = state.gotiyanFor(playerId).let { list ->
            if (filterGotiId != null) list.filter { it.gotiId == filterGotiId } else list
        }
        val moves = mutableListOf<LegalMoveOption>()
        val unlocked = state.isInnerRouteUnlocked(playerId)

        for (goti in ownGotiyan) {
            if (goti.status == GotiStatus.FINISHED) continue

            // 1. Entering from HOME (ordinary points + unspent 1/4/8 entry trigger required)
            if (goti.status == GotiStatus.HOME) {
                if (canStartGotiFromHome(state, playerId, PointSource.ORDINARY)) {
                    val homeSafeId = board.homeSafeNodeId(playerId)
                    val yardId = goti.currentNodeId ?: board.homeYardSlot(playerId, goti.slotIndex)
                    val occupants = state.gotiStates.filter {
                        it.currentNodeId == homeSafeId &&
                            (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI)
                    }
                    val willStack = occupants.any {
                        TeamManager.areTeammates(playerId, it.ownerPlayerId, state.players, state.gameMode)
                    }
                    moves.add(
                        LegalMoveOption(
                            gotiId = goti.gotiId,
                            pointSource = PointSource.ORDINARY,
                            steps = ENTRY_COST_POINTS,
                            routeChoice = MoveRouteChoice.ENTER_FROM_HOME,
                            startNodeId = yardId,
                            destinationNodeId = homeSafeId,
                            pathNodeIds = listOf(homeSafeId),
                            willCaptureGotiIds = emptyList(), // HOME_SAFE is X-marked safe square
                            willBecomePakki = false,
                            willFinish = false,
                            willEnterInnerRoute = false,
                            willStackWithTeammate = willStack,
                        )
                    )
                }
                continue
            }

            // 2. Active gotiyan (KACHI or PAKKI) — evaluate both Ordinary and Capture Bonus pools
            for (source in listOf(PointSource.ORDINARY, PointSource.CAPTURE_BONUS)) {
                val maxPts = availablePointsFor(state, goti, source)
                if (maxPts <= 0) continue

                val homeSafeId = board.homeSafeNodeId(playerId)
                val isAtOwnHome = goti.currentNodeId == homeSafeId && !goti.isInInnerRoute

                if (goti.isInInnerRoute) {
                    // Already inside own inner route -> can ONLY advance toward CENTER_WIN
                    val maxSteps = maxPts.coerceAtMost(board.innerRouteLength(playerId))
                    for (steps in 1..maxSteps) {
                        val trace = PathTracer.traceInnerRoute(board, goti, steps) ?: continue
                        moves.add(
                            PathTracer.toMoveOption(
                                state = state,
                                board = board,
                                goti = goti,
                                pointSource = source,
                                steps = steps,
                                routeChoice = MoveRouteChoice.INNER_ROUTE,
                                trace = trace,
                            )
                        )
                    }
                } else {
                    // On outer route (either KACHI, or PAKKI on HOME_SAFE / continuing outer)
                    // 2a. If PAKKI sitting on own HOME_SAFE and inner route is unlocked -> offer inner route
                    if (goti.status == GotiStatus.PAKKI && isAtOwnHome && unlocked) {
                        val maxInner = maxPts.coerceAtMost(board.innerRouteLength(playerId))
                        for (steps in 1..maxInner) {
                            val trace = PathTracer.traceInnerRoute(board, goti, steps) ?: continue
                            moves.add(
                                PathTracer.toMoveOption(
                                    state = state,
                                    board = board,
                                    goti = goti,
                                    pointSource = source,
                                    steps = steps,
                                    routeChoice = MoveRouteChoice.INNER_ROUTE,
                                    trace = trace,
                                )
                            )
                        }
                    }

                    // 2b. Outer loop movement (always available for KACHI, and optional for PAKKI to stay/loop/chase Kutt)
                    val maxOuter = maxPts.coerceAtMost(board.outerCircuitLength)
                    for (steps in 1..maxOuter) {
                        val trace = PathTracer.traceOuterLoop(board, goti, steps) ?: continue
                        moves.add(
                            PathTracer.toMoveOption(
                                state = state,
                                board = board,
                                goti = goti,
                                pointSource = source,
                                steps = steps,
                                routeChoice = MoveRouteChoice.OUTER_LOOP,
                                trace = trace,
                            )
                        )
                    }
                }
            }
        }
        return moves
    }

    /**
     * Explains clearly why the active player has no legal moves available.
     */
    fun determineNoMoveReason(state: GameState, board: BoardGraph = BoardGraph.Default): NoMoveReason {
        val playerId = state.activePlayerId
        val own = state.gotiyanFor(playerId)
        val activeOnBoard = own.filter { it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI }
        val inHome = own.filter { it.status == GotiStatus.HOME }

        if (activeOnBoard.isEmpty() && inHome.isNotEmpty() && state.remainingEntryTriggers == 0) {
            return NoMoveReason.NEED_1_4_OR_8_TO_START
        }
        if (activeOnBoard.any { it.status == GotiStatus.PAKKI && it.currentNodeId == board.homeSafeNodeId(playerId) } &&
            !state.isInnerRouteUnlocked(playerId)
        ) {
            return NoMoveReason.INNER_ROUTE_LOCKED_NEED_KUTT
        }
        if (activeOnBoard.any { it.isInInnerRoute }) {
            return NoMoveReason.CANNOT_EXCEED_WINNING_BOX
        }
        return NoMoveReason.NO_ELIGIBLE_GOTI
    }

    /** Returns true if playerId has won Individual mode (all 4 own gotiyan FINISHED). */
    fun hasPlayerWon(state: GameState, playerId: String): Boolean =
        state.gotiyanFor(playerId).let { it.size == GOTIYAN_PER_PLAYER && it.all { g -> g.status == GotiStatus.FINISHED } }

    /** Returns winning teamId in Team 2-vs-2 mode (all 8 team gotiyan FINISHED). */
    fun findWinningTeamId(state: GameState): String? {
        if (state.gameMode != GameMode.TEAM_2V2) return null
        return state.teams.firstOrNull { team ->
            val teamGotiyan = state.gotiStates.filter { it.ownerPlayerId in team.memberPlayerIds }
            teamGotiyan.size == GOTIYAN_PER_PLAYER * 2 && teamGotiyan.all { it.status == GotiStatus.FINISHED }
        }?.teamId
    }

    /** Checks if all 4 gotiyan of a player have been eliminated back to HOME (triggers Kutt lock reset). */
    fun areAllGotiyanEliminatedToHome(state: GameState, playerId: String): Boolean {
        val own = state.gotiyanFor(playerId)
        return own.isNotEmpty() && own.all { it.status == GotiStatus.HOME }
    }

    fun defaultPlayerColorsInTurnOrder(): List<PlayerColor> = listOf(
        PlayerColor.YELLOW,
        PlayerColor.BLUE,
        PlayerColor.GREEN,
        PlayerColor.RED,
    )
}
