package com.edgelottie.volume.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.edgelottie.volume.data.model.AudioStreamType
import com.edgelottie.volume.service.logic.AudioMode
import com.edgelottie.volume.service.logic.AudioStateSnapshot
import com.edgelottie.volume.service.logic.AudioStreamResolver
import com.edgelottie.volume.service.logic.VolumeStepMapper

/**
 * Resolves the target Android AudioManager stream, reads/updates volume silently
 * (flags = 0 to suppress the stock Android volume UI), and emits subtle haptic ticks.
 */
class VolumeController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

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
            streamLabel = streamEnum.label,
            currentStep = currentStep,
            minStep = minStep,
            maxStep = maxStep,
            initialProgress = VolumeStepMapper.stepToProgress(currentStep, minStep, maxStep)
        )
    }

    /**
     * Applies [targetStep] with flags = 0 so Android does not display the stock volume HUD.
     * Returns true if the integer volume step changed.
     */
    fun applyStep(
        streamType: Int,
        lastAppliedStep: Int,
        targetStep: Int,
        hapticsEnabled: Boolean,
        feedbackView: View?
    ): Boolean {
        if (targetStep == lastAppliedStep) return false

        try {
            audioManager.setStreamVolume(streamType, targetStep, 0)
        } catch (_: SecurityException) {
            // Do Not Disturb may block ring volume changes unless notification policy access is granted.
            return false
        }

        if (hapticsEnabled) {
            feedbackView?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        return true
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
}
