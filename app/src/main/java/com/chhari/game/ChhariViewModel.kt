package com.chhari.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chhari.game.ai.ChhariAiPlayer
import com.chhari.game.audio.SoundEffect
import com.chhari.game.board.BoardGraph
import com.chhari.game.database.MatchHistoryEntity
import com.chhari.game.database.PlayerProfileEntity
import com.chhari.game.database.SavedMatchEntity
import com.chhari.game.game_engine.ChhariGameEngine
import com.chhari.game.game_engine.GameEvent
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.GameStatus
import com.chhari.game.game_engine.TurnPhase
import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.PointSource
import com.chhari.game.localization.AppLanguage
import com.chhari.game.movement.PointDistributor
import com.chhari.game.players.AiDifficulty
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import com.chhari.game.players.PlayerType
import com.chhari.game.settings.AppSettings
import com.chhari.game.settings.MatchConfig
import com.chhari.game.sticks.StickArrangement
import com.chhari.game.sticks.StickPhysicsEngine
import com.chhari.game.sticks.StickPose
import com.chhari.game.sticks.StickThrow
import com.chhari.game.sticks.ThrowStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class AppScreen {
    SPLASH,
    MAIN_MENU,
    GAME_MODE,
    MATCH_SETTINGS,
    PLAYER_SETUP,
    GAME_BOARD,
    MATCH_RESULT,
    RULES,
    HISTORY,
    LANGUAGE,
    SETTINGS,
    ABOUT,
}

data class GameBanner(
    val id: Long,
    val type: BannerType,
    val text: String,
    val detail: String = "",
)

enum class BannerType { CAPTURE, BONUS, PAKKI, LOCK_OPEN, LOCK_RESET, STACK, INFO }

data class GameUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val previousScreen: AppScreen = AppScreen.MAIN_MENU,
    val settings: AppSettings = AppSettings(),
    val matchConfig: MatchConfig = MatchConfig(),
    val gameState: GameState? = null,
    val hasSavedMatch: Boolean = false,
    val stickPoses: List<StickPose> = StickPhysicsEngine.idlePoses(StickArrangement.DEFAULT),
    val lastStickThrow: StickThrow? = null,
    val isAnimating: Boolean = false,
    val legalMoves: List<LegalMoveOption> = emptyList(),
    val selectedGotiId: String? = null,
    val selectedPointSource: PointSource = PointSource.ORDINARY,
    val selectedRouteChoice: MoveRouteChoice? = null,
    val selectedSteps: Int? = null,
    val animatedGotiPositions: Map<String, Pair<Float, Float>> = emptyMap(),
    val captureFlashNodeId: String? = null,
    val activeBanner: GameBanner? = null,
    val pauseMenuVisible: Boolean = false,
    val quickFlowComputerOnly: Boolean = false,
) {
    val eligibleGotiIds: Set<String>
        get() = PointDistributor.eligibleGotiIds(legalMoves)

    val previewMove: LegalMoveOption?
        get() = if (selectedGotiId != null && selectedSteps != null && selectedRouteChoice != null) {
            legalMoves.firstOrNull {
                it.gotiId == selectedGotiId &&
                    it.pointSource == selectedPointSource &&
                    it.routeChoice == selectedRouteChoice &&
                    it.steps == selectedSteps
            }
        } else {
            null
        }
}

class ChhariViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ChhariApplication
    private val db = app.database
    private val settingsRepo = app.settingsRepository
    val soundManager = app.soundManager
    val board: BoardGraph = BoardGraph.Default
    private val engine = ChhariGameEngine(board = board)
    private val aiPlayer = ChhariAiPlayer(board = board)
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    val recentHistory: StateFlow<List<MatchHistoryEntity>> = db.matchHistoryDao()
        .observeRecentMatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profiles: StateFlow<List<PlayerProfileEntity>> = db.playerProfileDao()
        .observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var activeJob: Job? = null
    private var bannerIdCounter = 0L

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collectLatest { settings ->
                soundManager.updateSettings(
                    soundEnabled = settings.soundEnabled,
                    sfxVolume = settings.sfxVolume,
                    musicEnabled = settings.musicEnabled,
                    musicVolume = settings.musicVolume,
                )
                _uiState.update {
                    it.copy(
                        settings = settings,
                        matchConfig = it.matchConfig.copy(
                            kuttMode = it.matchConfig.kuttMode,
                            captureBonusMode = it.matchConfig.captureBonusMode,
                            quickThrowMode = settings.quickThrowMode,
                            animationsEnabled = settings.animationsEnabled,
                        ),
                    )
                }
            }
        }
        viewModelScope.launch {
            db.savedMatchDao().observeSavedMatch().collectLatest { saved ->
                _uiState.update { it.copy(hasSavedMatch = saved != null) }
            }
        }
    }

    fun navigateTo(screen: AppScreen) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update {
            it.copy(
                previousScreen = if (it.currentScreen != AppScreen.SPLASH && it.currentScreen != screen) it.currentScreen else it.previousScreen,
                currentScreen = screen,
                pauseMenuVisible = if (screen == AppScreen.RULES && it.pauseMenuVisible) true else false,
            )
        }
    }

    fun startComputerQuickFlow() {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val players = listOf(
            Player(PlayerColor.YELLOW.playerId, "You", PlayerColor.YELLOW, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
            Player(PlayerColor.BLUE.playerId, "Blue AI", PlayerColor.BLUE, null, PlayerType.AI, AiDifficulty.MEDIUM),
            Player(PlayerColor.GREEN.playerId, "Green AI", PlayerColor.GREEN, null, PlayerType.AI, AiDifficulty.MEDIUM),
            Player(PlayerColor.RED.playerId, "Red AI", PlayerColor.RED, null, PlayerType.AI, AiDifficulty.MEDIUM),
        )
        _uiState.update {
            it.copy(
                quickFlowComputerOnly = true,
                matchConfig = it.matchConfig.copy(players = players),
                currentScreen = AppScreen.GAME_MODE,
            )
        }
    }

    fun startLocalMultiplayerFlow() {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val players = listOf(
            Player(PlayerColor.YELLOW.playerId, "Yellow", PlayerColor.YELLOW, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
            Player(PlayerColor.BLUE.playerId, "Blue", PlayerColor.BLUE, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
            Player(PlayerColor.GREEN.playerId, "Green", PlayerColor.GREEN, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
            Player(PlayerColor.RED.playerId, "Red", PlayerColor.RED, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
        )
        _uiState.update {
            it.copy(
                quickFlowComputerOnly = false,
                matchConfig = it.matchConfig.copy(players = players),
                currentScreen = AppScreen.GAME_MODE,
            )
        }
    }

    fun updateGameMode(mode: GameMode) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update { it.copy(matchConfig = it.matchConfig.copy(gameMode = mode)) }
    }

    fun updateKuttMode(mode: KuttMode) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update { it.copy(matchConfig = it.matchConfig.copy(kuttMode = mode)) }
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(defaultKuttMode = mode) } }
    }

    fun updateCaptureBonusMode(mode: CaptureBonusMode) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update { it.copy(matchConfig = it.matchConfig.copy(captureBonusMode = mode)) }
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(defaultCaptureBonusMode = mode) } }
    }

    fun updateQuickThrow(enabled: Boolean) {
        _uiState.update { it.copy(matchConfig = it.matchConfig.copy(quickThrowMode = enabled)) }
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(quickThrowMode = enabled) } }
    }

    fun updateAnimationsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(matchConfig = it.matchConfig.copy(animationsEnabled = enabled)) }
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(animationsEnabled = enabled) } }
    }

    fun updateLanguage(language: AppLanguage) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(language = language) } }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(soundEnabled = enabled) } }
    }

    fun updateSfxVolume(vol: Float) {
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(sfxVolume = vol.coerceIn(0f, 1f)) } }
    }

    fun updateMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(musicEnabled = enabled) } }
    }

    fun updateMusicVolume(vol: Float) {
        viewModelScope.launch { settingsRepo.updateSettings { s -> s.copy(musicVolume = vol.coerceIn(0f, 1f)) } }
    }

    fun updatePlayerConfig(color: PlayerColor, transform: (Player) -> Player) {
        _uiState.update { ui ->
            val updated = ui.matchConfig.players.map { p ->
                if (p.playerColor == color) transform(p) else p
            }
            ui.copy(matchConfig = ui.matchConfig.copy(players = updated))
        }
    }

    fun startNewMatch() {
        activeJob?.cancel()
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val cfg = _uiState.value.matchConfig
        val result = engine.startNewGame(
            gameMode = cfg.gameMode,
            kuttMode = cfg.kuttMode,
            captureBonusMode = cfg.captureBonusMode,
            players = cfg.players,
        )
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.GAME_BOARD,
                gameState = result.state,
                stickPoses = StickPhysicsEngine.idlePoses(result.state.stickArrangement),
                lastStickThrow = null,
                legalMoves = emptyList(),
                selectedGotiId = null,
                selectedRouteChoice = null,
                selectedSteps = null,
                animatedGotiPositions = emptyMap(),
                captureFlashNodeId = null,
                activeBanner = null,
                isAnimating = false,
                pauseMenuVisible = false,
            )
        }
        persistMatch(result.state)
        maybeRunAiTurn()
    }

    fun resumeSavedMatch() {
        activeJob?.cancel()
        soundManager.play(SoundEffect.BUTTON_CLICK)
        viewModelScope.launch {
            val saved = db.savedMatchDao().getSavedMatch() ?: return@launch
            val restored = runCatching { engine.restoreGameState(saved.serializedState) }.getOrNull()
                ?: return@launch
            val resumed = engine.dispatch(restored, com.chhari.game.game_engine.GameAction.ResumeGame).state
            val legal = engine.getLegalMoves(resumed)
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.GAME_BOARD,
                    gameState = resumed,
                    stickPoses = StickPhysicsEngine.idlePoses(resumed.stickArrangement),
                    lastStickThrow = resumed.currentTurnThrows.lastOrNull(),
                    legalMoves = legal,
                    selectedGotiId = null,
                    selectedRouteChoice = null,
                    selectedSteps = null,
                    isAnimating = false,
                    pauseMenuVisible = false,
                )
            }
            maybeRunAiTurn()
        }
    }

    fun togglePauseMenu(show: Boolean) {
        val st = _uiState.value.gameState ?: return
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val updated = if (show) {
            engine.dispatch(st, com.chhari.game.game_engine.GameAction.PauseGame).state
        } else {
            engine.dispatch(st, com.chhari.game.game_engine.GameAction.ResumeGame).state
        }
        _uiState.update { it.copy(gameState = updated, pauseMenuVisible = show) }
        if (!show) maybeRunAiTurn()
    }

    fun onStickTappedToArrange(stickIndex: Int) {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.THROWING || st.activePlayer.playerType == PlayerType.AI) return
        val order = st.stickArrangement.stickOrder.toMutableList()
        val flips = st.stickArrangement.flipPreview.toMutableList()
        val pos = order.indexOf(stickIndex)
        if (pos >= 0) {
            flips[stickIndex] = !flips[stickIndex]
            val swapPos = (pos + 1) % 4
            val tmp = order[pos]
            order[pos] = order[swapPos]
            order[swapPos] = tmp
        }
        val arr = StickArrangement(order, flips)
        val res = engine.arrangeSticks(st, arr)
        if (res.accepted) {
            soundManager.play(SoundEffect.STICK_ARRANGE)
            _uiState.update {
                it.copy(
                    gameState = res.state,
                    stickPoses = StickPhysicsEngine.idlePoses(arr),
                )
            }
        }
    }

    fun onSelectThrowStyle(style: ThrowStyle) {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.THROWING || st.activePlayer.playerType == PlayerType.AI) return
        val res = engine.selectThrowStyle(st, style)
        if (res.accepted) {
            soundManager.play(SoundEffect.BUTTON_CLICK)
            _uiState.update { it.copy(gameState = res.state) }
        }
    }

    fun onHumanThrowSticks() {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.THROWING || st.gameStatus != GameStatus.IN_PROGRESS) return
        if (st.activePlayer.playerType == PlayerType.AI) return
        executeThrowAnimated()
    }

    private fun executeThrowAnimated(onComplete: (() -> Unit)? = null) {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.THROWING) return

        val res = engine.throwSticks(st)
        if (!res.accepted) return
        val stickThrow = res.events.filterIsInstance<GameEvent.SticksThrown>().first().stickThrow

        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnimating = true) }
            soundManager.play(SoundEffect.STICK_THROW)

            val animEnabled = _uiState.value.matchConfig.animationsEnabled
            val quickThrow = _uiState.value.matchConfig.quickThrowMode
            val trajectories = StickPhysicsEngine.buildTrajectories(stickThrow, st.stickArrangement)

            if (animEnabled) {
                val totalMs = if (quickThrow) 260 else stickThrow.throwStyle.durationMs
                val steps = if (quickThrow) 12 else 30
                val delayMs = (totalMs / steps).toLong().coerceAtLeast(16L)
                var playedLand = false
                for (i in 1..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    if (!playedLand && t >= 0.56f) {
                        playedLand = true
                        soundManager.play(SoundEffect.STICK_LAND)
                    }
                    val poses = StickPhysicsEngine.evaluate(trajectories, t, st.stickArrangement)
                    _uiState.update { it.copy(stickPoses = poses) }
                    delay(delayMs)
                }
            } else {
                soundManager.play(SoundEffect.STICK_LAND)
            }

            // Guarantee final settled faces match stickThrow.stickWhiteSidesUp EXACTLY
            val finalPoses = StickPhysicsEngine.evaluate(trajectories, 1f, st.stickArrangement)
            val legal = engine.getLegalMoves(res.state)
            _uiState.update {
                it.copy(
                    gameState = res.state,
                    stickPoses = finalPoses,
                    lastStickThrow = stickThrow,
                    legalMoves = legal,
                    selectedGotiId = null,
                    selectedPointSource = if (res.state.remainingPoints > 0) PointSource.ORDINARY else PointSource.CAPTURE_BONUS,
                    selectedRouteChoice = null,
                    selectedSteps = null,
                    isAnimating = false,
                )
            }
            persistMatch(res.state)
            emitBannersForEvents(res.events)
            onComplete?.invoke()
            maybeRunAiTurn()
        }
    }

    fun onGotiSelected(gotiId: String) {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.MOVING || st.activePlayer.playerType == PlayerType.AI) return
        val moves = PointDistributor.movesForGoti(ui.legalMoves, gotiId)
        if (moves.isEmpty()) return

        soundManager.play(SoundEffect.BUTTON_CLICK)
        val sources = PointDistributor.availableSourcesForGoti(ui.legalMoves, gotiId)
        val source = if (ui.selectedPointSource in sources) ui.selectedPointSource else sources.first()
        val routes = PointDistributor.availableRoutesForGoti(ui.legalMoves, gotiId, source)
        val route = routes.firstOrNull { it == MoveRouteChoice.INNER_ROUTE } ?: routes.first()
        val stepOpts = PointDistributor.stepOptions(ui.legalMoves, gotiId, source, route)
        val defaultSteps = stepOpts.firstOrNull { it.willFinish }?.steps
            ?: stepOpts.firstOrNull { it.willBecomePakki }?.steps
            ?: stepOpts.firstOrNull { it.willCaptureGotiIds.isNotEmpty() }?.steps
            ?: stepOpts.lastOrNull()?.steps

        _uiState.update {
            it.copy(
                selectedGotiId = gotiId,
                selectedPointSource = source,
                selectedRouteChoice = route,
                selectedSteps = defaultSteps,
            )
        }
    }

    fun onSelectPointSource(source: PointSource) {
        val ui = _uiState.value
        val gotiId = ui.selectedGotiId ?: return
        val routes = PointDistributor.availableRoutesForGoti(ui.legalMoves, gotiId, source)
        if (routes.isEmpty()) return
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val route = routes.first()
        val stepOpts = PointDistributor.stepOptions(ui.legalMoves, gotiId, source, route)
        _uiState.update {
            it.copy(
                selectedPointSource = source,
                selectedRouteChoice = route,
                selectedSteps = stepOpts.lastOrNull()?.steps,
            )
        }
    }

    fun onSelectRouteChoice(route: MoveRouteChoice) {
        val ui = _uiState.value
        val gotiId = ui.selectedGotiId ?: return
        val stepOpts = PointDistributor.stepOptions(ui.legalMoves, gotiId, ui.selectedPointSource, route)
        if (stepOpts.isEmpty()) return
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update {
            it.copy(
                selectedRouteChoice = route,
                selectedSteps = stepOpts.firstOrNull { m -> m.willFinish }?.steps ?: stepOpts.lastOrNull()?.steps,
            )
        }
    }

    fun onSelectSteps(steps: Int) {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update { it.copy(selectedSteps = steps) }
    }

    fun onConfirmMove() {
        val ui = _uiState.value
        if (ui.isAnimating) return
        val move = ui.previewMove ?: return
        executeMoveAnimated(move)
    }

    private fun executeMoveAnimated(move: LegalMoveOption) {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.MOVING) return

        val res = engine.moveGoti(
            state = st,
            gotiId = move.gotiId,
            steps = move.steps,
            pointSource = move.pointSource,
            routeChoice = move.routeChoice,
        )
        if (!res.accepted) return

        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnimating = true) }

            val animEnabled = _uiState.value.matchConfig.animationsEnabled
            if (animEnabled && move.pathNodeIds.isNotEmpty()) {
                val startNode = board.findNode(move.startNodeId)
                var prevX = startNode?.xCoordinate ?: 0f
                var prevY = startNode?.yCoordinate ?: 0f

                for (nId in move.pathNodeIds) {
                    val target = board.findNode(nId) ?: continue
                    soundManager.play(SoundEffect.GOTI_MOVE)
                    val frames = 5
                    for (f in 1..frames) {
                        val t = f.toFloat() / frames
                        val x = prevX + (target.xCoordinate - prevX) * t
                        val y = prevY + (target.yCoordinate - prevY) * t
                        _uiState.update {
                            it.copy(animatedGotiPositions = mapOf(move.gotiId to (x to y)))
                        }
                        delay(26L)
                    }
                    prevX = target.xCoordinate
                    prevY = target.yCoordinate
                }
            } else {
                soundManager.play(SoundEffect.GOTI_MOVE)
            }

            // Capture visual flash & sound effects
            val captureEvt = res.events.filterIsInstance<GameEvent.GotiCaptured>().firstOrNull()
            if (captureEvt != null) {
                soundManager.play(SoundEffect.CAPTURE)
                _uiState.update { it.copy(captureFlashNodeId = captureEvt.nodeId) }
                delay(if (animEnabled) 320L else 60L)
            }
            if (res.events.any { it is GameEvent.GotiBecamePakki }) {
                soundManager.play(SoundEffect.PAKKI)
            }
            if (res.events.any { it is GameEvent.InnerRouteUnlocked }) {
                soundManager.play(SoundEffect.LOCK_OPEN)
            }
            if (res.events.any { it is GameEvent.InnerRouteLockReset }) {
                soundManager.play(SoundEffect.LOCK_CLOSE)
            }
            if (res.events.any { it is GameEvent.GameWon }) {
                soundManager.play(SoundEffect.WIN)
            }

            val isGameOver = res.state.gameStatus == GameStatus.FINISHED
            val legal = if (isGameOver) emptyList() else engine.getLegalMoves(res.state)
            _uiState.update {
                it.copy(
                    gameState = res.state,
                    animatedGotiPositions = emptyMap(),
                    captureFlashNodeId = null,
                    legalMoves = legal,
                    selectedGotiId = null,
                    selectedPointSource = if (res.state.remainingPoints > 0) PointSource.ORDINARY else PointSource.CAPTURE_BONUS,
                    selectedRouteChoice = null,
                    selectedSteps = null,
                    isAnimating = false,
                    stickPoses = if (res.state.turnPhase == TurnPhase.THROWING) {
                        StickPhysicsEngine.idlePoses(res.state.stickArrangement)
                    } else {
                        it.stickPoses
                    },
                    currentScreen = if (isGameOver) AppScreen.MATCH_RESULT else it.currentScreen,
                )
            }

            emitBannersForEvents(res.events)

            if (isGameOver) {
                recordCompletedMatch(res.state)
                db.savedMatchDao().clearSavedMatch()
            } else {
                persistMatch(res.state)
                maybeRunAiTurn()
            }
        }
    }

    fun onAdvanceTurnAfterNoMoves() {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.isAnimating || st.turnPhase != TurnPhase.NO_LEGAL_MOVES) return
        soundManager.play(SoundEffect.BUTTON_CLICK)
        val res = engine.nextTurn(st)
        _uiState.update {
            it.copy(
                gameState = res.state,
                legalMoves = emptyList(),
                lastStickThrow = null,
                stickPoses = StickPhysicsEngine.idlePoses(res.state.stickArrangement),
                selectedGotiId = null,
                selectedRouteChoice = null,
                selectedSteps = null,
            )
        }
        persistMatch(res.state)
        maybeRunAiTurn()
    }

    private fun maybeRunAiTurn() {
        val ui = _uiState.value
        val st = ui.gameState ?: return
        if (ui.currentScreen != AppScreen.GAME_BOARD) return
        if (ui.pauseMenuVisible || ui.isAnimating) return
        if (st.gameStatus != GameStatus.IN_PROGRESS) return
        if (st.activePlayer.playerType != PlayerType.AI) return

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            delay(420L)
            val current = _uiState.value.gameState ?: return@launch
            if (current.gameStatus != GameStatus.IN_PROGRESS || _uiState.value.pauseMenuVisible) return@launch
            when (current.turnPhase) {
                TurnPhase.THROWING -> executeThrowAnimated()
                TurnPhase.MOVING -> {
                    val chosen = aiPlayer.chooseMove(current, current.activePlayer.aiDifficulty)
                    if (chosen != null) {
                        executeMoveAnimated(chosen)
                    } else {
                        onAdvanceTurnAfterNoMoves()
                    }
                }
                TurnPhase.NO_LEGAL_MOVES -> {
                    delay(650L)
                    val stillSt = _uiState.value.gameState
                    if (stillSt?.turnPhase == TurnPhase.NO_LEGAL_MOVES) {
                        val res = engine.nextTurn(stillSt)
                        _uiState.update {
                            it.copy(
                                gameState = res.state,
                                legalMoves = emptyList(),
                                lastStickThrow = null,
                                stickPoses = StickPhysicsEngine.idlePoses(res.state.stickArrangement),
                            )
                        }
                        persistMatch(res.state)
                        maybeRunAiTurn()
                    }
                }
                TurnPhase.GAME_OVER -> Unit
            }
        }
    }

    private fun emitBannersForEvents(events: List<GameEvent>) {
        val banner = when {
            events.any { it is GameEvent.InnerRouteLockReset } ->
                GameBanner(++bannerIdCounter, BannerType.LOCK_RESET, "LOCK_RESET")
            events.any { it is GameEvent.GotiCaptured } -> {
                val c = events.filterIsInstance<GameEvent.GotiCaptured>().first()
                GameBanner(
                    ++bannerIdCounter,
                    BannerType.CAPTURE,
                    "CAPTURE",
                    detail = if (c.bonusAwarded) "+4" else "",
                )
            }
            events.any { it is GameEvent.InnerRouteUnlocked } ->
                GameBanner(++bannerIdCounter, BannerType.LOCK_OPEN, "LOCK_OPEN")
            events.any { it is GameEvent.GotiBecamePakki } ->
                GameBanner(++bannerIdCounter, BannerType.PAKKI, "PAKKI")
            events.any { it is GameEvent.TeamStackFormed } ->
                GameBanner(++bannerIdCounter, BannerType.STACK, "STACK")
            else -> null
        } ?: return

        _uiState.update { it.copy(activeBanner = banner) }
        val capturedId = banner.id
        viewModelScope.launch {
            delay(2100L)
            _uiState.update { ui ->
                if (ui.activeBanner?.id == capturedId) ui.copy(activeBanner = null) else ui
            }
        }
    }

    private fun persistMatch(state: GameState) {
        viewModelScope.launch {
            if (state.gameStatus == GameStatus.FINISHED) return@launch
            db.savedMatchDao().saveMatch(
                SavedMatchEntity(
                    matchId = state.matchId,
                    serializedState = engine.saveGameState(state),
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
        }
    }

    private fun recordCompletedMatch(state: GameState) {
        viewModelScope.launch {
            val winnerPlayer = state.players.firstOrNull { it.playerId == state.winnerId }
            val winnerLabel = when {
                state.winnerTeamId == "team_a" -> "Team A (Yellow + Red)"
                state.winnerTeamId == "team_b" -> "Team B (Blue + Green)"
                winnerPlayer != null -> winnerPlayer.playerName
                else -> "Winner"
            }
            val summaryMap = state.players.associate { p ->
                val ps = state.playerStates[p.playerId]
                p.playerName to "Cap:${ps?.capturesMade ?: 0}, Fin:${state.finishedCount(p.playerId)}"
            }
            db.matchHistoryDao().insertHistory(
                MatchHistoryEntity(
                    matchId = state.matchId,
                    gameMode = state.gameMode.name,
                    kuttMode = state.kuttMode.name,
                    captureBonusMode = state.captureBonusMode.name,
                    winnerLabel = winnerLabel,
                    winnerColor = winnerPlayer?.playerColor?.name,
                    winnerTeamId = state.winnerTeamId,
                    totalCaptures = state.totalCapturesInMatch,
                    durationMillis = state.matchDurationMillis,
                    playedAtMillis = System.currentTimeMillis(),
                    summaryJson = json.encodeToString(summaryMap),
                )
            )
            // Update local profiles
            state.players.filter { it.playerType == PlayerType.HUMAN }.forEach { p ->
                val won = p.playerId == state.winnerId ||
                    (state.winnerTeamId != null && p.teamId == state.winnerTeamId)
                val ps = state.playerStates[p.playerId]
                val existing = db.playerProfileDao().getProfile(p.playerColor.name)
                db.playerProfileDao().upsertProfile(
                    PlayerProfileEntity(
                        profileId = p.playerColor.name,
                        displayName = p.playerName,
                        wins = (existing?.wins ?: 0) + if (won) 1 else 0,
                        matchesPlayed = (existing?.matchesPlayed ?: 0) + 1,
                        totalCaptures = (existing?.totalCaptures ?: 0) + (ps?.capturesMade ?: 0),
                        lastUsedAtMillis = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun clearHistory() {
        soundManager.play(SoundEffect.BUTTON_CLICK)
        viewModelScope.launch { db.matchHistoryDao().clearHistory() }
    }

    fun exitToMainMenu() {
        activeJob?.cancel()
        soundManager.play(SoundEffect.BUTTON_CLICK)
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.MAIN_MENU,
                pauseMenuVisible = false,
                isAnimating = false,
            )
        }
    }
}
