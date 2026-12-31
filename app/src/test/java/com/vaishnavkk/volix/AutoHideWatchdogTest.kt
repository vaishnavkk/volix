package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AudioStreamType
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.logic.AutoHideWatchdog
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.VolixStateController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoHideWatchdogTest {

    @Test
    fun armsWithMinimum300msAndTriggersAtExactDeadline() {
        val watchdog = AutoHideWatchdog()
        watchdog.arm(nowMs = 1000L, timeoutMs = 100L)
        assertEquals(1300L, watchdog.deadlineMs)
        assertFalse(watchdog.shouldHide(nowMs = 1299L, isVisible = true, isDragging = false))
        assertTrue(watchdog.shouldHide(nowMs = 1300L, isVisible = true, isDragging = false))
    }

    @Test
    fun rotationEnsureArmedPreservesExistingCountdownAndHidesOnTime() {
        val watchdog = AutoHideWatchdog()
        watchdog.arm(nowMs = 2000L, timeoutMs = 1000L)

        // Rotation arrives 400ms later; ensureArmed MUST NOT push deadline back past 3000ms.
        watchdog.ensureArmed(nowMs = 2400L, timeoutMs = 1000L, isVisible = true, isDragging = false)
        assertEquals(3000L, watchdog.deadlineMs)
        assertEquals(600L, watchdog.remainingMs(nowMs = 2400L))
        assertTrue(watchdog.shouldHide(nowMs = 3000L, isVisible = true, isDragging = false))
    }

    @Test
    fun blocksHideWhileDraggingAndDisarmsCleanly() {
        val watchdog = AutoHideWatchdog()
        watchdog.arm(nowMs = 500L, timeoutMs = 500L)
        assertFalse(watchdog.shouldHide(nowMs = 1500L, isVisible = true, isDragging = true))
        assertFalse(watchdog.shouldHide(nowMs = 1500L, isVisible = false, isDragging = false))

        watchdog.disarm()
        assertNull(watchdog.deadlineMs)
        assertFalse(watchdog.shouldHide(nowMs = 5000L, isVisible = true, isDragging = false))
    }

    @Test
    fun dragCancelledOnRotationClearsIsDraggingSoWatchdogCanHidePill() {
        val controller = VolixStateController()
        val watchdog = AutoHideWatchdog()

        controller.onDragStart(0.94f, AudioStreamType.MUSIC)
        assertTrue(controller.state.value.isDragging)
        assertTrue(controller.state.value.isVisible)

        // Simulate phone rotating mid-drag
        controller.onDragCancelled(nowMs = 1000L)
        controller.onConfigUpdated(VolumeStyle.ONE_UI, EdgeSide.TOP, DisplayRotation.ROTATION_90)
        watchdog.ensureArmed(
            nowMs = 1000L,
            timeoutMs = 1000L,
            isVisible = controller.state.value.isVisible,
            isDragging = controller.state.value.isDragging
        )

        assertFalse(controller.state.value.isDragging)
        assertTrue(
            watchdog.shouldHide(
                nowMs = 2000L,
                isVisible = controller.state.value.isVisible,
                isDragging = controller.state.value.isDragging
            )
        )
        controller.onHide()
        assertFalse(controller.state.value.isVisible)
    }
}
