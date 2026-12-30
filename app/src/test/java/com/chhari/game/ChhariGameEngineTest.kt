package com.chhari.game

import com.chhari.game.ai.ChhariAiPlayer
import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.ChhariGameEngine
import com.chhari.game.game_engine.GameAction
import com.chhari.game.game_engine.GameEvent
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_engine.TurnPhase
import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.NoMoveReason
import com.chhari.game.game_rules.PointSource
import com.chhari.game.players.AiDifficulty
import com.chhari.game.players.PlayerColor
import com.chhari.game.sticks.SeededStickRandomSource
import com.chhari.game.sticks.StickArrangement
import com.chhari.game.sticks.StickPhysicsEngine
import com.chhari.game.sticks.StickScorer
import com.chhari.game.sticks.ThrowStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChhariGameEngineTest {

    private val board = BoardGraph.Default
    private val engine = ChhariGameEngine(board = board, randomSource = SeededStickRandomSource(42L))

    private fun throwWithWhites(whites: Int) = StickScorer.fromFaces(
        List(4) { it < whites }
    )

    @Test
    fun stickScoring_matchesTraditionalChhariTable() {
        assertEquals(4, StickScorer.calculateScore(0)) // Chari = 4
        assertEquals(1, StickScorer.calculateScore(1))
        assertEquals(2, StickScorer.calculateScore(2))
        assertEquals(3, StickScorer.calculateScore(3))
        assertEquals(8, StickScorer.calculateScore(4))

        assertTrue(StickScorer.isExtraThrow(4))
        assertTrue(StickScorer.isExtraThrow(8))
        assertFalse(StickScorer.isExtraThrow(1))
        assertFalse(StickScorer.isExtraThrow(2))
        assertFalse(StickScorer.isExtraThrow(3))
    }

    @Test
    fun extraThrowSequence_accumulatesPointsCorrectly() {
        var state = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state

        // First throw: Chari = 4 -> extra throw!
        val r1 = engine.throwSticks(state, forcedThrow = throwWithWhites(0))
        state = r1.state
        assertEquals(TurnPhase.THROWING, state.turnPhase)
        assertEquals(4, state.currentTurnPoints)

        // Second throw: 8 -> extra throw!
        val r2 = engine.throwSticks(state, forcedThrow = throwWithWhites(4))
        state = r2.state
        assertEquals(TurnPhase.THROWING, state.turnPhase)
        assertEquals(12, state.currentTurnPoints)

        // Third throw: 2 -> sequence ends, total = 14!
        val r3 = engine.throwSticks(state, forcedThrow = throwWithWhites(2))
        state = r3.state
        assertEquals(TurnPhase.MOVING, state.turnPhase)
        assertEquals(14, state.currentTurnPoints)
        assertEquals(14, state.remainingPoints)
        assertEquals(3, state.currentTurnThrows.size)
        assertEquals(2, state.remainingEntryTriggers) // Chari(4) and 8
    }

    @Test
    fun homeStart_rejectsTwoOrThreeOnly_andExplainsReason() {
        val state = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state

        val r2 = engine.throwSticks(state, forcedThrow = throwWithWhites(2))
        assertEquals(TurnPhase.NO_LEGAL_MOVES, r2.state.turnPhase)
        assertEquals(NoMoveReason.NEED_1_4_OR_8_TO_START, r2.state.noMoveReason)
        assertTrue(engine.getLegalMoves(r2.state).isEmpty())

        val r3 = engine.throwSticks(state, forcedThrow = throwWithWhites(3))
        assertEquals(TurnPhase.NO_LEGAL_MOVES, r3.state.turnPhase)
        assertEquals(NoMoveReason.NEED_1_4_OR_8_TO_START, r3.state.noMoveReason)
    }

    @Test
    fun homeStart_acceptsOneFourEight() {
        val base = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state

        val r1 = engine.throwSticks(base, forcedThrow = throwWithWhites(1))
        assertEquals(TurnPhase.MOVING, r1.state.turnPhase)
        assertTrue(engine.canStartGoti(r1.state, PlayerColor.YELLOW.playerId))

        val enter = engine.moveGoti(
            r1.state, "yellow_g0", 1, PointSource.ORDINARY, MoveRouteChoice.ENTER_FROM_HOME
        )
        assertTrue(enter.accepted)
        val g0 = enter.state.gotiById("yellow_g0")!!
        assertEquals(GotiStatus.KACHI, g0.status)
        assertEquals(board.homeSafeNodeId(PlayerColor.YELLOW.playerId), g0.currentNodeId)
    }

    @Test
    fun pointDistribution_splitsPointsAcrossMultipleGotiyan() {
        var state = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.NO_KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state
        // Put 3 yellow gotiyan on outer loop
        val yHome = board.homeSafeNodeId(PlayerColor.YELLOW.playerId)
        val n1 = board.nextOuterNode(yHome, PlayerColor.YELLOW.playerId)!!
        val n2 = board.nextOuterNode(n1, PlayerColor.YELLOW.playerId)!!
        state = state.copy(
            gotiStates = state.gotiStates.map { g ->
                when (g.gotiId) {
                    "yellow_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = yHome, outerStepsTaken = 0)
                    "yellow_g1" -> g.copy(status = GotiStatus.KACHI, currentNodeId = n1, outerStepsTaken = 1)
                    "yellow_g2" -> g.copy(status = GotiStatus.KACHI, currentNodeId = n2, outerStepsTaken = 2)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            currentTurnPoints = 12,
            remainingPoints = 12,
        )

        val m1 = engine.moveGoti(state, "yellow_g0", 5, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(m1.accepted)
        assertEquals(7, m1.state.remainingPoints)

        val m2 = engine.moveGoti(m1.state, "yellow_g1", 4, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(m2.accepted)
        assertEquals(3, m2.state.remainingPoints)

        val m3 = engine.moveGoti(m2.state, "yellow_g2", 3, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(m3.accepted)
        // All 12 points spent -> turn automatically advances to Blue!
        assertEquals(PlayerColor.BLUE.playerId, m3.state.activePlayerId)
        assertEquals(TurnPhase.THROWING, m3.state.turnPhase)
    }

    @Test
    fun safeSquare_preventsCapture() {
        val cornerSafe = "O_0_0"
        assertTrue(board.isSafeSquare(cornerSafe))
        var state = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state
        // Yellow at O_1_0 (1 step away from O_0_0), Blue sitting on X-safe corner O_0_0
        state = state.copy(
            gotiStates = state.gotiStates.map { g ->
                when (g.gotiId) {
                    "yellow_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_1_0", outerStepsTaken = 2)
                    "blue_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = cornerSafe, outerStepsTaken = 3)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 1,
            currentTurnPoints = 1,
        )
        val res = engine.moveGoti(state, "yellow_g0", 1, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(res.accepted)
        // Blue must NOT be captured on safe square
        assertEquals(GotiStatus.KACHI, res.state.gotiById("blue_g0")!!.status)
        assertEquals(cornerSafe, res.state.gotiById("blue_g0")!!.currentNodeId)
        assertFalse(res.events.any { it is GameEvent.GotiCaptured })
        assertFalse(res.state.isInnerRouteUnlocked(PlayerColor.YELLOW.playerId))
    }

    @Test
    fun multipleCapture_awardsSinglePlus4Bonus_andUnlocksRoute_andResetsVictimLock() {
        val ordinaryTarget = "O_1_0" // NOT a safe square
        assertFalse(board.isSafeSquare(ordinaryTarget))
        var state = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state
        // Two enemy gotiyan (Blue & Green) stacked illegally / coexisting on ordinary square O_1_0
        // Give Blue unlocked=true so we verify lock reset when all 4 Blue gotiyan are HOME!
        state = state.copy(
            routeLockStates = state.routeLockStates + (PlayerColor.BLUE.playerId to true),
            gotiStates = state.gotiStates.map { g ->
                when (g.gotiId) {
                    "yellow_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_2_0", outerStepsTaken = 1)
                    "blue_g0" -> g.copy(status = GotiStatus.PAKKI, currentNodeId = ordinaryTarget, outerStepsTaken = 2)
                    "green_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = ordinaryTarget, outerStepsTaken = 2)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 1,
            currentTurnPoints = 1,
        )

        val res = engine.moveGoti(state, "yellow_g0", 1, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(res.accepted)
        // Both sent back to HOME and Blue's PAKKI reset to HOME
        assertEquals(GotiStatus.HOME, res.state.gotiById("blue_g0")!!.status)
        assertEquals(0, res.state.gotiById("blue_g0")!!.completedOuterCircuits)
        assertEquals(GotiStatus.HOME, res.state.gotiById("green_g0")!!.status)

        // Bonus awarded ONLY ONCE (+4, NOT +8!)
        assertEquals(4, res.state.captureBonusPoints)
        assertEquals("yellow_g0", res.state.captureBonusGotiId)

        // Yellow unlocked; Blue's lock RESET because all 4 Blue gotiyan are now HOME!
        assertTrue(res.state.isInnerRouteUnlocked(PlayerColor.YELLOW.playerId))
        assertFalse(res.state.isInnerRouteUnlocked(PlayerColor.BLUE.playerId))
        assertTrue(res.events.any { it is GameEvent.InnerRouteUnlocked })
        assertTrue(res.events.any { it is GameEvent.InnerRouteLockReset })
    }

    @Test
    fun sameGotiOnly_vs_anyGoti_captureBonusRule() {
        val base = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.NO_KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state.copy(
            gotiStates = engine.startNewGame(
                GameMode.INDIVIDUAL_4P, KuttMode.NO_KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
            ).state.gotiStates.map { g ->
                when (g.gotiId) {
                    "yellow_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_2_0", outerStepsTaken = 1)
                    "yellow_g1" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_4_0", outerStepsTaken = 23)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 0,
            captureBonusPoints = 4,
            captureBonusGotiId = "yellow_g0",
            captureBonusAwardedThisTurn = true,
        )

        // SAME_GOTI_ONLY: yellow_g1 CANNOT spend yellow_g0's +4 bonus
        val illegal = engine.moveGoti(base, "yellow_g1", 1, PointSource.CAPTURE_BONUS, MoveRouteChoice.OUTER_LOOP)
        assertFalse(illegal.accepted)

        // ANY_GOTI: yellow_g1 CAN spend the +4 bonus
        val anyState = base.copy(captureBonusMode = CaptureBonusMode.ANY_GOTI, captureBonusGotiId = null)
        val legal = engine.moveGoti(anyState, "yellow_g1", 1, PointSource.CAPTURE_BONUS, MoveRouteChoice.OUTER_LOOP)
        assertTrue(legal.accepted)
        assertEquals(GotiStatus.PAKKI, legal.state.gotiById("yellow_g1")!!.status)
    }

    @Test
    fun pakki_cannotEnterLockedInnerRoute_andExactWinningBoxPreventsOvershoot() {
        val yHome = board.homeSafeNodeId(PlayerColor.YELLOW.playerId)
        val lockedState = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state.copy(
            gotiStates = engine.startNewGame(
                GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
            ).state.gotiStates.map { g ->
                if (g.gotiId == "yellow_g0") g.copy(status = GotiStatus.PAKKI, currentNodeId = yHome) else g
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 3,
            currentTurnPoints = 3,
        )

        // Cannot enter inner route while locked
        val blocked = engine.moveGoti(lockedState, "yellow_g0", 1, PointSource.ORDINARY, MoveRouteChoice.INNER_ROUTE)
        assertFalse(blocked.accepted)

        // Unlock -> exact 3 steps reaches CENTER_WIN (Y_IN_1 -> Y_IN_2 -> CENTER_WIN)
        val unlocked = lockedState.copy(routeLockStates = lockedState.routeLockStates + (PlayerColor.YELLOW.playerId to true))
        val winMove = engine.moveGoti(unlocked, "yellow_g0", 3, PointSource.ORDINARY, MoveRouteChoice.INNER_ROUTE)
        assertTrue(winMove.accepted)
        assertEquals(GotiStatus.FINISHED, winMove.state.gotiById("yellow_g0")!!.status)

        // Overshooting with 4 steps MUST be rejected
        val overshoot = unlocked.copy(remainingPoints = 4, currentTurnPoints = 4)
        val tooFar = engine.moveGoti(overshoot, "yellow_g0", 4, PointSource.ORDINARY, MoveRouteChoice.INNER_ROUTE)
        assertFalse(tooFar.accepted)
    }

    @Test
    fun team2v2_stackProtectsTeammate_andCannotMoveTeammate_andAll8Win() {
        var state = engine.startNewGame(
            GameMode.TEAM_2V2, KuttMode.NO_KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state
        // Yellow & Red form a protected stack on ordinary square O_1_0
        state = state.copy(
            activePlayerIndex = 1, // Blue's turn
            gotiStates = state.gotiStates.map { g ->
                when (g.gotiId) {
                    "yellow_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_1_0", outerStepsTaken = 2, isStacked = true, stackPartnerGotiId = "red_g0", isProtected = true)
                    "red_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_1_0", outerStepsTaken = 14, isStacked = true, stackPartnerGotiId = "yellow_g0", isProtected = true)
                    "blue_g0" -> g.copy(status = GotiStatus.KACHI, currentNodeId = "O_2_0", outerStepsTaken = 1)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 1,
        )

        // Blue lands on O_1_0 -> CANNOT capture protected Yellow+Red stack!
        val res = engine.moveGoti(state, "blue_g0", 1, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertTrue(res.accepted)
        assertEquals(GotiStatus.KACHI, res.state.gotiById("yellow_g0")!!.status)
        assertEquals(GotiStatus.KACHI, res.state.gotiById("red_g0")!!.status)
        assertFalse(res.events.any { it is GameEvent.GotiCaptured })

        // Red cannot move Yellow's goti
        val yellowTurn = state.copy(activePlayerIndex = 0)
        val crossMove = engine.moveGoti(yellowTurn, "red_g0", 1, PointSource.ORDINARY, MoveRouteChoice.OUTER_LOOP)
        assertFalse(crossMove.accepted)

        // Team A Victory requires ALL 8 gotiyan finished
        val nearWin = engine.startNewGame(
            GameMode.TEAM_2V2, KuttMode.NO_KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state.copy(
            gotiStates = state.gotiStates.map { g ->
                when {
                    g.gotiId == "yellow_g3" -> g.copy(status = GotiStatus.PAKKI, currentNodeId = "Y_IN_2", isInInnerRoute = true)
                    g.ownerPlayerId == PlayerColor.YELLOW.playerId || g.ownerPlayerId == PlayerColor.RED.playerId ->
                        g.copy(status = GotiStatus.FINISHED, currentNodeId = board.winningBoxNodeId)
                    else -> g
                }
            },
            turnPhase = TurnPhase.MOVING,
            remainingPoints = 1,
        )
        val finalWin = engine.moveGoti(nearWin, "yellow_g3", 1, PointSource.ORDINARY, MoveRouteChoice.INNER_ROUTE)
        assertTrue(finalWin.accepted)
        assertEquals("team_a", finalWin.state.winnerTeamId)
        assertEquals(TurnPhase.GAME_OVER, finalWin.state.turnPhase)
    }

    @Test
    fun stickPhysics_finalPoseStrictlyMatchesScore() {
        for (whites in 0..4) {
            val stickThrow = StickScorer.fromFaces(
                stickWhiteSidesUp = listOf(whites > 0, whites > 1, whites > 2, whites > 3),
                throwStyle = ThrowStyle.STRONG_THROW,
                seed = 999L + whites,
            )
            val trajectories = StickPhysicsEngine.buildTrajectories(stickThrow, StickArrangement.DEFAULT)
            val settled = StickPhysicsEngine.evaluate(trajectories, 1.0f, StickArrangement.DEFAULT)
            assertEquals(whites, settled.count { it.showingWhite })
            assertEquals(stickThrow.score, StickScorer.calculateScore(settled.count { it.showingWhite }))
        }
    }

    @Test
    fun serialization_roundTrip_preservesEntireGameState() {
        val started = engine.startNewGame(
            GameMode.TEAM_2V2, KuttMode.KUTT_REQUIRED, CaptureBonusMode.SAME_GOTI_ONLY
        ).state
        val thrown = engine.throwSticks(started, forcedThrow = throwWithWhites(0)).state
        val saved = engine.saveGameState(thrown)
        val restored = engine.restoreGameState(saved)
        assertEquals(thrown, restored)
    }

    @Test
    fun aiStrategies_alwaysSelectLegalMoves() {
        val ai = ChhariAiPlayer(board)
        val base = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state
        val afterEight = engine.throwSticks(base, forcedThrow = throwWithWhites(4)).state
        assertEquals(TurnPhase.THROWING, afterEight.turnPhase)
        val thrown = engine.throwSticks(afterEight, forcedThrow = throwWithWhites(2)).state
        assertEquals(TurnPhase.MOVING, thrown.turnPhase)
        for (diff in AiDifficulty.entries) {
            val chosen = ai.chooseMove(thrown, diff)
            assertNotNull("AI $diff should pick a legal move on 8+2=10", chosen)
            assertTrue(engine.getLegalMoves(thrown).contains(chosen))
        }
    }

    @Test
    fun pauseAndResume_toggleGameStatusCleanly() {
        val s0 = engine.startNewGame(
            GameMode.INDIVIDUAL_4P, KuttMode.KUTT_REQUIRED, CaptureBonusMode.ANY_GOTI
        ).state
        val paused = engine.dispatch(s0, GameAction.PauseGame).state
        assertEquals(com.chhari.game.game_engine.GameStatus.PAUSED, paused.gameStatus)
        val resumed = engine.dispatch(paused, GameAction.ResumeGame).state
        assertEquals(com.chhari.game.game_engine.GameStatus.IN_PROGRESS, resumed.gameStatus)
    }
}
