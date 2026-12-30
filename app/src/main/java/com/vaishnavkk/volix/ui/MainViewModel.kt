package com.vaishnavkk.volix.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vaishnavkk.volix.VolixApp
import com.vaishnavkk.volix.data.WebLottieResult
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.OverlayForegroundService
import com.vaishnavkk.volix.ui.components.DIRECT_URL_ID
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
    val isImporting: Boolean = false,
    val showWebSearch: Boolean = false,
    val webSearchQuery: String = "volume",
    val webSearchResults: List<WebLottieResult> = emptyList(),
    val isWebSearching: Boolean = false,
    val webDownloadingId: String? = null,
    val webSearchError: String? = null,
    val feedbackMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VolixApp
    private val settingsRepository = app.settingsRepository
    private val lottieFileManager = app.lottieFileManager
    private val webSearchRepository = app.lottieWebSearchRepository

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
                it.copy(feedbackMessage = "Grant 'Display over other apps' permission first.")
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

    fun setHudMode(mode: HudMode) {
        viewModelScope.launch { settingsRepository.setHudMode(mode) }
    }

    fun setHandleThickness(thickness: HandleThickness) {
        viewModelScope.launch { settingsRepository.setHandleThickness(thickness) }
    }

    fun setShowSpiritBuddy(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowSpiritBuddy(enabled) }
    }

    fun setEdgeSide(edgeSide: EdgeSide) {
        viewModelScope.launch { settingsRepository.setEdgeSide(edgeSide) }
    }

    fun setSwipePosition(position: SwipePosition) {
        viewModelScope.launch { settingsRepository.setSwipePosition(position) }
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

    fun selectPreset(presetId: String) {
        viewModelScope.launch { settingsRepository.setSelectedPresetId(presetId) }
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

    fun importLottieFile(uri: Uri) {
        if (_uiState.value.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = lottieFileManager.importFromUri(uri)
            result.fold(
                onSuccess = { preset ->
                    settingsRepository.addCustomPreset(preset)
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            feedbackMessage = "Imported \"${preset.name}\""
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isImporting = false,
                            feedbackMessage = error.localizedMessage ?: "Failed to import file."
                        )
                    }
                }
            )
        }
    }

    fun deleteCustomPreset(preset: LottiePreset) {
        viewModelScope.launch {
            settingsRepository.removeCustomPreset(preset.id)
            lottieFileManager.deleteCustomPreset(preset)
            _uiState.update {
                it.copy(feedbackMessage = "Removed \"${preset.name}\"")
            }
        }
    }

    // ---- Web search ----

    fun openWebSearch() {
        _uiState.update { it.copy(showWebSearch = true, webSearchError = null) }
        if (_uiState.value.webSearchResults.isEmpty()) {
            performWebSearch()
        }
    }

    fun closeWebSearch() {
        _uiState.update { it.copy(showWebSearch = false, webSearchError = null) }
    }

    fun setWebSearchQuery(query: String) {
        _uiState.update { it.copy(webSearchQuery = query) }
    }

    fun performWebSearch() {
        val query = _uiState.value.webSearchQuery.trim()
        if (query.isEmpty() || _uiState.value.isWebSearching) return
        viewModelScope.launch {
            _uiState.update { it.copy(isWebSearching = true, webSearchError = null) }
            val result = webSearchRepository.searchAnimations(query)
            result.fold(
                onSuccess = { items ->
                    _uiState.update {
                        it.copy(
                            isWebSearching = false,
                            webSearchResults = items,
                            webSearchError = if (items.isEmpty()) "No animations found for \"$query\"." else null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isWebSearching = false,
                            webSearchResults = emptyList(),
                            webSearchError = error.localizedMessage ?: "Unable to search animations."
                        )
                    }
                }
            )
        }
    }

    fun downloadWebResult(result: WebLottieResult) {
        if (_uiState.value.webDownloadingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(webDownloadingId = result.id, webSearchError = null) }
            val download = webSearchRepository.downloadAndCache(result)
            download.fold(
                onSuccess = { preset ->
                    settingsRepository.addCustomPreset(preset)
                    _uiState.update {
                        it.copy(
                            webDownloadingId = null,
                            showWebSearch = false,
                            feedbackMessage = "Added \"${preset.name}\""
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            webDownloadingId = null,
                            webSearchError = error.localizedMessage ?: "Download failed."
                        )
                    }
                }
            )
        }
    }

    fun importDirectWebUrl(url: String) {
        if (_uiState.value.webDownloadingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(webDownloadingId = DIRECT_URL_ID, webSearchError = null) }
            val download = webSearchRepository.importDirectUrl(url)
            download.fold(
                onSuccess = { preset ->
                    settingsRepository.addCustomPreset(preset)
                    _uiState.update {
                        it.copy(
                            webDownloadingId = null,
                            showWebSearch = false,
                            feedbackMessage = "Added \"${preset.name}\""
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            webDownloadingId = null,
                            webSearchError = error.localizedMessage ?: "Invalid animation URL."
                        )
                    }
                }
            )
        }
    }

    fun clearFeedbackMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
