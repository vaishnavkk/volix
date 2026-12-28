package com.edgelottie.volume.service.logic

import com.edgelottie.volume.data.model.AudioStreamType

enum class AudioMode {
    NORMAL,
    RINGTONE,
    IN_CALL,
    IN_COMMUNICATION
}

data class AudioStateSnapshot(
    val audioMode: AudioMode = AudioMode.NORMAL,
    val isMusicActive: Boolean = false,
    val isAlarmActive: Boolean = false
)

/**
 * Pure Kotlin resolver deciding which audio stream should be controlled by the
 * edge gesture trigger.
 */
object AudioStreamResolver {

    fun resolve(
        autoDetectEnabled: Boolean,
        snapshot: AudioStateSnapshot
    ): AudioStreamType {
        if (!autoDetectEnabled) {
            return AudioStreamType.MUSIC
        }

        return when {
            snapshot.audioMode == AudioMode.IN_CALL ||
                snapshot.audioMode == AudioMode.IN_COMMUNICATION -> AudioStreamType.VOICE_CALL
            snapshot.audioMode == AudioMode.RINGTONE -> AudioStreamType.RING
            snapshot.isAlarmActive -> AudioStreamType.ALARM
            else -> AudioStreamType.MUSIC
        }
    }
}
