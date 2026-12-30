package com.chhari.game.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chhari.game.database.MatchHistoryEntity
import com.chhari.game.localization.AppLanguage
import com.chhari.game.localization.LocalStrings
import com.chhari.game.settings.AppSettings
import com.chhari.game.ui.BrassCard
import com.chhari.game.ui.ChhariColors
import com.chhari.game.ui.WoodBackground
import com.chhari.game.ui.WoodSecondaryButton
import com.chhari.game.ui.WoodTopBar

@Composable
fun RulesScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.gameRules, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                strings.rulesSections.forEach { (title, body) ->
                    BrassCard {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = ChhariColors.BrightGold)
                        Spacer(Modifier.height(6.dp))
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = ChhariColors.TextLight)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<MatchHistoryEntity>,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.historyStats, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (history.isEmpty()) {
                    BrassCard {
                        Text(strings.noMatchesYet, color = ChhariColors.TextMuted)
                    }
                } else {
                    history.forEach { item ->
                        val sec = (item.durationMillis / 1000L).coerceAtLeast(1L)
                        BrassCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.winnerLabel, color = ChhariColors.BrightGold, fontWeight = FontWeight.Bold)
                                Text("${sec / 60}m ${sec % 60}s", color = ChhariColors.TextMuted)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${item.gameMode} • ${item.kuttMode} • ⚔${item.totalCaptures}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChhariColors.TextLight,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    WoodSecondaryButton(
                        text = strings.clearHistory,
                        onClick = onClearHistory,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageScreen(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.language, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    BrassCard(
                        borderColor = if (selected == lang) ChhariColors.BrightGold else ChhariColors.BrassGold.copy(alpha = 0.35f),
                        onClick = { onSelect(lang) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = selected == lang,
                                onClick = { onSelect(lang) },
                                colors = RadioButtonDefaults.colors(selectedColor = ChhariColors.BrightGold),
                            )
                            Column {
                                Text(lang.nativeName, style = MaterialTheme.typography.titleMedium, color = ChhariColors.TextLight)
                                Text(
                                    "${lang.englishName} (${if (lang.isRtl) "RTL" else "LTR"})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ChhariColors.TextMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onToggleSound: (Boolean) -> Unit,
    onSfxVolume: (Float) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onMusicVolume: (Float) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleQuickThrow: (Boolean) -> Unit,
    onOpenLanguage: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.settings, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrassCard {
                    ToggleRow(strings.allSound, settings.soundEnabled, onToggleSound)
                    Spacer(Modifier.height(6.dp))
                    Text("${strings.soundEffects}: ${(settings.sfxVolume * 100).toInt()}%", color = ChhariColors.TextMuted)
                    Slider(
                        value = settings.sfxVolume,
                        onValueChange = onSfxVolume,
                        colors = SliderDefaults.colors(thumbColor = ChhariColors.BrightGold, activeTrackColor = ChhariColors.BrassGold),
                    )
                    ToggleRow(strings.backgroundMusic, settings.musicEnabled, onToggleMusic)
                    Text("${strings.backgroundMusic}: ${(settings.musicVolume * 100).toInt()}%", color = ChhariColors.TextMuted)
                    Slider(
                        value = settings.musicVolume,
                        onValueChange = onMusicVolume,
                        colors = SliderDefaults.colors(thumbColor = ChhariColors.BrightGold, activeTrackColor = ChhariColors.BrassGold),
                    )
                }
                BrassCard {
                    ToggleRow(strings.animations, settings.animationsEnabled, onToggleAnimations)
                    ToggleRow(strings.quickThrowMode, settings.quickThrowMode, onToggleQuickThrow)
                }
                WoodSecondaryButton(
                    text = "${strings.language}: ${settings.language.nativeName}",
                    onClick = onOpenLanguage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val strings = LocalStrings.current
    WoodBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            WoodTopBar(title = strings.about, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrassCard {
                    Text(strings.appTitle, style = MaterialTheme.typography.headlineMedium, color = ChhariColors.BrightGold)
                    Spacer(Modifier.height(4.dp))
                    Text(strings.appSubtitle, color = ChhariColors.TextMuted)
                    Spacer(Modifier.height(10.dp))
                    Text(strings.aboutText, style = MaterialTheme.typography.bodyLarge, color = ChhariColors.TextLight)
                    Spacer(Modifier.height(12.dp))
                    Text("Version 1.0.0 • Offline Edition", color = ChhariColors.BrassGold, fontWeight = FontWeight.SemiBold)
                }
                BrassCard {
                    Text("Board Route Configuration", style = MaterialTheme.typography.titleMedium, color = ChhariColors.BrightGold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "All outer route coordinates, X-marked safe squares, direction arrows, inner routes, and home positions are editable in BoardRouteConfig.kt.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChhariColors.TextMuted,
                    )
                }
            }
        }
    }
}
