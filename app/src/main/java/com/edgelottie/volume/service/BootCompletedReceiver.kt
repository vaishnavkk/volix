package com.edgelottie.volume.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.edgelottie.volume.EdgeLottieApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts [OverlayForegroundService] after device reboot if the user enabled
 * both Auto-Start on Boot and the main service toggle, and still holds overlay permission.
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val repo = (appContext as EdgeLottieApp).settingsRepository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = repo.settingsFlow.first()
                if (settings.autoStartOnBoot &&
                    settings.serviceEnabled &&
                    Settings.canDrawOverlays(appContext)
                ) {
                    runCatching { OverlayForegroundService.start(appContext) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
