package com.chhari.game.game_engine

import com.chhari.game.board.BoardGraph
import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.ChhariRules
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.PointSource
import com.chhari.game.players.AiDifficulty
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import com.chhari.game.players.PlayerRuntimeState
import com.chhari.game.players.PlayerType
import com.chhari.game.sticks.FairStickRandomSource
import com.chhari.game.sticks.StickArrangement
import com.chhari.game.sticks.StickRandomSource
import com.chhari.game.sticks.StickScorer
import com.chhari.game.sticks.StickThrow
import com.chhari.game.sticks.ThrowStyle
import com.chhari.game.teams.StackManager
import com.chhari.game.teams.TeamManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Central Chhari Game Engine.
 * All movement, scoring, extra throws, captures, bonuses, Pakki/Kachi transitions,
 * route locks, team stacks, and win checks execute strictly here — never in the UI.
 */
class ChhariGameEngine(
    val board: BoardGraph = BoardGraph.Default,
    private val randomSource: StickRandomSource = FairStickRandomSource(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun startNewGame(
        gameMode: GameMode,
        kuttMode: KuttMode,
        captureBonusMode: CaptureBonusMode,
        players: List<Player> = defaultPlayers(gameMode),
        matchId: String = UUID.randomUUID().toString(),
    ): EngineResult {
        require(players.size == 4) { "Chhari requires exactly 4 players" }
        val normalizedPlayers = players.sortedBy { it.playerColor.defaultOrder }.map { p ->
            p.copy(teamId = TeamManager.teamIdFor(p.playerColor, gameMode))
        }
        val teams = if (gameMode == GameMode.TEAM_2V2) TeamManager.defaultTeams() else emptyList()
        val gotiyan = normalizedPlayers.flatMap { player ->
            (0 until ChhariRules.GOTIYAN_PER_PLAYER).map { slot ->
                Goti(
                    gotiId = "${player.playerColor.name.lowercase()}_g$slot",
                    ownerPlayerId = player.playerId,
                    slotIndex = slot,
                    currentNodeId = board.homeYardSlot(player.playerId, slot),
                    status = GotiStatus.HOME,
                )
            }
        }
        val playerStates = normalizedPlayers.associate { p ->
            p.playerId to PlayerRuntimeState(
                playerId = p.playerId,
                innerRouteUnlocked = (kuttMode == KuttMode.NO_KUTT_REQUIRED),
            )
        }
        val locks = normalizedPlayers.associate { p ->
            p.playerId to (kuttMode == KuttMode.NO_KUTT_REQUIRED)
        }
        val state = GameState(
            matchId = matchId,
            gameMode = gameMode,
            kuttMode = kuttMode,
            captureBonusMode = captureBonusMode,
            players = normalizedPlayers,
            teams = teams,
            activePlayerIndex = 0,
            turnPhase = TurnPhase.THROWING,
            gameStatus = GameStatus.IN_PROGRESS,
            turnNumber = 1,
            playerStates = playerStates,
            routeLockStates = locks,
            gotiStates = gotiyan,
            matchStartTimeMillis = clockMillis(),
        )
        return EngineResult(
            state = state,
            events = listOf(
                GameEvent.TurnStarted(
                    playerId = state.activePlayerId,
                    color = state.activePlayer.playerColor,
                    turnNumber = state.turnNumber,
                )
            ),
            accepted = true,
        )
    }

    fun dispatch(state: GameState, action: GameAction): EngineResult = when (action) {
        is GameAction.ArrangeSticks -> arrangeSticks(state, action.arrangement)
        is GameAction.SelectThrowStyle -> selectThrowStyle(state, action.throwStyle)
        is GameAction.ThrowSticks -> throwSticks(state, throwId = action.throwId)
        is GameAction.ExecuteMove -> moveGoti(
            state = state,
            gotiId = action.gotiId,
            steps = action.steps,
            pointSource = action.pointSource,
            routeChoice = action.routeChoice,
        )
        is GameAction.AdvanceTurn -> nextTurn(state)
        is GameAction.PauseGame -> EngineResult(
            state = state.copy(gameStatus = GameStatus.PAUSED),
            events = emptyList(),
            accepted = true,
        )
        is GameAction.ResumeGame -> EngineResult(
            state = state.copy(
                gameStatus = if (state.turnPhase == TurnPhase.GAME_OVER) GameStatus.FINISHED else GameStatus.IN_PROGRESS
            ),
            events = emptyList(),
            accepted = true,
        )
    }

    fun arrangeSticks(state: GameState, arrangement: StickArrangement): EngineResult {
        if (state.turnPhase != TurnPhase.THROWING || state.gameStatus != GameStatus.IN_PROGRESS) {
            return rejected(state, "Cannot arrange sticks outside throwing phase")
        }
        val valid = arrangement.stickOrder.size == 4 &&
            arrangement.stickOrder.toSet() == setOf(0, 1, 2, 3)
        if (!valid) return rejected(state, "Invalid stick arrangement order")
        val next = state.copy(
            stickArrangement = arrangement,
            actionSequence = state.actionSequence + 1,
        )
        return EngineResult(next, listOf(GameEvent.SticksArranged(arrangement)), accepted = true)
    }

    fun selectThrowStyle(state: GameState, style: ThrowStyle): EngineResult {
        if (state.turnPhase != TurnPhase.THROWING) {
            return rejected(state, "Cannot change throw style right now")
        }
        return EngineResult(
            state.copy(selectedThrowStyle = style, actionSequence = state.actionSequence + 1),
            emptyList(),
            accepted = true,
        )
    }

    fun calculateStickScore(whiteSideCount: Int): Int = StickScorer.calculateScore(whiteSideCount)

    fun checkExtraThrow(score: Int): Boolean = StickScorer.isExtraThrow(score)

    fun calculateTurnPoints(throws: List<StickThrow>): Int = throws.sumOf { it.score }

    /**
     * Throws the 4 Chhari sticks fairly (or accepts an explicit [forcedThrow] for tests).
     * Extra throw rule: 8 and Chari (4) grant another throw; 1, 2, 3 end throwing sequence.
     */
    fun throwSticks(
        state: GameState,
        forcedThrow: StickThrow? = null,
        throwId: String? = null,
    ): EngineResult {
        if (state.gameStatus != GameStatus.IN_PROGRESS) {
            return rejected(state, "Game is not in progress")
        }
        if (state.turnPhase != TurnPhase.THROWING) {
            return rejected(state, "Not in throwing phase")
        }
        val stickThrow = forcedThrow ?: StickScorer.generateThrow(
            random = randomSource,
            throwStyle = state.selectedThrowStyle,
            throwId = throwId ?: UUID.randomUUID().toString(),
        )
        val updatedThrows = state.currentTurnThrows + stickThrow
        val totalPts = calculateTurnPoints(updatedThrows)
        val entryTriggers = updatedThrows.count { it.isEntryQualifying }

        val pId = state.activePlayerId
        val prevPState = state.activePlayerState
        val updatedPState = prevPState.copy(
            totalPointsRolled = prevPState.totalPointsRolled + stickThrow.score,
            totalThrows = prevPState.totalThrows + 1,
            totalChariRolled = prevPState.totalChariRolled + if (stickThrow.isChari) 1 else 0,
            totalEightsRolled = prevPState.totalEightsRolled + if (stickThrow.score == 8) 1 else 0,
        )
        val nextPlayerStates = state.playerStates + (pId to updatedPState)
        val events = mutableListOf<GameEvent>(
            GameEvent.SticksThrown(
                playerId = pId,
                stickThrow = stickThrow,
                totalAccumulatedPoints = totalPts,
            )
        )

        var nextState = state.copy(
            currentTurnThrows = updatedThrows,
            currentTurnPoints = totalPts,
            remainingPoints = totalPts,
            remainingEntryTriggers = entryTriggers,
            playerStates = nextPlayerStates,
            actionSequence = state.actionSequence + 1,
        )

        if (stickThrow.isExtraThrow) {
            // Stay in THROWING phase so player MUST throw again!
            nextState = nextState.copy(turnPhase = TurnPhase.THROWING)
        } else {
            // Throwing sequence complete -> check legal moves
            val legal = ChhariRules.getLegalMoves(nextState, board)
            if (legal.isEmpty()) {
                val reason = ChhariRules.determineNoMoveReason(nextState, board)
                nextState = nextState.copy(turnPhase = TurnPhase.NO_LEGAL_MOVES, noMoveReason = reason)
                events.add(GameEvent.NoLegalMoves(pId, reason))
            } else {
                nextState = nextState.copy(turnPhase = TurnPhase.MOVING, noMoveReason = null)
            }
        }
        return EngineResult(nextState, events, accepted = true)
    }

    fun getLegalMoves(state: GameState, filterGotiId: String? = null): List<LegalMoveOption> {
        if (state.turnPhase != TurnPhase.MOVING || state.gameStatus != GameStatus.IN_PROGRESS) return emptyList()
        return ChhariRules.getLegalMoves(state, board, filterGotiId)
    }

    fun canStartGoti(state: GameState, playerId: String): Boolean =
        ChhariRules.canStartGotiFromHome(state, playerId, PointSource.ORDINARY)

    fun checkSafeSquare(nodeId: String): Boolean = board.isSafeSquare(nodeId)

    fun checkTeamProtection(state: GameState, attackerPlayerId: String, nodeId: String): Boolean =
        StackManager.isProtectedFromAttacker(attackerPlayerId, nodeId, state.gotiStates, state.players, state.gameMode)

    fun checkRouteLock(state: GameState, playerId: String): Boolean =
        state.isInnerRouteUnlocked(playerId)

    /**
     * Validates and executes a single movement action (supporting point distribution
     * across multiple gotiyan and keeping capture bonus points separate).
     */
    fun moveGoti(
        state: GameState,
        gotiId: String,
        steps: Int,
        pointSource: PointSource,
        routeChoice: MoveRouteChoice,
    ): EngineResult {
        if (state.gameStatus != GameStatus.IN_PROGRESS) {
            return rejected(state, "Game is not in progress")
        }
        if (state.turnPhase != TurnPhase.MOVING) {
            return rejected(state, "Not in movement phase")
        }

        val matchingMove = ChhariRules.getLegalMoves(state, board, gotiId).firstOrNull {
            it.steps == steps && it.pointSource == pointSource && it.routeChoice == routeChoice
        } ?: return rejected(state, "Illegal move requested for $gotiId ($steps pts, $routeChoice, $pointSource)")

        val activePlayerId = state.activePlayerId
        val movingGoti = state.gotiById(gotiId)
            ?: return rejected(state, "Unknown goti: $gotiId")
        if (movingGoti.ownerPlayerId != activePlayerId) {
            return rejected(state, "Cannot move another player's goti")
        }

        val events = mutableListOf<GameEvent>()
        var gotiyan = state.gotiStates.toMutableList()
        var playerStates = state.playerStates.toMutableMap()
        var locks = state.routeLockStates.toMutableMap()
        var remainingOrdinary = state.remainingPoints
        var remainingEntryTriggers = state.remainingEntryTriggers
        var captureBonusPoints = state.captureBonusPoints
        var captureBonusGotiId = state.captureBonusGotiId
        var captureBonusAwardedThisTurn = state.captureBonusAwardedThisTurn
        var totalCapturesInMatch = state.totalCapturesInMatch

        // Deduct points strictly from the chosen pool
        when (pointSource) {
            PointSource.ORDINARY -> {
                remainingOrdinary -= steps
                if (routeChoice == MoveRouteChoice.ENTER_FROM_HOME) {
                    remainingEntryTriggers = (remainingEntryTriggers - 1).coerceAtLeast(0)
                }
            }
            PointSource.CAPTURE_BONUS -> {
                captureBonusPoints -= steps
                if (captureBonusPoints <= 0) {
                    captureBonusPoints = 0
                    captureBonusGotiId = null
                }
            }
        }

        // Update moving goti state
        val homeSafeId = board.homeSafeNodeId(activePlayerId)
        val updatedGoti = when (routeChoice) {
            MoveRouteChoice.ENTER_FROM_HOME -> {
                events.add(GameEvent.GotiEntered(gotiId, activePlayerId, homeSafeId))
                movingGoti.copy(
                    currentNodeId = homeSafeId,
                    status = GotiStatus.KACHI,
                    outerStepsTaken = 0,
                    isInInnerRoute = false,
                )
            }
            MoveRouteChoice.OUTER_LOOP -> {
                val newSteps = movingGoti.outerStepsTaken + steps
                val becomesPakki = movingGoti.status == GotiStatus.KACHI && newSteps == board.outerCircuitLength
                val finalStatus = if (becomesPakki) GotiStatus.PAKKI else movingGoti.status
                val finalCircuits = if (becomesPakki) movingGoti.completedOuterCircuits + 1 else movingGoti.completedOuterCircuits
                val wrappedOuter = if (newSteps >= board.outerCircuitLength) newSteps % board.outerCircuitLength else newSteps

                events.add(
                    GameEvent.GotiMoved(
                        gotiId = gotiId,
                        playerId = activePlayerId,
                        pathNodeIds = matchingMove.pathNodeIds,
                        steps = steps,
                        pointSource = pointSource,
                        routeChoice = routeChoice,
                    )
                )
                if (becomesPakki) {
                    events.add(GameEvent.GotiBecamePakki(gotiId, activePlayerId, matchingMove.destinationNodeId))
                }
                movingGoti.copy(
                    currentNodeId = matchingMove.destinationNodeId,
                    status = finalStatus,
                    completedOuterCircuits = finalCircuits,
                    outerStepsTaken = wrappedOuter,
                    isInInnerRoute = false,
                )
            }
            MoveRouteChoice.INNER_ROUTE -> {
                events.add(
                    GameEvent.GotiMoved(
                        gotiId = gotiId,
                        playerId = activePlayerId,
                        pathNodeIds = matchingMove.pathNodeIds,
                        steps = steps,
                        pointSource = pointSource,
                        routeChoice = routeChoice,
                    )
                )
                val finishes = matchingMove.willFinish
                if (finishes) {
                    val finishedAfter = state.finishedCount(activePlayerId) + 1
                    events.add(GameEvent.GotiFinished(gotiId, activePlayerId, finishedAfter))
                }
                movingGoti.copy(
                    currentNodeId = matchingMove.destinationNodeId,
                    status = if (finishes) GotiStatus.FINISHED else GotiStatus.PAKKI,
                    isInInnerRoute = !finishes,
                    outerStepsTaken = 0,
                )
            }
        }

        val movingIdx = gotiyan.indexOfFirst { it.gotiId == gotiId }
        gotiyan[movingIdx] = updatedGoti

        // Capture (Kutt) handling on destination node
        if (matchingMove.willCaptureGotiIds.isNotEmpty()) {
            val capturedOwners = mutableListOf<String>()
            val capturedIds = matchingMove.willCaptureGotiIds
            for (capId in capturedIds) {
                val cIdx = gotiyan.indexOfFirst { it.gotiId == capId }
                if (cIdx < 0) continue
                val capGoti = gotiyan[cIdx]
                capturedOwners.add(capGoti.ownerPlayerId)
                // Send back to Home & RESET Pakki -> Kachi!
                gotiyan[cIdx] = capGoti.copy(
                    currentNodeId = board.homeYardSlot(capGoti.ownerPlayerId, capGoti.slotIndex),
                    status = GotiStatus.HOME,
                    outerStepsTaken = 0,
                    completedOuterCircuits = 0,
                    isInInnerRoute = false,
                    isStacked = false,
                    stackPartnerGotiId = null,
                    isProtected = false,
                )
                val ownerStats = playerStates[capGoti.ownerPlayerId] ?: PlayerRuntimeState(capGoti.ownerPlayerId)
                playerStates[capGoti.ownerPlayerId] = ownerStats.copy(gotiyanLost = ownerStats.gotiyanLost + 1)
            }

            totalCapturesInMatch += capturedIds.size
            val attackerStats = playerStates[activePlayerId] ?: PlayerRuntimeState(activePlayerId)
            playerStates[activePlayerId] = attackerStats.copy(
                capturesMade = attackerStats.capturesMade + capturedIds.size,
                innerRouteUnlocked = true,
            )

            // Unlock inner route in Kutt Required mode
            val wasLocked = locks[activePlayerId] != true
            locks[activePlayerId] = true
            if (state.kuttMode == KuttMode.KUTT_REQUIRED && wasLocked) {
                events.add(GameEvent.InnerRouteUnlocked(activePlayerId, state.activePlayer.playerColor))
            }

            // Award +4 capture bonus AT MOST ONCE per turn/movement!
            val bonusAwarded = !captureBonusAwardedThisTurn
            if (bonusAwarded) {
                captureBonusAwardedThisTurn = true
                captureBonusPoints += ChhariRules.CAPTURE_BONUS_POINTS
                captureBonusGotiId = if (state.captureBonusMode == CaptureBonusMode.SAME_GOTI_ONLY) {
                    gotiId
                } else {
                    null
                }
            }

            events.add(
                GameEvent.GotiCaptured(
                    attackerPlayerId = activePlayerId,
                    attackerGotiId = gotiId,
                    capturedGotiIds = capturedIds,
                    capturedOwnerIds = capturedOwners.distinct(),
                    bonusAwarded = bonusAwarded,
                    bonusPoints = if (bonusAwarded) ChhariRules.CAPTURE_BONUS_POINTS else 0,
                    nodeId = matchingMove.destinationNodeId,
                )
            )

            // Lock reset rule: if ALL 4 gotiyan of any captured player are back in HOME, close their lock
            if (state.kuttMode == KuttMode.KUTT_REQUIRED) {
                for (victimId in capturedOwners.distinct()) {
                    val allHome = gotiyan.filter { it.ownerPlayerId == victimId }.all { it.status == GotiStatus.HOME }
                    if (allHome && locks[victimId] == true) {
                        locks[victimId] = false
                        val vStats = playerStates[victimId] ?: PlayerRuntimeState(victimId)
                        playerStates[victimId] = vStats.copy(innerRouteUnlocked = false)
                        val vColor = state.players.first { it.playerId == victimId }.playerColor
                        events.add(GameEvent.InnerRouteLockReset(victimId, vColor))
                    }
                }
            }
        }

        // Recompute teammate stacks & protection strictly from node positions
        val restacked = StackManager.recomputeStacks(gotiyan, state.players, state.gameMode)
        if (matchingMove.willStackWithTeammate && updatedGoti.currentNodeId != null) {
            val stackedIds = restacked
                .filter { it.currentNodeId == updatedGoti.currentNodeId && it.isStacked }
                .map { it.gotiId }
            if (stackedIds.size >= 2) {
                events.add(GameEvent.TeamStackFormed(updatedGoti.currentNodeId, stackedIds))
            }
        }

        var nextState = state.copy(
            remainingPoints = remainingOrdinary.coerceAtLeast(0),
            remainingEntryTriggers = remainingEntryTriggers,
            captureBonusPoints = captureBonusPoints.coerceAtLeast(0),
            captureBonusGotiId = captureBonusGotiId,
            captureBonusAwardedThisTurn = captureBonusAwardedThisTurn,
            playerStates = playerStates,
            routeLockStates = locks,
            gotiStates = restacked,
            totalCapturesInMatch = totalCapturesInMatch,
            actionSequence = state.actionSequence + 1,
        )

        // Check victory conditions
        val winningTeamId = ChhariRules.findWinningTeamId(nextState)
        val individualWin = nextState.gameMode == GameMode.INDIVIDUAL_4P &&
            ChhariRules.hasPlayerWon(nextState, activePlayerId)
        if (individualWin || winningTeamId != null) {
            val duration = (clockMillis() - nextState.matchStartTimeMillis).coerceAtLeast(0L)
            nextState = nextState.copy(
                turnPhase = TurnPhase.GAME_OVER,
                gameStatus = GameStatus.FINISHED,
                winnerId = if (individualWin) activePlayerId else null,
                winnerTeamId = winningTeamId,
                matchDurationMillis = duration,
                noMoveReason = null,
            )
            events.add(
                GameEvent.GameWon(
                    winnerPlayerId = nextState.winnerId,
                    winnerTeamId = nextState.winnerTeamId,
                    totalCaptures = nextState.totalCapturesInMatch,
                )
            )
            return EngineResult(nextState, events, accepted = true)
        }

        // Check if player still has points and legal moves left
        if (nextState.remainingPoints == 0 && nextState.captureBonusPoints == 0) {
            val advanced = advanceToNextPlayer(nextState)
            return EngineResult(advanced.first, events + advanced.second, accepted = true)
        }

        val remainingLegal = ChhariRules.getLegalMoves(nextState, board)
        if (remainingLegal.isEmpty()) {
            val reason = ChhariRules.determineNoMoveReason(nextState, board)
            nextState = nextState.copy(
                turnPhase = TurnPhase.NO_LEGAL_MOVES,
                noMoveReason = reason,
            )
            events.add(GameEvent.NoLegalMoves(activePlayerId, reason))
        }
        return EngineResult(nextState, events, accepted = true)
    }

    fun nextTurn(state: GameState): EngineResult {
        if (state.gameStatus == GameStatus.FINISHED || state.turnPhase == TurnPhase.GAME_OVER) {
            return rejected(state, "Game is already over")
        }
        val (next, events) = advanceToNextPlayer(state)
        return EngineResult(next, events, accepted = true)
    }

    private fun advanceToNextPlayer(state: GameState): Pair<GameState, List<GameEvent>> {
        val nextIndex = (state.activePlayerIndex + 1) % state.players.size
        val nextTurnNum = if (nextIndex == 0) state.turnNumber + 1 else state.turnNumber
        val nextState = state.copy(
            activePlayerIndex = nextIndex,
            turnNumber = nextTurnNum,
            turnPhase = TurnPhase.THROWING,
            currentTurnThrows = emptyList(),
            currentTurnPoints = 0,
            remainingPoints = 0,
            remainingEntryTriggers = 0,
            captureBonusPoints = 0,
            captureBonusGotiId = null,
            captureBonusAwardedThisTurn = false,
            noMoveReason = null,
            actionSequence = state.actionSequence + 1,
        )
        return nextState to listOf(
            GameEvent.TurnStarted(
                playerId = nextState.activePlayerId,
                color = nextState.activePlayer.playerColor,
                turnNumber = nextTurnNum,
            )
        )
    }

    fun saveGameState(state: GameState): String = json.encodeToString(state)

    fun restoreGameState(serialized: String): GameState = json.decodeFromString(serialized)

    private fun rejected(state: GameState, reason: String): EngineResult =
        EngineResult(state, listOf(GameEvent.ActionRejected(reason)), accepted = false)

    companion object {
        fun defaultPlayers(
            gameMode: GameMode,
            humanSeats: Set<PlayerColor> = setOf(PlayerColor.YELLOW),
            aiDifficulty: AiDifficulty = AiDifficulty.MEDIUM,
        ): List<Player> = ChhariRules.defaultPlayerColorsInTurnOrder().map { color ->
            val isHuman = color in humanSeats
            Player(
                playerId = color.playerId,
                playerName = color.name.lowercase().replaceFirstChar { it.uppercase() },
                playerColor = color,
                teamId = TeamManager.teamIdFor(color, gameMode),
                playerType = if (isHuman) PlayerType.HUMAN else PlayerType.AI,
                aiDifficulty = aiDifficulty,
            )
        }
    }
}
