package com.chhari.game.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chhari.game.game_rules.CaptureBonusMode
import com.chhari.game.game_rules.GameMode
import com.chhari.game.game_rules.KuttMode
import com.chhari.game.localization.AppLanguage
import com.chhari.game.players.AiDifficulty
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import com.chhari.game.players.PlayerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "chhari_settings")

@Serializable
data class AppSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val soundEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val musicEnabled: Boolean = false,
    val musicVolume: Float = 0.30f,
    val animationsEnabled: Boolean = true,
    val quickThrowMode: Boolean = false,
    val defaultKuttMode: KuttMode = KuttMode.KUTT_REQUIRED,
    val defaultCaptureBonusMode: CaptureBonusMode = CaptureBonusMode.SAME_GOTI_ONLY,
)

@Serializable
data class MatchConfig(
    val gameMode: GameMode = GameMode.INDIVIDUAL_4P,
    val kuttMode: KuttMode = KuttMode.KUTT_REQUIRED,
    val captureBonusMode: CaptureBonusMode = CaptureBonusMode.SAME_GOTI_ONLY,
    val quickThrowMode: Boolean = false,
    val animationsEnabled: Boolean = true,
    val players: List<Player> = listOf(
        Player(PlayerColor.YELLOW.playerId, "Yellow", PlayerColor.YELLOW, null, PlayerType.HUMAN, AiDifficulty.MEDIUM),
        Player(PlayerColor.BLUE.playerId, "Blue", PlayerColor.BLUE, null, PlayerType.AI, AiDifficulty.MEDIUM),
        Player(PlayerColor.GREEN.playerId, "Green", PlayerColor.GREEN, null, PlayerType.AI, AiDifficulty.MEDIUM),
        Player(PlayerColor.RED.playerId, "Red", PlayerColor.RED, null, PlayerType.AI, AiDifficulty.MEDIUM),
    ),
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val QUICK_THROW_MODE = booleanPreferencesKey("quick_throw_mode")
        val DEFAULT_KUTT_MODE = stringPreferencesKey("default_kutt_mode")
        val DEFAULT_CAPTURE_BONUS_MODE = stringPreferencesKey("default_capture_bonus_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE]?.let { code ->
                AppLanguage.entries.firstOrNull { it.code == code }
            } ?: AppLanguage.ENGLISH,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.85f,
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: false,
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.30f,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            quickThrowMode = prefs[Keys.QUICK_THROW_MODE] ?: false,
            defaultKuttMode = prefs[Keys.DEFAULT_KUTT_MODE]?.let {
                runCatching { KuttMode.valueOf(it) }.getOrNull()
            } ?: KuttMode.KUTT_REQUIRED,
            defaultCaptureBonusMode = prefs[Keys.DEFAULT_CAPTURE_BONUS_MODE]?.let {
                runCatching { CaptureBonusMode.valueOf(it) }.getOrNull()
            } ?: CaptureBonusMode.SAME_GOTI_ONLY,
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                language = prefs[Keys.LANGUAGE]?.let { c -> AppLanguage.entries.firstOrNull { it.code == c } } ?: AppLanguage.ENGLISH,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.85f,
                musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: false,
                musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.30f,
                animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
                quickThrowMode = prefs[Keys.QUICK_THROW_MODE] ?: false,
                defaultKuttMode = prefs[Keys.DEFAULT_KUTT_MODE]?.let { runCatching { KuttMode.valueOf(it) }.getOrNull() } ?: KuttMode.KUTT_REQUIRED,
                defaultCaptureBonusMode = prefs[Keys.DEFAULT_CAPTURE_BONUS_MODE]?.let { runCatching { CaptureBonusMode.valueOf(it) }.getOrNull() } ?: CaptureBonusMode.SAME_GOTI_ONLY,
            )
            val updated = transform(current)
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.SFX_VOLUME] = updated.sfxVolume
            prefs[Keys.MUSIC_ENABLED] = updated.musicEnabled
            prefs[Keys.MUSIC_VOLUME] = updated.musicVolume
            prefs[Keys.ANIMATIONS_ENABLED] = updated.animationsEnabled
            prefs[Keys.QUICK_THROW_MODE] = updated.quickThrowMode
            prefs[Keys.DEFAULT_KUTT_MODE] = updated.defaultKuttMode.name
            prefs[Keys.DEFAULT_CAPTURE_BONUS_MODE] = updated.defaultCaptureBonusMode.name
        }
    }
}
