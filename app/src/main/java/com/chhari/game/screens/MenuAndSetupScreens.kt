package com.chhari.game.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chhari.game.AppScreen
import com.chhari.game.GameUiState
import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.localization.LocalStrings
import com.chhari.game.players.AiDifficulty
import com.chhari.game.players.HomeSide
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import com.chhari.game.players.PlayerType
import com.chhari.game.ui.BrassCard
import com.chhari.game.ui.ChhariColors
import com.chhari.game.ui.GoldPrimaryButton
import com.chhari.game.ui.WoodBackground
import com.chhari.game.ui.WoodSecondaryButton
import com.chhari.game.ui.WoodTopBar
import com.chhari.game.ui.composePrimary
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val strings = LocalStrings.current
    val scale = remember { Animatable(0.75f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(650))
        scale.animateTo(1f, animationSpec = tween(650, easing = FastOutSlowInEasing))
        delay(850L)
        onFinished()
    }

    WoodBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp)
                .alpha(alpha.value)
                .scale(scale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ChhariEmblem(modifier = Modifier.size(136.dp))
            Spacer(Modifier.height(22.dp))
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 42.sp),
                color = ChhariColors.BrightGold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.titleMedium,
                color = ChhariColors.TextMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChhariEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        drawRoundRect(
            color = Color(0xFF5D3418),
            topLeft = Offset.Zero,
            size = Size(s, s),
            cornerRadius = CornerRadius(s * 0.22f),
        )
        drawRoundRect(
            color = ChhariColors.BrassGold,
            topLeft = Offset(s * 0.06f, s * 0.06f),
            size = Size(s * 0.88f, s * 0.88f),
            cornerRadius = CornerRadius(s * 0.18f),
            style = Stroke(width = s * 0.04f),
        )
        // Four crossed/parallel Chhari sticks inside emblem
        val stickColors = listOf(ChhariColors.StickWhite, ChhariColors.StickWood, ChhariColors.StickWhite, ChhariColors.StickWood)
        stickColors.forEachIndexed { idx, col ->
            val x = s * (0.24f + idx * 0.15f)
            drawRoundRect(
                color = col,
                topLeft = Offset(x, s * 0.24f),
                size = Size(s * 0.09f, s * 0.52f),
                cornerRadius = CornerRadius(s * 0.045f),
            )
        }
        // Four player color gems at cardinals
        drawCircle(PlayerColor.YELLOW.composePrimary(), s * 0.065f, Offset(s * 0.5f, s * 0.15f))
        drawCircle(PlayerColor.BLUE.composePrimary(), s * 0.065f, Offset(s * 0.15f, s * 0.5f))
        drawCircle(PlayerColor.GREEN.composePrimary(), s * 0.065f, Offset(s * 0.85f, s * 0.5f))
        drawCircle(PlayerColor.RED.composePrimary(), s * 0.065f, Offset(s * 0.5f, s * 0.85f))
    }
}

