package com.vaishnavkk.volix

import android.app.Application
import com.vaishnavkk.volix.data.SettingsRepository

class VolixApp : Application() {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(this)
    }
}
