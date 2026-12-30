package com.vaishnavkk.volix.ui

import android.app.Application
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vaishnavkk.volix.VolixApp
import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.OverlayForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: OverlaySettings = OverlaySettings(),
    val isServiceRunning: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val feedbackMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VolixApp
    private val settingsRepository = app.settingsRepository

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        refreshPermissions()

        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }

        viewModelScope.launch {
            OverlayForegroundService.isRunning.collect { running ->
                _uiState.update { it.copy(isServiceRunning = running) }
            }
        }
    }

    fun refreshPermissions() {
        val overlayGranted = Settings.canDrawOverlays(app)
        val notificationGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                app,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        _uiState.update {
            it.copy(
                hasOverlayPermission = overlayGranted,
                hasNotificationPermission = notificationGranted
            )
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        if (enabled && !Settings.canDrawOverlays(app)) {
            _uiState.update {
                it.copy(feedbackMessage = "Allow 'Display over other apps' first.")
            }
            return
        }
        viewModelScope.launch {
            settingsRepository.setServiceEnabled(enabled)
            if (enabled) {
                OverlayForegroundService.start(app)
            } else {
                OverlayForegroundService.stop(app)
            }
        }
    }

    fun setVolumeStyle(style: VolumeStyle) {
        viewModelScope.launch { settingsRepository.setVolumeStyle(style) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setShowBuddy(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowBuddy(enabled) }
    }

    fun setEdgeSide(edgeSide: EdgeSide) {
        viewModelScope.launch { settingsRepository.setEdgeSide(edgeSide) }
    }

    fun setSwipePosition(position: SwipePosition) {
        viewModelScope.launch { settingsRepository.setSwipePosition(position) }
    }

    fun setHandleThickness(thickness: HandleThickness) {
        viewModelScope.launch { settingsRepository.setHandleThickness(thickness) }
    }

    fun setHandleOpacity(opacity: Float) {
        viewModelScope.launch { settingsRepository.setHandleOpacity(opacity) }
    }

    fun setHandleColorArgb(argb: Long) {
        viewModelScope.launch { settingsRepository.setHandleColorArgb(argb) }
    }

    fun setSensitivity(sensitivity: Float) {
        viewModelScope.launch { settingsRepository.setSensitivity(sensitivity) }
    }

    fun setAutoDetectStream(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoDetectStream(enabled) }
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoStartOnBoot(enabled) }
    }

    fun setAutoHideDelay(delay: AutoHideDelay) {
        viewModelScope.launch { settingsRepository.setAutoHideDelay(delay) }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
