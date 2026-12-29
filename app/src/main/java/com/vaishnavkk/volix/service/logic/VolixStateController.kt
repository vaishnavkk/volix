package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Single source of truth driving both the edge handle and the floating volume HUD.
 */
data class VolixUiState(
    val volumeFraction: Float = 0.5f,
    val activeStream: AudioStreamType = AudioStreamType.MUSIC,
    val isDragging: Boolean = false,
    val isVisible: Boolean = false,
    val hudMode: HudMode = HudMode.STANDARD,
    val edgeSide: EdgeSide = EdgeSide.RIGHT,
    val rotation: DisplayRotation = DisplayRotation.ROTATION_0
)

/**
 * Pure Kotlin state holder managing [VolixUiState] and decoupling active touch drags
 * from incoming system AudioManager volume broadcasts.
 */
class VolixStateController(
    private val broadcastDebounceMs: Long = DEFAULT_BROADCAST_DEBOUNCE_MS,
    private val initialState: VolixUiState = VolixUiState()
) {
    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<VolixUiState> = _state.asStateFlow()

    private var lastDragEndTimeMs: Long = Long.MIN_VALUE / 2

    fun onDragStart(volumeFraction: Float, activeStream: AudioStreamType) {
        val clamped = sanitizeFraction(volumeFraction)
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
        val clamped = sanitizeFraction(volumeFraction)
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
        val clamped = sanitizeFraction(volumeFraction)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                activeStream = activeStream
            )
        }
        return true
    }

    fun onShowPreview(volumeFraction: Float, activeStream: AudioStreamType) {
        val clamped = sanitizeFraction(volumeFraction)
        _state.update {
            it.copy(
                volumeFraction = clamped,
                activeStream = activeStream,
                isVisible = true
            )
        }
    }

    private fun sanitizeFraction(value: Float): Float =
        if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

    fun onHide() {
        _state.update { current ->
            if (current.isDragging) current else current.copy(isVisible = false)
        }
    }

    fun onConfigUpdated(hudMode: HudMode, edgeSide: EdgeSide, rotation: DisplayRotation) {
        _state.update {
            it.copy(
                hudMode = hudMode,
                edgeSide = edgeSide,
                rotation = rotation
            )
        }
    }

    companion object {
        const val DEFAULT_BROADCAST_DEBOUNCE_MS = 150L
    }
}
