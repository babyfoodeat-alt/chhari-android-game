package com.chhari.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import com.chhari.game.localization.LocalAppLanguage
import com.chhari.game.localization.LocalStrings
import com.chhari.game.localization.LocalizationProvider
import com.chhari.game.screens.AboutScreen
import com.chhari.game.screens.GameBoardScreen
import com.chhari.game.screens.GameModeScreen
import com.chhari.game.screens.HistoryScreen
import com.chhari.game.screens.LanguageScreen
import com.chhari.game.screens.MainMenuScreen
import com.chhari.game.screens.MatchResultScreen
import com.chhari.game.screens.MatchSettingsScreen
import com.chhari.game.screens.PlayerSetupScreen
import com.chhari.game.screens.RulesScreen
import com.chhari.game.screens.SettingsScreen
import com.chhari.game.screens.SplashScreen
import com.chhari.game.ui.ChhariTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ChhariViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val history by viewModel.recentHistory.collectAsState()
            val language = uiState.settings.language
            val strings = LocalizationProvider.stringsFor(language)

            CompositionLocalProvider(
                LocalAppLanguage provides language,
                LocalStrings provides strings,
                LocalLayoutDirection provides language.layoutDirection,
            ) {
                ChhariTheme {
                    when (uiState.currentScreen) {
                        AppScreen.SPLASH -> SplashScreen(
                            onFinished = { viewModel.navigateTo(AppScreen.MAIN_MENU) }
                        )
                        AppScreen.MAIN_MENU -> MainMenuScreen(
                            hasSavedMatch = uiState.hasSavedMatch,
                            onResumeMatch = viewModel::resumeSavedMatch,
                            onPlayGame = { viewModel.navigateTo(AppScreen.GAME_MODE) },
                            onPlayWithComputer = viewModel::startComputerQuickFlow,
                            onLocalMultiplayer = viewModel::startLocalMultiplayerFlow,
                            onNavigate = viewModel::navigateTo,
                        )
                        AppScreen.GAME_MODE -> GameModeScreen(
                            selectedMode = uiState.matchConfig.gameMode,
                            onSelectMode = viewModel::updateGameMode,
                            onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                            onNext = { viewModel.navigateTo(AppScreen.MATCH_SETTINGS) },
                        )
                        AppScreen.MATCH_SETTINGS -> MatchSettingsScreen(
                            uiState = uiState,
                            onSelectKuttMode = viewModel::updateKuttMode,
                            onSelectCaptureBonusMode = viewModel::updateCaptureBonusMode,
                            onToggleQuickThrow = viewModel::updateQuickThrow,
                            onToggleAnimations = viewModel::updateAnimationsEnabled,
                            onToggleSound = viewModel::updateSoundEnabled,
                            onOpenLanguage = { viewModel.navigateTo(AppScreen.LANGUAGE) },
                            onBack = { viewModel.navigateTo(AppScreen.GAME_MODE) },
                            onNext = { viewModel.navigateTo(AppScreen.PLAYER_SETUP) },
                        )
                        AppScreen.PLAYER_SETUP -> PlayerSetupScreen(
                            players = uiState.matchConfig.players,
                            gameMode = uiState.matchConfig.gameMode,
                            onUpdatePlayer = viewModel::updatePlayerConfig,
                            onBack = { viewModel.navigateTo(AppScreen.MATCH_SETTINGS) },
                            onStartMatch = viewModel::startNewMatch,
                        )
                        AppScreen.GAME_BOARD -> GameBoardScreen(
                            uiState = uiState,
                            board = viewModel.board,
                            onStickTapped = viewModel::onStickTappedToArrange,
                            onSelectThrowStyle = viewModel::onSelectThrowStyle,
                            onThrowSticks = viewModel::onHumanThrowSticks,
                            onGotiSelected = viewModel::onGotiSelected,
                            onSelectPointSource = viewModel::onSelectPointSource,
                            onSelectRouteChoice = viewModel::onSelectRouteChoice,
                            onSelectSteps = viewModel::onSelectSteps,
                            onConfirmMove = viewModel::onConfirmMove,
                            onNextTurn = viewModel::onAdvanceTurnAfterNoMoves,
                            onPause = { viewModel.togglePauseMenu(true) },
                            onResume = { viewModel.togglePauseMenu(false) },
                            onRestart = viewModel::startNewMatch,
                            onExitMenu = viewModel::exitToMainMenu,
                            onToggleSound = { viewModel.updateSoundEnabled(!uiState.settings.soundEnabled) },
                            onOpenRules = { viewModel.navigateTo(AppScreen.RULES) },
                        )
                        AppScreen.MATCH_RESULT -> {
                            val gs = uiState.gameState
                            if (gs != null) {
                                MatchResultScreen(
                                    state = gs,
                                    onPlayAgain = viewModel::startNewMatch,
                                    onMainMenu = viewModel::exitToMainMenu,
                                )
                            } else {
                                viewModel.navigateTo(AppScreen.MAIN_MENU)
                            }
                        }
                        AppScreen.RULES -> RulesScreen(
                            onBack = {
                                viewModel.navigateTo(
                                    if (uiState.pauseMenuVisible || uiState.gameState?.gameStatus == com.chhari.game.game_engine.GameStatus.PAUSED) {
                                        AppScreen.GAME_BOARD
                                    } else {
                                        uiState.previousScreen.takeIf { it != AppScreen.RULES } ?: AppScreen.MAIN_MENU
                                    }
                                )
                            }
                        )
                        AppScreen.HISTORY -> HistoryScreen(
                            history = history,
                            onClearHistory = viewModel::clearHistory,
                            onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.LANGUAGE -> LanguageScreen(
                            selected = uiState.settings.language,
                            onSelect = viewModel::updateLanguage,
                            onBack = {
                                viewModel.navigateTo(
                                    uiState.previousScreen.takeIf { it != AppScreen.LANGUAGE } ?: AppScreen.MAIN_MENU
                                )
                            },
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = uiState.settings,
                            onToggleSound = viewModel::updateSoundEnabled,
                            onSfxVolume = viewModel::updateSfxVolume,
                            onToggleMusic = viewModel::updateMusicEnabled,
                            onMusicVolume = viewModel::updateMusicVolume,
                            onToggleAnimations = viewModel::updateAnimationsEnabled,
                            onToggleQuickThrow = viewModel::updateQuickThrow,
                            onOpenLanguage = { viewModel.navigateTo(AppScreen.LANGUAGE) },
                            onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.ABOUT -> AboutScreen(
                            onBack = { viewModel.navigateTo(AppScreen.MAIN_MENU) }
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.soundManager.pause()
    }

    override fun onResume() {
        super.onResume()
        viewModel.soundManager.resume()
    }
}
