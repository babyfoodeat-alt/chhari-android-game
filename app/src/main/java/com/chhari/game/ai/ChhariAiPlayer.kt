package com.chhari.game.ai

import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.ChhariGameEngine
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_rules.ChhariRules
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.PointSource
import com.chhari.game.players.AiDifficulty
import com.chhari.game.teams.TeamManager
import kotlin.random.Random

/**
 * Fair computer AI player supporting Easy, Medium, and Hard difficulty levels.
 * Uses strictly the same legal move options and game rules as human players —
 * never alters stick outcomes, never cheats, never peeks at RNG.
 */
class ChhariAiPlayer(
    private val board: BoardGraph = BoardGraph.Default,
    private val random: Random = Random.Default,
) {
    fun chooseMove(
        state: GameState,
        difficulty: AiDifficulty = state.activePlayer.aiDifficulty,
    ): LegalMoveOption? {
        val legal = ChhariRules.getLegalMoves(state, board)
        if (legal.isEmpty()) return null
        return when (difficulty) {
            AiDifficulty.EASY -> EasyAiStrategy(random).select(state, legal)
            AiDifficulty.MEDIUM -> MediumAiStrategy(board, random).select(state, legal)
            AiDifficulty.HARD -> HardAiStrategy(board).select(state, legal)
        }
    }
}

private class EasyAiStrategy(private val random: Random) {
    fun select(state: GameState, legal: List<LegalMoveOption>): LegalMoveOption {
        val activeOnBoard = state.activeGotiyanOnBoard(state.activePlayerId).size
        // Simple legal moves: mildly favors finishing, entering home, or moving forward.
        val weighted = legal.sortedByDescending { move ->
            var score = random.nextDouble(0.0, 22.0)
            if (move.willFinish) score += 40.0
            if (move.routeChoice == MoveRouteChoice.ENTER_FROM_HOME) score += if (activeOnBoard == 0) 18.0 else 10.0
            if (move.willBecomePakki) score += 18.0
            score + move.steps * 0.6
        }
        val topPool = weighted.take(minOf(4, weighted.size))
        return topPool[random.nextInt(topPool.size)]
    }
}

private class MediumAiStrategy(
    private val board: BoardGraph,
    private val random: Random,
) {
    fun select(state: GameState, legal: List<LegalMoveOption>): LegalMoveOption {
        val scored = legal.map { move ->
            move to (evaluateMove(state, move, board) + random.nextDouble(0.0, 6.0))
        }.sortedByDescending { it.second }
        return scored.first().first
    }

    private fun evaluateMove(state: GameState, move: LegalMoveOption, board: BoardGraph): Double {
        var score = 0.0
        val playerId = state.activePlayerId
        val destNode = board.getNode(move.destinationNodeId)
        val needUnlock = state.kuttMode == KuttMode.KUTT_REQUIRED && !state.isInnerRouteUnlocked(playerId)

        if (move.willFinish) score += 150.0
        if (move.willBecomePakki) score += 95.0
        if (move.willEnterInnerRoute) score += 80.0
        if (move.willCaptureGotiIds.isNotEmpty()) {
            score += if (needUnlock) 130.0 else 90.0
            score += move.willCaptureGotiIds.size * 20.0
        }
        if (move.willStackWithTeammate) score += 45.0
        if (destNode.isSafe) score += 28.0
        if (move.routeChoice == MoveRouteChoice.ENTER_FROM_HOME) {
            val activeCount = state.activeGotiyanOnBoard(playerId).size
            score += if (activeCount == 0) 75.0 else 36.0
        }
        if (move.pointSource == PointSource.CAPTURE_BONUS) score += 12.0
        // Slight preference for advancing Pakki / closer-to-home gotiyan
        val goti = state.gotiById(move.gotiId)
        if (goti != null && goti.status == GotiStatus.PAKKI) score += 10.0
        score += move.steps * 2.5
        return score
    }
}

private class HardAiStrategy(private val board: BoardGraph) {
    private val evaluator = ChhariGameEngine(board = board)

