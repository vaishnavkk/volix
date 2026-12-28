package com.vaishnavkk.volix.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.service.logic.AudioMode
import com.vaishnavkk.volix.service.logic.AudioStateSnapshot
import com.vaishnavkk.volix.service.logic.AudioStreamResolver
import com.vaishnavkk.volix.service.logic.VolumeStepMapper

/**
 * Resolves the target Android AudioManager stream, updates volume silently
 * (flags = 0 to suppress the stock Android volume panel), and emits crisp
 * VibrationEffect haptics that feel strong even on ERM vibration motors.
 */
class VolumeController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val vibrator: Vibrator? = resolveVibrator(context)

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

    /**
     * Reads current normalized progress and [AudioStreamType] for an Android stream index
     * received from VOLUME_CHANGED_ACTION broadcasts.
     */
    fun readStreamProgress(androidStreamType: Int): Pair<AudioStreamType, Float> {
        val streamEnum = androidStreamType.toAudioStreamEnum()
        val minStep = getMinVolume(androidStreamType)
        val maxStep = audioManager.getStreamMaxVolume(androidStreamType).coerceAtLeast(minStep + 1)
        val currentStep = audioManager.getStreamVolume(androidStreamType).coerceIn(minStep, maxStep)
        return streamEnum to VolumeStepMapper.stepToProgress(currentStep, minStep, maxStep)
    }

    /**
     * Applies [targetStep] with flags = 0 so Android does not display the stock volume panel.
     * Fires [VibrationEffect.EFFECT_TICK] (with fallback) on integer step changes, and a
     * stronger boundary pulse at min/max limits.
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

        if (hapticsEnabled) {
            val isBoundary = targetStep == minStep || targetStep == maxStep
            performCrispHaptic(isBoundary, feedbackView)
        }
        return true
    }

    private fun performCrispHaptic(isBoundary: Boolean, feedbackView: View?) {
        val vib = vibrator
        if (vib != null && vib.hasVibrator()) {
            val effect = createHapticEffect(vib, isBoundary)
            val vibSuccess = runCatching {
                vib.vibrate(effect)
                true
            }.getOrDefault(false)
            if (vibSuccess) return
        }
        feedbackView?.performHapticFeedback(
            if (isBoundary) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.CLOCK_TICK
        )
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
        val durationMs = if (isBoundary) BOUNDARY_DURATION_MS else STEP_DURATION_MS
        val amplitude = if (isBoundary) BOUNDARY_AMPLITUDE else STEP_AMPLITUDE
        return VibrationEffect.createOneShot(durationMs, amplitude)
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
        const val STEP_DURATION_MS = 14L
        const val STEP_AMPLITUDE = 185
        const val BOUNDARY_DURATION_MS = 24L
        const val BOUNDARY_AMPLITUDE = 255
    }
}
