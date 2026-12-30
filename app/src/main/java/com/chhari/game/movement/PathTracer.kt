package com.chhari.game.movement

import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.Goti
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.PointSource
import com.chhari.game.teams.StackManager
import com.chhari.game.teams.TeamManager

/**
 * Traces node-by-node legal movement paths strictly using [BoardGraph] node IDs.
 * Never depends on UI coordinates or pixel positions.
 */
object PathTracer {

    data class TraceResult(
        val pathNodeIds: List<String>,
        val destinationNodeId: String,
        val becomesPakki: Boolean,
        val entersInnerRoute: Boolean,
        val finishes: Boolean,
        val finalOuterStepsTaken: Int,
        val finalIsInInnerRoute: Boolean,
    )

    /**
     * Traces moving a goti along the outer loop for [steps] steps.
     *
     * Rules enforced:
     * - A KACHI goti stops on its own HOME_SAFE square when completing the full outer
     *   circuit (`outerStepsTaken == board.outerCircuitLength`) so it becomes PAKKI and
     *   never silently enters the inner route or Winning Box without player choice.
     */
    fun traceOuterLoop(
        board: BoardGraph,
        goti: Goti,
        steps: Int,
    ): TraceResult? {
        if (steps <= 0) return null
        val startNodeId = goti.currentNodeId ?: return null
        val startNode = board.findNode(startNodeId) ?: return null
        if (startNode.isInnerRoute || startNode.isWinningBox || goti.isInInnerRoute) return null

        val circuitLen = board.outerCircuitLength
        val path = mutableListOf<String>()
        var current = startNodeId
        var outerSteps = goti.outerStepsTaken
        var becomesPakki = false

        for (step in 1..steps) {
            val next = board.nextOuterNode(current, goti.ownerPlayerId) ?: return null
            outerSteps += 1
            path.add(next)
            current = next

            // Completing first full outer circuit onto own Home safe square -> PAKKI
            if (goti.status == GotiStatus.KACHI && outerSteps == circuitLen) {
                becomesPakki = true
                // Require stopping on HOME_SAFE upon becoming Pakki so player chooses next move.
                if (step < steps) return null
            }
        }

        // Guard: never allow entering another player's inner route on outer trace
        if (board.isOtherPlayerInnerRoute(current, goti.ownerPlayerId)) return null

        return TraceResult(
            pathNodeIds = path,
            destinationNodeId = current,
            becomesPakki = becomesPakki,
            entersInnerRoute = false,
            finishes = false,
            finalOuterStepsTaken = if (outerSteps >= circuitLen) outerSteps % circuitLen else outerSteps,
            finalIsInInnerRoute = false,
        )
    }

    /**
     * Traces entering/advancing inside the player's own exclusive inner route toward CENTER_WIN.
     * Enforces:
     * - Must be PAKKI
     * - Cannot enter another player's inner route
     * - Exact movement count into CENTER_WIN (no overshooting)
     */
    fun traceInnerRoute(
        board: BoardGraph,
        goti: Goti,
        steps: Int,
    ): TraceResult? {
        if (steps <= 0) return null
        if (goti.status != GotiStatus.PAKKI) return null
        val startNodeId = goti.currentNodeId ?: return null
        val homeSafeId = board.homeSafeNodeId(goti.ownerPlayerId)

        // Must be either on own HOME_SAFE or already inside own inner route
        val canStart = (startNodeId == homeSafeId && !goti.isInInnerRoute) ||
            (goti.isInInnerRoute && board.isInnerRouteOwnedBy(startNodeId, goti.ownerPlayerId))
        if (!canStart) return null

        val path = mutableListOf<String>()
        var current = startNodeId
        var entersInner = !goti.isInInnerRoute
        var finishes = false

        for (step in 1..steps) {
            val next = board.nextInnerNode(current, goti.ownerPlayerId) ?: return null
            if (next != board.winningBoxNodeId && !board.isInnerRouteOwnedBy(next, goti.ownerPlayerId)) {
                return null
            }
            path.add(next)
            current = next
            if (current == board.winningBoxNodeId) {
                finishes = true
                // Exact count rule: overshooting the Winning Box is illegal!
                if (step < steps) return null
            }
        }

        return TraceResult(
            pathNodeIds = path,
            destinationNodeId = current,
            becomesPakki = false,
            entersInnerRoute = entersInner,
            finishes = finishes,
            finalOuterStepsTaken = 0,
            finalIsInInnerRoute = !finishes,
        )
    }

    /** Builds a [LegalMoveOption] preview including capture, Pakki, inner entry, finish, and stack flags. */
    fun toMoveOption(
        state: GameState,
        board: BoardGraph,
        goti: Goti,
        pointSource: PointSource,
        steps: Int,
        routeChoice: MoveRouteChoice,
        trace: TraceResult,
    ): LegalMoveOption {
        val destNode = board.getNode(trace.destinationNodeId)
        val occupants = state.gotiStates.filter {
            it.gotiId != goti.gotiId &&
                it.currentNodeId == trace.destinationNodeId &&
                (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI)
        }
        val canCaptureNode = !destNode.isSafe &&
            !destNode.isWinningBox &&
            !StackManager.isProtectedFromAttacker(
                attackerPlayerId = goti.ownerPlayerId,
                nodeId = trace.destinationNodeId,
                gotiyan = state.gotiStates,
                players = state.players,
                gameMode = state.gameMode,
            )
        val capturable = if (canCaptureNode) {
            occupants.filter {
                TeamManager.areOpponents(goti.ownerPlayerId, it.ownerPlayerId, state.players, state.gameMode)
            }.map { it.gotiId }
        } else {
            emptyList()
        }
        val willStack = occupants.any {
            TeamManager.areTeammates(goti.ownerPlayerId, it.ownerPlayerId, state.players, state.gameMode)
        }

        return LegalMoveOption(
            gotiId = goti.gotiId,
            pointSource = pointSource,
            steps = steps,
            routeChoice = routeChoice,
            startNodeId = goti.currentNodeId ?: board.homeYardSlot(goti.ownerPlayerId, goti.slotIndex),
            destinationNodeId = trace.destinationNodeId,
            pathNodeIds = trace.pathNodeIds,
            willCaptureGotiIds = capturable,
            willBecomePakki = trace.becomesPakki,
            willFinish = trace.finishes,
            willEnterInnerRoute = trace.entersInnerRoute,
            willStackWithTeammate = willStack,
        )
    }
}
