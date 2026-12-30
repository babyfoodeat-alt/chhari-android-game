package com.chhari.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.chhari.game.R

enum class SoundEffect(val resId: Int) {
    STICK_ARRANGE(R.raw.stick_arrange),
    STICK_THROW(R.raw.stick_throw),
    STICK_LAND(R.raw.stick_land),
    GOTI_MOVE(R.raw.goti_move),
    CAPTURE(R.raw.capture),
    PAKKI(R.raw.pakki),
    LOCK_OPEN(R.raw.lock_open),
    LOCK_CLOSE(R.raw.lock_close),
    WIN(R.raw.win),
    BUTTON_CLICK(R.raw.button_click),
}

/**
 * Offline Android audio playback manager with independent SFX and optional
 * ambient background music volume controls.
 */
class SoundManager(private val context: Context) {

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<SoundEffect, Int>()
    private var bgPlayer: MediaPlayer? = null

    var soundEnabled: Boolean = true
    var sfxVolume: Float = 0.85f
    var musicEnabled: Boolean = false
        set(value) {
            field = value
            updateMusicPlayback()
        }
    var musicVolume: Float = 0.30f
        set(value) {
            field = value.coerceIn(0f, 1f)
            bgPlayer?.setVolume(field, field)
        }

    init {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build().also { pool ->
                    SoundEffect.entries.forEach { effect ->
                        soundIds[effect] = pool.load(context, effect.resId, 1)
                    }
                }
        } catch (_: Throwable) {
            // Gracefully stay silent on headless or restricted audio environments
        }
    }

    fun play(effect: SoundEffect) {
        if (!soundEnabled || sfxVolume <= 0.01f) return
        val id = soundIds[effect] ?: return
        try {
            soundPool?.play(id, sfxVolume, sfxVolume, 1, 0, 1.0f)
        } catch (_: Throwable) {
        }
    }

    fun updateSettings(
        soundEnabled: Boolean,
        sfxVolume: Float,
        musicEnabled: Boolean,
        musicVolume: Float,
    ) {
        this.soundEnabled = soundEnabled
        this.sfxVolume = sfxVolume.coerceIn(0f, 1f)
        this.musicVolume = musicVolume.coerceIn(0f, 1f)
        this.musicEnabled = musicEnabled
    }

    private fun updateMusicPlayback() {
        try {
            if (soundEnabled && musicEnabled && musicVolume > 0.01f) {
                if (bgPlayer == null) {
                    bgPlayer = MediaPlayer.create(context, R.raw.bg_ambient)?.apply {
                        isLooping = true
                        setVolume(musicVolume, musicVolume)
                    }
                }
                bgPlayer?.setVolume(musicVolume, musicVolume)
                if (bgPlayer?.isPlaying == false) {
                    bgPlayer?.start()
                }
            } else {
                bgPlayer?.takeIf { it.isPlaying }?.pause()
            }
        } catch (_: Throwable) {
        }
    }

    fun pause() {
        try {
            bgPlayer?.takeIf { it.isPlaying }?.pause()
        } catch (_: Throwable) {
        }
    }

    fun resume() {
        updateMusicPlayback()
    }

    fun release() {
        try {
            bgPlayer?.stop()
            bgPlayer?.release()
            bgPlayer = null
            soundPool?.release()
            soundPool = null
        } catch (_: Throwable) {
        }
    }
}
