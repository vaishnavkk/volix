package com.edgelottie.volume

import android.app.Application
import com.edgelottie.volume.data.LottieFileManager
import com.edgelottie.volume.data.SettingsRepository

class EdgeLottieApp : Application() {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }

    val lottieFileManager: LottieFileManager by lazy {
        LottieFileManager(this)
    }
}
