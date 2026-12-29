package com.vaishnavkk.volix

import android.app.Application
import com.vaishnavkk.volix.data.LottieFileManager
import com.vaishnavkk.volix.data.LottieWebSearchRepository
import com.vaishnavkk.volix.data.SettingsRepository

class VolixApp : Application() {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val lottieFileManager: LottieFileManager by lazy {
        LottieFileManager(this)
    }

    val lottieWebSearchRepository: LottieWebSearchRepository by lazy {
        LottieWebSearchRepository(lottieFileManager)
    }
}
