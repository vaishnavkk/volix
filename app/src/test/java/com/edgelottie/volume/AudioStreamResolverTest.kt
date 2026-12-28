package com.edgelottie.volume

import com.edgelottie.volume.data.model.AudioStreamType
import com.edgelottie.volume.service.logic.AudioMode
import com.edgelottie.volume.service.logic.AudioStateSnapshot
import com.edgelottie.volume.service.logic.AudioStreamResolver
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioStreamResolverTest {

    @Test
    fun returnsMusicWhenAutoDetectDisabled() {
        val snapshot = AudioStateSnapshot(
            audioMode = AudioMode.IN_CALL,
            isAlarmActive = true
        )
        assertEquals(
            AudioStreamType.MUSIC,
            AudioStreamResolver.resolve(autoDetectEnabled = false, snapshot = snapshot)
        )
    }

    @Test
    fun detectsVoiceCallForInCallAndCommunicationModes() {
        assertEquals(
            AudioStreamType.VOICE_CALL,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot(audioMode = AudioMode.IN_CALL, isAlarmActive = true)
            )
        )
        assertEquals(
            AudioStreamType.VOICE_CALL,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot(audioMode = AudioMode.IN_COMMUNICATION)
            )
        )
    }

    @Test
    fun detectsRingtoneAndAlarmWithExpectedPrecedence() {
        assertEquals(
            AudioStreamType.RING,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot(audioMode = AudioMode.RINGTONE, isAlarmActive = true)
            )
        )
        assertEquals(
            AudioStreamType.ALARM,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot(audioMode = AudioMode.NORMAL, isAlarmActive = true)
            )
        )
    }

    @Test
    fun fallsBackToMusicWhenIdleOrMusicPlaying() {
        assertEquals(
            AudioStreamType.MUSIC,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot(audioMode = AudioMode.NORMAL, isMusicActive = true)
            )
        )
        assertEquals(
            AudioStreamType.MUSIC,
            AudioStreamResolver.resolve(
                autoDetectEnabled = true,
                snapshot = AudioStateSnapshot()
            )
        )
    }
}