    fun select(state: GameState, legal: List<LegalMoveOption>): LegalMoveOption {
        val playerId = state.activePlayerId
        val needUnlock = state.kuttMode == KuttMode.KUTT_REQUIRED && !state.isInnerRouteUnlocked(playerId)

        // Score every legal move with lookahead: check immediate value + post-move danger
        // + remaining point-distribution potential (splitting points smartly!).
        return legal.maxBy { move ->
            var score = 0.0
            val destNode = board.getNode(move.destinationNodeId)
            val goti = state.gotiById(move.gotiId)

            // 1. High-value objectives
            if (move.willFinish) score += 260.0
            if (move.willBecomePakki) score += 155.0
            if (move.willEnterInnerRoute) score += 125.0
            if (move.routeChoice == MoveRouteChoice.INNER_ROUTE) score += 45.0 + move.steps * 12.0

            // 2. Capture (Kutt) value — even higher when locked or capturing a PAKKI goti!
            if (move.willCaptureGotiIds.isNotEmpty()) {
                score += if (needUnlock) 210.0 else 135.0
                for (capId in move.willCaptureGotiIds) {
                    val victim = state.gotiById(capId)
                    if (victim != null) {
                        score += when (victim.status) {
                            GotiStatus.PAKKI -> 90.0
                            GotiStatus.KACHI -> victim.outerStepsTaken * 2.2 + 25.0
                            else -> 0.0
                        }
                    }
                }
            }

            // 3. Team protection stack value
            if (move.willStackWithTeammate) {
                score += 75.0
                if (goti?.status == GotiStatus.PAKKI) score += 20.0
            }

            // 4. Safe square bonus vs exposure risk
            if (destNode.isSafe) {
                score += 42.0
            } else {
                // Penalize landing within 1..8 steps behind an active opponent (risk of capture!)
                val threat = estimateCaptureRisk(state, playerId, move.destinationNodeId, move.willStackWithTeammate)
                val exposurePenalty = when (goti?.status) {
                    GotiStatus.PAKKI -> 60.0
                    GotiStatus.KACHI -> 20.0 + (goti.outerStepsTaken * 1.4)
                    else -> 20.0
                }
                score -= threat * exposurePenalty
            }

            // 5. Avoid leaving a teammate exposed when breaking an existing stack unless high reward
            if (goti?.isStacked == true && !move.willCaptureGotiIds.isNotEmpty() && !move.willFinish && !move.willBecomePakki) {
                score -= 18.0
            }

            // 6. Entering from home strategically
            if (move.routeChoice == MoveRouteChoice.ENTER_FROM_HOME) {
                val activeCount = state.activeGotiyanOnBoard(playerId).size
                score += when (activeCount) {
                    0 -> 140.0
                    1 -> 62.0
                    2 -> 32.0
                    else -> 14.0
                }
            }

            // 7. Prefer exact Pakki landing & saving bonus wisely
            if (move.pointSource == PointSource.CAPTURE_BONUS) score += 16.0

            // 8. One-step distribution bonus: prefer moves that keep strong legal follow-ups!
            val simulated = evaluator.moveGoti(state, move.gotiId, move.steps, move.pointSource, move.routeChoice)
            if (simulated.accepted) {
                val followUps = if (simulated.state.activePlayerId == playerId) {
                    ChhariRules.getLegalMoves(simulated.state, board)
                } else {
                    emptyList()
                }
                if (followUps.any { it.willFinish }) score += 120.0
                if (followUps.any { it.willBecomePakki }) score += 75.0
                if (followUps.any { it.willCaptureGotiIds.isNotEmpty() }) score += 70.0
                if (simulated.state.activePlayerId == playerId && simulated.state.remainingPoints > 0 && followUps.isEmpty()) {
                    // Penalize stranding unspendable points
                    score -= simulated.state.remainingPoints * 12.0
                }
            }

            // Small tie-breaker favoring forward progress
            score += move.steps * 1.8 + (goti?.outerStepsTaken ?: 0) * 0.4
            score
        }
    }

    private fun estimateCaptureRisk(
        state: GameState,
        playerId: String,
        destNodeId: String,
        willStackWithTeammate: Boolean,
    ): Double {
        if (willStackWithTeammate) return 0.0
        val loop = board.outerLoopOrder
        val destIdx = loop.indexOf(destNodeId)
        if (destIdx < 0) return 0.0

        var risk = 0.0
        val opponents = state.gotiStates.filter {
            (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI) &&
                !it.isInInnerRoute &&
                TeamManager.areOpponents(playerId, it.ownerPlayerId, state.players, state.gameMode)
        }
        for (opp in opponents) {
            val oppIdx = loop.indexOf(opp.currentNodeId)
            if (oppIdx < 0) continue
            val dist = (destIdx - oppIdx + loop.size) % loop.size
            if (dist in 1..8) {
                risk += when (dist) {
                    1, 2, 3, 4 -> 0.42
                    5, 6 -> 0.25
                    else -> 0.14
                }
            }
        }
        return risk.coerceAtMost(1.2)
    }
}
