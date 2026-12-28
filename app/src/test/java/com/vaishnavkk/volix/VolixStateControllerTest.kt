package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.HudPosition
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.service.logic.VolixStateController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolixStateControllerTest {

    @Test
    fun dragDecouplesFromSystemBroadcastsAndEnforces150msDebounce() {
        val controller = VolixStateController(broadcastDebounceMs = 150L)

        // Start drag at 50% MEDIA
        controller.onDragStart(0.50f, AudioStreamType.MUSIC)
        assertTrue(controller.state.value.isDragging)
        assertTrue(controller.state.value.isVisible)
        assertEquals(0.50f, controller.state.value.volumeFraction, 0.0001f)

        // Scrub to 54% synchronously
        controller.onDragScrub(0.54f)
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        // Stale system broadcast arrives mid-drag (e.g., 46%) -> MUST be ignored
        val acceptedDuringDrag = controller.onSystemVolumeChanged(
            volumeFraction = 0.46f,
            activeStream = AudioStreamType.MUSIC,
            nowMs = 1000L
        )
        assertFalse(acceptedDuringDrag)
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        // Lift finger at t = 1000ms
        controller.onDragEnd(nowMs = 1000L)
        assertFalse(controller.state.value.isDragging)

        // Broadcast arrives at t = 1149ms (inside 150ms debounce window) -> MUST be ignored
        val acceptedInsideDebounce = controller.onSystemVolumeChanged(
            volumeFraction = 0.21f,
            activeStream = AudioStreamType.MUSIC,
            nowMs = 1149L
        )
        assertFalse(acceptedInsideDebounce)
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        // Broadcast arrives at t = 1150ms (debounce expired) -> accepted
        val acceptedAfterDebounce = controller.onSystemVolumeChanged(
            volumeFraction = 0.62f,
            activeStream = AudioStreamType.ALARM,
            nowMs = 1150L
        )
        assertTrue(acceptedAfterDebounce)
        assertEquals(0.62f, controller.state.value.volumeFraction, 0.0001f)
        assertEquals(AudioStreamType.ALARM, controller.state.value.activeStream)
    }

    @Test
    fun hideIsBlockedWhileDraggingAndAllowedAfterRelease() {
        val controller = VolixStateController()
        controller.onDragStart(0.3f, AudioStreamType.RING)
        controller.onHide()
        assertTrue(controller.state.value.isVisible)

        controller.onDragEnd(nowMs = 500L)
        controller.onHide()
        assertFalse(controller.state.value.isVisible)
    }

    @Test
    fun configUpdatedClampsHudScaleAndUpdatesPosition() {
        val controller = VolixStateController()
        assertEquals(OverlaySettings.DEFAULT_HUD_SCALE, controller.state.value.hudScale, 0.0001f)

        controller.onConfigUpdated(hudScale = 0.1f, position = HudPosition.TOP_CENTER)
        assertEquals(OverlaySettings.MIN_HUD_SCALE, controller.state.value.hudScale, 0.0001f)
        assertEquals(HudPosition.TOP_CENTER, controller.state.value.position)

        controller.onConfigUpdated(hudScale = 2.0f, position = HudPosition.BOTTOM_CENTER)
        assertEquals(OverlaySettings.MAX_HUD_SCALE, controller.state.value.hudScale, 0.0001f)
        assertEquals(HudPosition.BOTTOM_CENTER, controller.state.value.position)
    }
}
