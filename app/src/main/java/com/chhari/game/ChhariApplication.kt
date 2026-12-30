package com.chhari.game

import android.app.Application
import com.chhari.game.audio.SoundManager
import com.chhari.game.database.ChhariDatabase
import com.chhari.game.settings.SettingsRepository

class ChhariApplication : Application() {
    val database: ChhariDatabase by lazy { ChhariDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val soundManager: SoundManager by lazy { SoundManager(this) }

    override fun onTerminate() {
        soundManager.release()
        super.onTerminate()
    }
}
