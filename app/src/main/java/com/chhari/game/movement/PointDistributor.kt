package com.chhari.game.movement

import com.chhari.game.game_engine.GameState
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.PointSource

/**
 * Helper utilities for inspecting available point-distribution options per goti.
 */
object PointDistributor {

    fun movesForGoti(allMoves: List<LegalMoveOption>, gotiId: String): List<LegalMoveOption> =
        allMoves.filter { it.gotiId == gotiId }

    fun eligibleGotiIds(allMoves: List<LegalMoveOption>): Set<String> =
        allMoves.map { it.gotiId }.toSet()

    fun availableSourcesForGoti(allMoves: List<LegalMoveOption>, gotiId: String): List<PointSource> =
        movesForGoti(allMoves, gotiId).map { it.pointSource }.distinct()

    fun availableRoutesForGoti(
        allMoves: List<LegalMoveOption>,
        gotiId: String,
        source: PointSource,
    ): List<MoveRouteChoice> =
        movesForGoti(allMoves, gotiId)
            .filter { it.pointSource == source }
            .map { it.routeChoice }
            .distinct()

    fun stepOptions(
        allMoves: List<LegalMoveOption>,
        gotiId: String,
        source: PointSource,
        route: MoveRouteChoice,
    ): List<LegalMoveOption> =
        movesForGoti(allMoves, gotiId)
            .filter { it.pointSource == source && it.routeChoice == route }
            .sortedBy { it.steps }

    fun hasSeparateCaptureBonus(state: GameState): Boolean = state.captureBonusPoints > 0
}
