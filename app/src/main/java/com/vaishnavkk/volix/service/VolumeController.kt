package com.vaishnavkk.volix.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.service.logic.AudioMode
import com.vaishnavkk.volix.service.logic.AudioStateSnapshot
import com.vaishnavkk.volix.service.logic.AudioStreamResolver
import com.vaishnavkk.volix.service.logic.VolumeStepMapper

/**
 * Resolves the active Android AudioManager stream, applies integer volume steps silently
 * (flags = 0), and emits crisp discrete haptic ticks via [VibratorManager] (API 31+) with
 * [Vibrator] fallback (API 26–30), respecting system haptic settings and debouncing same-step calls.
 */
class VolumeController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val vibrator: Vibrator? = resolveVibrator(appContext)
    private var lastHapticStep: Int = INVALID_STEP

    fun captureSnapshot(autoDetectStream: Boolean): EdgeGestureHandler.VolumeSnapshot {
        val streamEnum = AudioStreamResolver.resolve(
            autoDetectEnabled = autoDetectStream,
            snapshot = buildAudioStateSnapshot()
        )
        val androidStream = streamEnum.toAndroidStream()
        val minStep = getMinVolume(androidStream)
        val maxStep = audioManager.getStreamMaxVolume(androidStream).coerceAtLeast(minStep + 1)
        val currentStep = audioManager.getStreamVolume(androidStream).coerceIn(minStep, maxStep)

        return EdgeGestureHandler.VolumeSnapshot(
            streamType = androidStream,
            streamEnum = streamEnum,
            streamLabel = streamEnum.label,
            currentStep = currentStep,
            minStep = minStep,
            maxStep = maxStep,
            initialProgress = VolumeStepMapper.stepToProgress(currentStep, minStep, maxStep)
        )
    }

    fun resetHapticDebounce(initialStep: Int = INVALID_STEP) {
        lastHapticStep = initialStep
    }

    fun readStreamProgress(androidStreamType: Int): Pair<AudioStreamType, Float> {
        val streamEnum = androidStreamType.toAudioStreamEnum()
        val minStep = getMinVolume(androidStreamType)
        val maxStep = audioManager.getStreamMaxVolume(androidStreamType).coerceAtLeast(minStep + 1)
        val currentStep = audioManager.getStreamVolume(androidStreamType).coerceIn(minStep, maxStep)
        return streamEnum to VolumeStepMapper.stepToProgress(currentStep, minStep, maxStep)
    }

    /**
     * Applies [targetStep] only when crossing an integer step boundary and emits one
     * debounced discrete haptic tick when both app and system haptic settings allow it.
     */
    fun applyStep(
        streamType: Int,
        lastAppliedStep: Int,
        targetStep: Int,
        minStep: Int,
        maxStep: Int,
        hapticsEnabled: Boolean,
        feedbackView: View?
    ): Boolean {
        if (targetStep == lastAppliedStep) return false

        try {
            audioManager.setStreamVolume(streamType, targetStep, 0)
        } catch (_: SecurityException) {
            return false
        }

        if (hapticsEnabled && targetStep != lastHapticStep) {
            lastHapticStep = targetStep
            applyHapticOnStep(targetStep, minStep, maxStep, feedbackView)
        }
        return true
    }

    private fun applyHapticOnStep(targetStep: Int, minStep: Int, maxStep: Int, feedbackView: View?) {
        val isBoundary = targetStep == minStep || targetStep == maxStep
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            val effect = createHapticEffect(vib, isBoundary)
            val vibrated = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = android.os.VibrationAttributes.Builder()
                        .setUsage(android.os.VibrationAttributes.USAGE_TOUCH)
                        .build()
                    vib.vibrate(effect, attrs)
                    true
                } else if (isLegacySystemHapticEnabled()) {
                    vib.vibrate(effect)
                    true
                } else {
                    true
                }
            }.getOrDefault(false)
            if (vibrated) return
        }
        feedbackView?.performHapticFeedback(
            if (isBoundary) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CLOCK_TICK
        )
    }

    @Suppress("DEPRECATION")
    private fun isLegacySystemHapticEnabled(): Boolean {
        return runCatching {
            Settings.System.getInt(
                appContext.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) == 1
        }.getOrDefault(true)
    }

    private fun createHapticEffect(vib: Vibrator, isBoundary: Boolean): VibrationEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val effectId = if (isBoundary) {
                VibrationEffect.EFFECT_HEAVY_CLICK
            } else {
                VibrationEffect.EFFECT_TICK
            }
            val supported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    vib.areAllEffectsSupported(effectId) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
                }.getOrDefault(false)
            } else {
                true
            }
            if (supported) {
                val predefined = runCatching {
                    VibrationEffect.createPredefined(effectId)
                }.getOrNull()
                if (predefined != null) return predefined
            }
        }
        val durationMs = if (isBoundary) BOUNDARY_FALLBACK_DURATION_MS else STEP_FALLBACK_DURATION_MS
        return VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
    }

    private fun Int.toAudioStreamEnum(): AudioStreamType = when (this) {
        AudioManager.STREAM_VOICE_CALL -> AudioStreamType.VOICE_CALL
        AudioManager.STREAM_RING -> AudioStreamType.RING
        AudioManager.STREAM_ALARM -> AudioStreamType.ALARM
        else -> AudioStreamType.MUSIC
    }

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private fun buildAudioStateSnapshot(): AudioStateSnapshot {
        val mode = when (audioManager.mode) {
            AudioManager.MODE_IN_CALL -> AudioMode.IN_CALL
            AudioManager.MODE_IN_COMMUNICATION -> AudioMode.IN_COMMUNICATION
            AudioManager.MODE_RINGTONE -> AudioMode.RINGTONE
            else -> AudioMode.NORMAL
        }
        val alarmActive = runCatching {
            audioManager.activePlaybackConfigurations.any { config ->
                config.audioAttributes?.usage == AudioAttributes.USAGE_ALARM
            }
        }.getOrDefault(false)

        return AudioStateSnapshot(
            audioMode = mode,
            isMusicActive = audioManager.isMusicActive,
            isAlarmActive = alarmActive
        )
    }

    private fun getMinVolume(streamType: Int): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(streamType)
        } else {
            0
        }
    }

    private fun AudioStreamType.toAndroidStream(): Int = when (this) {
        AudioStreamType.MUSIC -> AudioManager.STREAM_MUSIC
        AudioStreamType.VOICE_CALL -> AudioManager.STREAM_VOICE_CALL
        AudioStreamType.RING -> AudioManager.STREAM_RING
        AudioStreamType.ALARM -> AudioManager.STREAM_ALARM
    }

    private companion object {
        const val INVALID_STEP = -1
        const val STEP_FALLBACK_DURATION_MS = 10L
        const val BOUNDARY_FALLBACK_DURATION_MS = 18L
    }
}