@Composable
fun MainMenuScreen(
    hasSavedMatch: Boolean,
    onResumeMatch: () -> Unit,
    onPlayGame: () -> Unit,
    onPlayWithComputer: () -> Unit,
    onLocalMultiplayer: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            ChhariEmblem(modifier = Modifier.size(92.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.displaySmall,
                color = ChhariColors.BrightGold,
            )
            Text(
                text = strings.appSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = ChhariColors.TextMuted,
            )
            Spacer(Modifier.height(22.dp))

            if (hasSavedMatch) {
                GoldPrimaryButton(
                    text = strings.resumeMatch,
                    icon = Icons.Default.Restore,
                    onClick = onResumeMatch,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
            }

            GoldPrimaryButton(
                text = strings.playGame,
                icon = Icons.Default.PlayArrow,
                onClick = onPlayGame,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            WoodSecondaryButton(
                text = strings.playWithComputer,
                icon = Icons.Default.SmartToy,
                onClick = onPlayWithComputer,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            WoodSecondaryButton(
                text = strings.localMultiplayer,
                icon = Icons.Default.Groups,
                onClick = onLocalMultiplayer,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(18.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WoodSecondaryButton(
                    text = strings.howToPlay,
                    icon = Icons.Default.MenuBook,
                    onClick = { onNavigate(AppScreen.RULES) },
                    modifier = Modifier.weight(1f),
                )
                WoodSecondaryButton(
                    text = strings.historyStats,
                    icon = Icons.Default.History,
                    onClick = { onNavigate(AppScreen.HISTORY) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WoodSecondaryButton(
                    text = strings.language,
                    icon = Icons.Default.Language,
                    onClick = { onNavigate(AppScreen.LANGUAGE) },
                    modifier = Modifier.weight(1f),
                )
                WoodSecondaryButton(
                    text = strings.settings,
                    icon = Icons.Default.Settings,
                    onClick = { onNavigate(AppScreen.SETTINGS) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            WoodSecondaryButton(
                text = strings.about,
                icon = Icons.Default.Info,
                onClick = { onNavigate(AppScreen.ABOUT) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun GameModeScreen(
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.selectGameMode, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ModeOptionCard(
                    title = strings.individual4P,
                    description = strings.individual4PDesc,
                    selected = selectedMode == GameMode.INDIVIDUAL_4P,
                    icon = Icons.Default.Person,
                    onClick = { onSelectMode(GameMode.INDIVIDUAL_4P) },
                )
                ModeOptionCard(
                    title = strings.team2v2,
                    description = strings.team2v2Desc,
                    selected = selectedMode == GameMode.TEAM_2V2,
                    icon = Icons.Default.Groups,
                    onClick = { onSelectMode(GameMode.TEAM_2V2) },
                )
                if (selectedMode == GameMode.TEAM_2V2) {
                    BrassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorDot(PlayerColor.YELLOW); ColorDot(PlayerColor.RED)
                            Text(strings.teamA, color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorDot(PlayerColor.BLUE); ColorDot(PlayerColor.GREEN)
                            Text(strings.teamB, color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Box(modifier = Modifier.padding(18.dp)) {
                GoldPrimaryButton(
                    text = strings.next,
                    onClick = onNext,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    BrassCard(
        borderColor = if (selected) ChhariColors.BrightGold else ChhariColors.BrassGold.copy(alpha = 0.35f),
        backgroundColor = if (selected) ChhariColors.WarmWood.copy(alpha = 0.55f) else ChhariColors.PanelSurface,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = ChhariColors.BrightGold),
            )
            Icon(icon, contentDescription = null, tint = ChhariColors.BrightGold, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = ChhariColors.TextLight)
                Spacer(Modifier.height(4.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = ChhariColors.TextMuted)
            }
        }
    }
}

@Composable
fun MatchSettingsScreen(
    uiState: GameUiState,
    onSelectKuttMode: (KuttMode) -> Unit,
    onSelectCaptureBonusMode: (CaptureBonusMode) -> Unit,
    onToggleQuickThrow: (Boolean) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onOpenLanguage: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val strings = LocalStrings.current
    val cfg = uiState.matchConfig

    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.matchSettings, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrassCard {
                    Text(strings.kuttRule, style = MaterialTheme.typography.titleMedium, color = ChhariColors.BrightGold)
                    Spacer(Modifier.height(8.dp))
                    RadioOptionRow(
                        title = strings.kuttRequired,
                        desc = strings.kuttRequiredDesc,
                        selected = cfg.kuttMode == KuttMode.KUTT_REQUIRED,
                        onClick = { onSelectKuttMode(KuttMode.KUTT_REQUIRED) },
                    )
                    Spacer(Modifier.height(6.dp))
                    RadioOptionRow(
                        title = strings.noKuttRequired,
                        desc = strings.noKuttRequiredDesc,
                        selected = cfg.kuttMode == KuttMode.NO_KUTT_REQUIRED,
                        onClick = { onSelectKuttMode(KuttMode.NO_KUTT_REQUIRED) },
                    )
                }

                BrassCard {
                    Text(strings.captureBonusRule, style = MaterialTheme.typography.titleMedium, color = ChhariColors.BrightGold)
                    Spacer(Modifier.height(8.dp))
                    RadioOptionRow(
                        title = strings.sameGotiOnly,
                        desc = strings.sameGotiOnlyDesc,
                        selected = cfg.captureBonusMode == CaptureBonusMode.SAME_GOTI_ONLY,
                        onClick = { onSelectCaptureBonusMode(CaptureBonusMode.SAME_GOTI_ONLY) },
                    )
                    Spacer(Modifier.height(6.dp))
                    RadioOptionRow(
                        title = strings.anyGoti,
                        desc = strings.anyGotiDesc,
                        selected = cfg.captureBonusMode == CaptureBonusMode.ANY_GOTI,
                        onClick = { onSelectCaptureBonusMode(CaptureBonusMode.ANY_GOTI) },
                    )
                }

                BrassCard {
                    ToggleRow(strings.quickThrowMode, cfg.quickThrowMode, onToggleQuickThrow)
                    ToggleRow(strings.animations, cfg.animationsEnabled, onToggleAnimations)
                    ToggleRow(strings.allSound, uiState.settings.soundEnabled, onToggleSound)
                }

                WoodSecondaryButton(
                    text = "${strings.language}: ${uiState.settings.language.nativeName}",
                    icon = Icons.Default.Language,
                    onClick = onOpenLanguage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Box(modifier = Modifier.padding(18.dp)) {
                GoldPrimaryButton(text = strings.next, onClick = onNext, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RadioOptionRow(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ChhariColors.WarmWood.copy(alpha = 0.4f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = ChhariColors.BrightGold),
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = ChhariColors.TextLight, fontWeight = FontWeight.SemiBold)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = ChhariColors.TextMuted)
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ChhariColors.TextLight, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ChhariColors.DeepWalnut,
                checkedTrackColor = ChhariColors.BrightGold,
            ),
        )
    }
}

@Composable
fun PlayerSetupScreen(
    players: List<Player>,
    gameMode: GameMode,
    onUpdatePlayer: (PlayerColor, (Player) -> Player) -> Unit,
    onBack: () -> Unit,
    onStartMatch: () -> Unit,
) {
    val strings = LocalStrings.current

    fun colorName(color: PlayerColor) = when (color) {
        PlayerColor.YELLOW -> strings.yellow
        PlayerColor.BLUE -> strings.blue
        PlayerColor.GREEN -> strings.green
        PlayerColor.RED -> strings.red
    }

    fun sideName(side: HomeSide) = when (side) {
        HomeSide.TOP -> strings.top
        HomeSide.LEFT -> strings.left
        HomeSide.RIGHT -> strings.right
        HomeSide.BOTTOM -> strings.bottom
    }

    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.playerSetup, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                players.sortedBy { it.playerColor.defaultOrder }.forEach { player ->
                    val teamTag = if (gameMode == GameMode.TEAM_2V2) {
                        if (player.playerColor == PlayerColor.YELLOW || player.playerColor == PlayerColor.RED) " • Team A" else " • Team B"
                    } else ""
                    BrassCard(borderColor = player.playerColor.composePrimary().copy(alpha = 0.7f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ColorDot(player.playerColor, sizeDp = 24)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${colorName(player.playerColor)} (${sideName(player.playerColor.homeSide)})$teamTag",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChhariColors.BrightGold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = player.playerName,
                            onValueChange = { v -> onUpdatePlayer(player.playerColor) { it.copy(playerName = v.take(18)) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChhariColors.BrightGold,
                                unfocusedBorderColor = ChhariColors.BrassGold.copy(alpha = 0.4f),
                                focusedTextColor = ChhariColors.TextLight,
                                unfocusedTextColor = ChhariColors.TextLight,
                            ),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = player.playerType == PlayerType.HUMAN,
                                onClick = { onUpdatePlayer(player.playerColor) { it.copy(playerType = PlayerType.HUMAN) } },
                                label = { Text(strings.human) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChhariColors.BrassGold,
                                    selectedLabelColor = ChhariColors.DeepWalnut,
                                ),
                            )
                            FilterChip(
                                selected = player.playerType == PlayerType.AI,
                                onClick = { onUpdatePlayer(player.playerColor) { it.copy(playerType = PlayerType.AI) } },
                                label = { Text(strings.computerAi) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChhariColors.BrassGold,
                                    selectedLabelColor = ChhariColors.DeepWalnut,
                                ),
                            )
                        }
                        if (player.playerType == PlayerType.AI) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AiDifficulty.entries.forEach { diff ->
                                    val label = when (diff) {
                                        AiDifficulty.EASY -> strings.easy
                                        AiDifficulty.MEDIUM -> strings.medium
                                        AiDifficulty.HARD -> strings.hard
                                    }
                                    FilterChip(
                                        selected = player.aiDifficulty == diff,
                                        onClick = { onUpdatePlayer(player.playerColor) { it.copy(aiDifficulty = diff) } },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = player.playerColor.composePrimary(),
                                            selectedLabelColor = Color.White,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(modifier = Modifier.padding(18.dp)) {
                GoldPrimaryButton(
                    text = strings.startMatch,
                    icon = Icons.Default.PlayArrow,
                    onClick = onStartMatch,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun ColorDot(color: PlayerColor, sizeDp: Int = 14) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color.composePrimary())
            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
    )
}
