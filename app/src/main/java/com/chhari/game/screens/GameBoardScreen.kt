package com.chhari.game.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chhari.game.BannerType
import com.chhari.game.GameUiState
import com.chhari.game.animations.ChhariBoardCanvas
import com.chhari.game.animations.ChhariSticksCanvas
import com.chhari.game.board.BoardGraph
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_engine.TurnPhase
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.MoveRouteChoice
import com.chhari.game.game_rules.NoMoveReason
import com.chhari.game.game_rules.PointSource
import com.chhari.game.localization.LocalStrings
import com.chhari.game.movement.PointDistributor
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import com.chhari.game.players.PlayerType
import com.chhari.game.sticks.ThrowStyle
import com.chhari.game.ui.BrassCard
import com.chhari.game.ui.ChhariColors
import com.chhari.game.ui.GoldPrimaryButton
import com.chhari.game.ui.WoodBackground
import com.chhari.game.ui.WoodSecondaryButton
import com.chhari.game.ui.composePrimary
import kotlinx.coroutines.delay

@Composable
fun GameBoardScreen(
    uiState: GameUiState,
    board: BoardGraph,
    onStickTapped: (Int) -> Unit,
    onSelectThrowStyle: (ThrowStyle) -> Unit,
    onThrowSticks: () -> Unit,
    onGotiSelected: (String) -> Unit,
    onSelectPointSource: (PointSource) -> Unit,
    onSelectRouteChoice: (MoveRouteChoice) -> Unit,
    onSelectSteps: (Int) -> Unit,
    onConfirmMove: () -> Unit,
    onNextTurn: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExitMenu: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenRules: () -> Unit,
) {
    val state = uiState.gameState ?: return
    val strings = LocalStrings.current

    var pulsePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            for (i in 0..20) {
                pulsePhase = i / 20f
                delay(45L)
            }
        }
    }

    var confirmRestart by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    val activePlayer = state.activePlayer
    val isHumanTurn = activePlayer.playerType == PlayerType.HUMAN

    WoodBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 1. Top compact HUD: active turn, sound, pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = activePlayer.playerColor.composePrimary().copy(alpha = 0.24f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, activePlayer.playerColor.composePrimary()),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorDot(activePlayer.playerColor, sizeDp = 16)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isHumanTurn) "${activePlayer.playerName}${strings.yourTurn}" else "${activePlayer.playerName} • ${strings.aiThinking}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChhariColors.TextLight,
                            maxLines = 1,
                        )
                    }
                }
                IconButton(onClick = onToggleSound) {
                    Icon(
                        imageVector = if (uiState.settings.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Sound",
                        tint = ChhariColors.BrightGold,
                    )
                }
                IconButton(onClick = onPause) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause", tint = ChhariColors.BrightGold)
                }
            }

            Spacer(Modifier.height(4.dp))

            // 2. Player status strip (lock state, finished count, captures)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.players.forEach { p ->
                    PlayerMiniBadge(
                        player = p,
                        isActive = p.playerId == state.activePlayerId,
                        finishedCount = state.finishedCount(p.playerId),
                        unlocked = state.isInnerRouteUnlocked(p.playerId),
                        captures = state.playerStates[p.playerId]?.capturesMade ?: 0,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // 3. Animated Event Banner (Kutt / +4 Bonus / Pakki / Lock / Stack)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ChhariBoardCanvas(
                    state = state,
                    board = board,
                    eligibleGotiIds = if (isHumanTurn) uiState.eligibleGotiIds else emptySet(),
                    selectedGotiId = uiState.selectedGotiId,
                    previewMove = uiState.previewMove,
                    animatedGotiPositions = uiState.animatedGotiPositions,
                    pulsePhase = pulsePhase,
                    captureFlashNodeId = uiState.captureFlashNodeId,
                    onGotiTapped = onGotiSelected,
                    modifier = Modifier.fillMaxWidth(0.98f),
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.activeBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    uiState.activeBanner?.let { banner ->
                        val text = when (banner.type) {
                            BannerType.CAPTURE -> "${strings.captureBanner} ${if (banner.detail.isNotEmpty()) strings.bonusAwardedBanner else ""}"
                            BannerType.BONUS -> strings.bonusAwardedBanner
                            BannerType.PAKKI -> strings.pakkiBanner
                            BannerType.LOCK_OPEN -> strings.lockOpenedBanner
                            BannerType.LOCK_RESET -> strings.lockResetBanner
                            BannerType.STACK -> strings.stackProtected
                            BannerType.INFO -> banner.text
                        }
                        Surface(
                            color = when (banner.type) {
                                BannerType.CAPTURE, BannerType.LOCK_RESET -> ChhariColors.DangerRed.copy(alpha = 0.94f)
                                BannerType.PAKKI, BannerType.BONUS -> ChhariColors.BrassGold.copy(alpha = 0.96f)
                                else -> ChhariColors.SuccessGreen.copy(alpha = 0.94f)
                            },
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                text = text,
                                color = if (banner.type == BannerType.PAKKI || banner.type == BannerType.BONUS) ChhariColors.DeepWalnut else Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 4. Score & Turn Throw History Ribbon
            ScoreAndHistoryBar(state = state)

            Spacer(Modifier.height(6.dp))

            // 5. Lower Action Area (sticks throw tray OR point distribution controls OR no-legal-move notice)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (state.turnPhase) {
                    TurnPhase.THROWING -> {
                        val canThrow = isHumanTurn && !uiState.isAnimating
                        if (state.currentTurnThrows.isNotEmpty()) {
                            Text(
                                text = strings.throwAgain,
                                color = ChhariColors.BrightGold,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else if (isHumanTurn) {
                            Text(
                                text = strings.arrangeSticksHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChhariColors.TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        ChhariSticksCanvas(
                            poses = uiState.stickPoses,
                            canArrange = canThrow,
                            canThrow = canThrow,
                            onStickTapped = onStickTapped,
                            onFlickThrow = onThrowSticks,
                        )
                        // Throw style chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ThrowStyle.entries.forEach { style ->
                                val label = when (style) {
                                    ThrowStyle.NORMAL -> strings.styleNormal
                                    ThrowStyle.GENTLE_DROP -> strings.styleGentle
                                    ThrowStyle.STRONG_THROW -> strings.styleStrong
                                    ThrowStyle.FAST_THROW -> strings.styleFast
                                }
                                FilterChip(
                                    selected = state.selectedThrowStyle == style,
                                    onClick = { onSelectThrowStyle(style) },
                                    label = { Text(label, fontSize = 12.sp) },
                                    enabled = canThrow,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChhariColors.BrassGold,
                                        selectedLabelColor = ChhariColors.DeepWalnut,
                                    ),
                                )
                            }
                        }
                        GoldPrimaryButton(
                            text = if (state.currentTurnThrows.isNotEmpty()) strings.throwAgain else strings.throwSticks,
                            icon = Icons.Default.Casino,
                            enabled = canThrow,
                            onClick = onThrowSticks,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    TurnPhase.MOVING -> {
                        MoveControlPanel(
                            uiState = uiState,
                            state = state,
                            isHumanTurn = isHumanTurn,
                            onGotiSelected = onGotiSelected,
                            onSelectPointSource = onSelectPointSource,
                            onSelectRouteChoice = onSelectRouteChoice,
                            onSelectSteps = onSelectSteps,
                            onConfirmMove = onConfirmMove,
                        )
                    }

                    TurnPhase.NO_LEGAL_MOVES -> {
                        val reasonMsg = when (state.noMoveReason) {
                            NoMoveReason.NEED_1_4_OR_8_TO_START -> strings.need148ToStart
                            NoMoveReason.CANNOT_EXCEED_WINNING_BOX -> strings.cannotExceedWinBox
                            NoMoveReason.INNER_ROUTE_LOCKED_NEED_KUTT -> strings.innerLockedNeedKutt
                            else -> strings.noEligibleGoti
                        }
                        BrassCard(borderColor = ChhariColors.DangerRed.copy(alpha = 0.7f)) {
                            Text(
                                text = reasonMsg,
                                style = MaterialTheme.typography.bodyLarge,
                                color = ChhariColors.TextLight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            GoldPrimaryButton(
                                text = strings.skipNextTurn,
                                onClick = onNextTurn,
                                enabled = isHumanTurn && !uiState.isAnimating,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    TurnPhase.GAME_OVER -> Unit
                }
            }
        }
    }

    // Pause Overlay Dialog
    if (uiState.pauseMenuVisible) {
        AlertDialog(
            onDismissRequest = onResume,
            containerColor = ChhariColors.PanelSurface,
            title = { Text(strings.pausedTitle, color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoldPrimaryButton(strings.resume, onClick = onResume, icon = Icons.Default.PlayArrow, modifier = Modifier.fillMaxWidth())
                    WoodSecondaryButton(strings.restartMatch, onClick = { confirmRestart = true }, icon = Icons.Default.Refresh, modifier = Modifier.fillMaxWidth())
                    WoodSecondaryButton(strings.gameRules, onClick = onOpenRules, modifier = Modifier.fillMaxWidth())
                    WoodSecondaryButton(
                        text = if (uiState.settings.soundEnabled) "${strings.allSound}: ON" else "${strings.allSound}: OFF",
                        onClick = onToggleSound,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    WoodSecondaryButton(strings.exitToMenu, onClick = { confirmExit = true }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {},
        )
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            containerColor = ChhariColors.PanelSurface,
            title = { Text(strings.restartMatch, color = ChhariColors.BrightGold) },
            text = { Text(strings.confirmRestartMsg, color = ChhariColors.TextLight) },
            confirmButton = {
                TextButton(onClick = { confirmRestart = false; onRestart() }) {
                    Text(strings.confirm, color = ChhariColors.BrightGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestart = false }) {
                    Text(strings.cancel, color = ChhariColors.TextMuted)
                }
            },
        )
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = ChhariColors.PanelSurface,
            title = { Text(strings.exitToMenu, color = ChhariColors.BrightGold) },
            text = { Text(strings.confirmExitMsg, color = ChhariColors.TextLight) },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; onExitMenu() }) {
                    Text(strings.confirm, color = ChhariColors.BrightGold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text(strings.cancel, color = ChhariColors.TextMuted)
                }
            },
        )
    }
}

@Composable
private fun PlayerMiniBadge(
    player: Player,
    isActive: Boolean,
    finishedCount: Int,
    unlocked: Boolean,
    captures: Int,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) player.playerColor.composePrimary().copy(alpha = 0.25f) else ChhariColors.PanelSurface,
        border = androidx.compose.foundation.BorderStroke(
            width = if (isActive) 1.6.dp else 0.8.dp,
            color = if (isActive) ChhariColors.BrightGold else player.playerColor.composePrimary().copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ColorDot(player.playerColor, sizeDp = 11)
            Text(
                text = "$finishedCount/4",
                style = MaterialTheme.typography.bodyMedium,
                color = ChhariColors.TextLight,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                imageVector = if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                contentDescription = null,
                tint = if (unlocked) ChhariColors.SuccessGreen else ChhariColors.TextMuted,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "⚔$captures",
                fontSize = 11.sp,
                color = ChhariColors.TextMuted,
            )
        }
    }
}

@Composable
private fun ScoreAndHistoryBar(state: GameState) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ChhariColors.PanelSurfaceAlt)
            .border(1.dp, ChhariColors.BrassGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Throw sequence pills
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.currentTurnThrows.isEmpty()) {
                Text("—", color = ChhariColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                state.currentTurnThrows.forEach { t ->
                    val lbl = if (t.isChari) "C=4" else "${t.score}"
                    Surface(
                        color = if (t.isExtraThrow) ChhariColors.BrassGold else ChhariColors.WarmWood,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = lbl,
                            color = if (t.isExtraThrow) ChhariColors.DeepWalnut else ChhariColors.TextLight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${strings.remainingLabel}: ${state.remainingPoints}",
                color = ChhariColors.BrightGold,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
            if (state.captureBonusPoints > 0) {
                Surface(color = ChhariColors.DangerRed, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "${strings.bonusPoolLabel}: ${state.captureBonusPoints}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MoveControlPanel(
    uiState: GameUiState,
    state: GameState,
    isHumanTurn: Boolean,
    onGotiSelected: (String) -> Unit,
    onSelectPointSource: (PointSource) -> Unit,
    onSelectRouteChoice: (MoveRouteChoice) -> Unit,
    onSelectSteps: (Int) -> Unit,
    onConfirmMove: () -> Unit,
) {
    val strings = LocalStrings.current
    val eligibleIds = uiState.eligibleGotiIds

    BrassCard {
        Text(
            text = strings.selectGotiHint,
            style = MaterialTheme.typography.bodyMedium,
            color = ChhariColors.TextMuted,
        )
        Spacer(Modifier.height(6.dp))

        // Quick selectable goti chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.gotiyanFor(state.activePlayerId).forEach { goti ->
                val eligible = goti.gotiId in eligibleIds && isHumanTurn && !uiState.isAnimating
                val selected = goti.gotiId == uiState.selectedGotiId
                val statusTag = when (goti.status) {
                    GotiStatus.HOME -> "H"
                    GotiStatus.KACHI -> "K"
                    GotiStatus.PAKKI -> "P★"
                    GotiStatus.FINISHED -> "✓"
                }
                FilterChip(
                    selected = selected,
                    onClick = { onGotiSelected(goti.gotiId) },
                    enabled = eligible,
                    label = { Text("G${goti.slotIndex + 1} ($statusTag)", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = state.activePlayer.playerColor.composePrimary(),
                        selectedLabelColor = Color.White,
                    ),
                )
            }
        }

        val gotiId = uiState.selectedGotiId
        if (gotiId != null) {
            val sources = PointDistributor.availableSourcesForGoti(uiState.legalMoves, gotiId)
            if (sources.size > 1) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    sources.forEach { src ->
                        FilterChip(
                            selected = uiState.selectedPointSource == src,
                            onClick = { onSelectPointSource(src) },
                            label = {
                                Text(
                                    if (src == PointSource.ORDINARY) "${strings.ordinaryPoolLabel} (${state.remainingPoints})"
                                    else "${strings.bonusPoolLabel} (${state.captureBonusPoints})",
                                    fontSize = 12.sp,
                                )
                            },
                        )
                    }
                }
            }

            val routes = PointDistributor.availableRoutesForGoti(uiState.legalMoves, gotiId, uiState.selectedPointSource)
            if (routes.size > 1) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    routes.forEach { rt ->
                        val label = when (rt) {
                            MoveRouteChoice.ENTER_FROM_HOME -> strings.enterFromHome
                            MoveRouteChoice.OUTER_LOOP -> strings.outerRoute
                            MoveRouteChoice.INNER_ROUTE -> strings.innerRoute
                        }
                        FilterChip(
                            selected = uiState.selectedRouteChoice == rt,
                            onClick = { onSelectRouteChoice(rt) },
                            label = { Text(label, fontSize = 12.sp) },
                        )
                    }
                }
            }

            val activeRoute = uiState.selectedRouteChoice
            if (activeRoute != null) {
                val stepOpts = PointDistributor.stepOptions(uiState.legalMoves, gotiId, uiState.selectedPointSource, activeRoute)
                Spacer(Modifier.height(6.dp))
                Text("${strings.selectStepsLabel}:", style = MaterialTheme.typography.bodyMedium, color = ChhariColors.BrightGold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    stepOpts.forEach { opt ->
                        val tag = buildString {
                            append(opt.steps)
                            if (opt.willCaptureGotiIds.isNotEmpty()) append(" ⚔")
                            if (opt.willBecomePakki) append(" ★")
                            if (opt.willFinish) append(" ✓")
                        }
                        FilterChip(
                            selected = uiState.selectedSteps == opt.steps,
                            onClick = { onSelectSteps(opt.steps) },
                            label = { Text(tag, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChhariColors.BrassGold,
                                selectedLabelColor = ChhariColors.DeepWalnut,
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            GoldPrimaryButton(
                text = strings.moveAction + (uiState.previewMove?.let { " (${it.steps})" } ?: ""),
                onClick = onConfirmMove,
                enabled = isHumanTurn && !uiState.isAnimating && uiState.previewMove != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun MatchResultScreen(
    state: GameState,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit,
) {
    val strings = LocalStrings.current
    val winnerText = when {
        state.winnerTeamId == "team_a" -> strings.teamA
        state.winnerTeamId == "team_b" -> strings.teamB
        else -> state.players.firstOrNull { it.playerId == state.winnerId }?.playerName ?: strings.winnerLabel
    }
    val durationSec = (state.matchDurationMillis / 1000L).coerceAtLeast(1L)
    val mins = durationSec / 60L
    val secs = durationSec % 60L

    WoodBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = ChhariColors.BrightGold,
                modifier = Modifier.size(86.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(strings.victoryTitle, style = MaterialTheme.typography.displaySmall, color = ChhariColors.BrightGold)
            Spacer(Modifier.height(8.dp))
            Text(winnerText, style = MaterialTheme.typography.headlineMedium, color = ChhariColors.TextLight, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))

            BrassCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.matchDuration, color = ChhariColors.TextMuted)
                    Text("${mins}m ${secs}s", color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.capturesLabel, color = ChhariColors.TextMuted)
                    Text("${state.totalCapturesInMatch}", color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                state.players.forEach { p ->
                    val ps = state.playerStates[p.playerId]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ColorDot(p.playerColor, 14)
                        Spacer(Modifier.width(8.dp))
                        Text(p.playerName, color = ChhariColors.TextLight, modifier = Modifier.weight(1f))
                        Text(
                            "${strings.finishedLabel}: ${state.finishedCount(p.playerId)}/4  •  ⚔${ps?.capturesMade ?: 0}",
                            color = ChhariColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            GoldPrimaryButton(strings.playAgain, onClick = onPlayAgain, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            WoodSecondaryButton(strings.mainMenu, onClick = onMainMenu, modifier = Modifier.fillMaxWidth())
        }
    }
}
