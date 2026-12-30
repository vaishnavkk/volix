package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.VolixStateController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolixStateControllerTest {

    @Test
    fun dragDecouplesFromSystemBroadcastsAndEnforces150msDebounce() {
        val controller = VolixStateController(broadcastDebounceMs = 150L)

        controller.onDragStart(0.50f, AudioStreamType.MUSIC)
        assertTrue(controller.state.value.isDragging)
        assertTrue(controller.state.value.isVisible)
        assertEquals(0.50f, controller.state.value.volumeFraction, 0.0001f)

        controller.onDragScrub(0.54f)
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        assertFalse(
            controller.onSystemVolumeChanged(
                volumeFraction = 0.46f,
                activeStream = AudioStreamType.MUSIC,
                nowMs = 1000L
            )
        )
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        controller.onDragEnd(nowMs = 1000L)
        assertFalse(controller.state.value.isDragging)

        assertFalse(
            controller.onSystemVolumeChanged(
                volumeFraction = 0.21f,
                activeStream = AudioStreamType.MUSIC,
                nowMs = 1149L
            )
        )
        assertEquals(0.54f, controller.state.value.volumeFraction, 0.0001f)

        assertTrue(
            controller.onSystemVolumeChanged(
                volumeFraction = 0.62f,
                activeStream = AudioStreamType.ALARM,
                nowMs = 1150L
            )
        )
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
    fun configUpdatedTracksStyleEdgeSideAndRotation() {
        val controller = VolixStateController()
        assertEquals(VolumeStyle.DEFAULT, controller.state.value.style)

        controller.onConfigUpdated(VolumeStyle.ONE_UI, EdgeSide.LEFT, DisplayRotation.ROTATION_90)
        assertEquals(VolumeStyle.ONE_UI, controller.state.value.style)
        assertEquals(EdgeSide.LEFT, controller.state.value.edgeSide)
        assertEquals(DisplayRotation.ROTATION_90, controller.state.value.rotation)
    }
}
