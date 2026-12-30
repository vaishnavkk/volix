package com.vaishnavkk.volix.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.service.logic.AudioMode
import com.vaishnavkk.volix.service.logic.AudioStateSnapshot
import com.vaishnavkk.volix.service.logic.AudioStreamResolver
import com.vaishnavkk.volix.service.logic.VolumeStepMapper

/**
 * Resolves the active Android AudioManager stream and applies integer volume steps silently
 * (flags = 0).
 */
class VolumeController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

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

    fun readStreamProgress(androidStreamType: Int): Pair<AudioStreamType, Float> {
        val streamEnum = androidStreamType.toAudioStreamEnum()
        val minStep = getMinVolume(androidStreamType)
        val maxStep = audioManager.getStreamMaxVolume(androidStreamType).coerceAtLeast(minStep + 1)
        val currentStep = audioManager.getStreamVolume(androidStreamType).coerceIn(minStep, maxStep)
        return streamEnum to VolumeStepMapper.stepToProgress(currentStep, minStep, maxStep)
    }

    /**
     * Shows Android's native system volume UI without changing the current step.
     */
    fun triggerSystemUi(streamType: Int) {
        try {
            audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
        } catch (_: SecurityException) {
            // Ignore restricted stream adjustments
        }
    }

    /**
     * Applies [targetStep] only when crossing an integer step boundary.
     * When [showSystemUi] is true, Android's native system volume slider is displayed.
     */
    fun applyStep(
        streamType: Int,
        lastAppliedStep: Int,
        targetStep: Int,
        showSystemUi: Boolean = false
    ): Boolean {
        if (targetStep == lastAppliedStep) return false

        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        return try {
            audioManager.setStreamVolume(streamType, targetStep, flags)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun Int.toAudioStreamEnum(): AudioStreamType = when (this) {
        AudioManager.STREAM_VOICE_CALL -> AudioStreamType.VOICE_CALL
        AudioManager.STREAM_RING -> AudioStreamType.RING
        AudioManager.STREAM_ALARM -> AudioStreamType.ALARM
        else -> AudioStreamType.MUSIC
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
