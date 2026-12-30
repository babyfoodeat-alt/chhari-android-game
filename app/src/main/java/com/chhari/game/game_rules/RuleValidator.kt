package com.chhari.game.game_rules

import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.TurnPhase

/**
 * Convenience validation façade for verifying single proposed actions before dispatch.
 */
object RuleValidator {
    fun isMoveLegal(
        state: GameState,
        gotiId: String,
        steps: Int,
        pointSource: PointSource,
        routeChoice: MoveRouteChoice,
        board: BoardGraph = BoardGraph.Default,
    ): Boolean {
        if (state.turnPhase != TurnPhase.MOVING) return false
        return ChhariRules.getLegalMoves(state, board, gotiId).any {
            it.steps == steps && it.pointSource == pointSource && it.routeChoice == routeChoice
        }
    }
}
