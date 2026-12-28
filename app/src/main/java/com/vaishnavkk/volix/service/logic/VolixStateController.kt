package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.HudPosition
import com.vaishnavkk.volix.data.model.OverlaySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Single source of truth driving both the edge handle feedback and the floating volume HUD.
 */
data class VolixUiState(
    val volumeFraction: Float = 0.5f,
    val activeStream: AudioStreamType = AudioStreamType.MUSIC,
    val isDragging: Boolean = false,
    val isVisible: Boolean = false,
    val hudScale: Float = OverlaySettings.DEFAULT_HUD_SCALE,
    val position: HudPosition = HudPosition.NEAR_EDGE
)

/**
 * Pure Kotlin state holder managing [VolixUiState] and decoupling active touch drags
 * from incoming system AudioManager volume broadcasts.
 *
 * While [VolixUiState.isDragging] is true—and for [broadcastDebounceMs] after release—
 * incoming system volume broadcasts are ignored so the HUD fill bar and percentage pill
 * always track the user's finger synchronously without snapping or lagging.
 */
class VolixStateController(
    private val broadcastDebounceMs: Long = DEFAULT_BROADCAST_DEBOUNCE_MS,
    private val initialState: VolixUiState = VolixUiState()
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<VolixUiState> = _state.asStateFlow()

    private var lastDragEndTimeMs: Long = Long.MIN_VALUE / 2

    fun onDragStart(volumeFraction: Float, activeStream: AudioStreamType) {
        val clamped = volumeFraction.coerceIn(0f, 1f)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                activeStream = activeStream,
                isDragging = true,
                isVisible = true
            )
        }
    }

    fun onDragScrub(volumeFraction: Float) {
        val clamped = volumeFraction.coerceIn(0f, 1f)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                isDragging = true,
                isVisible = true
            )
        }
    }

    fun onDragEnd(nowMs: Long) {
        lastDragEndTimeMs = nowMs
        _state.update { it.copy(isDragging = false) }
    }

    /**
     * Handles an incoming AudioManager volume change broadcast.
     *
     * @return true if the broadcast updated [state], false if ignored during an active
     * drag or inside the post-release debounce window.
     */
    fun onSystemVolumeChanged(
        volumeFraction: Float,
        activeStream: AudioStreamType,
        nowMs: Long
    ): Boolean {
        val current = _state.value
        val withinDebounce = (nowMs - lastDragEndTimeMs) < broadcastDebounceMs
        if (current.isDragging || withinDebounce) {
            return false
        }
        val clamped = volumeFraction.coerceIn(0f, 1f)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                activeStream = activeStream
            )
        }
        return true
    }

    fun onShowPreview(volumeFraction: Float, activeStream: AudioStreamType) {
        val clamped = volumeFraction.coerceIn(0f, 1f)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                activeStream = activeStream,
                isVisible = true
            )
        }
    }

    fun onHide() {
        _state.update { current ->
            if (current.isDragging) current else current.copy(isVisible = false)
        }
    }

    fun onConfigUpdated(hudScale: Float, position: HudPosition) {
        val clampedScale = hudScale.coerceIn(
            OverlaySettings.MIN_HUD_SCALE,
            OverlaySettings.MAX_HUD_SCALE
        )
        _state.update {
            it.copy(
                hudScale = clampedScale,
                position = position
            )
        }
    }

    companion object {
        const val DEFAULT_BROADCAST_DEBOUNCE_MS = 150L
    }
}
