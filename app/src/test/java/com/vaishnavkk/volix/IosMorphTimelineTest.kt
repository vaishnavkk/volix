package com.vaishnavkk.volix

import com.vaishnavkk.volix.service.logic.IosMorphTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IosMorphTimelineTest {

    @Test
    fun staysWideOpenDuringInitialHoldWindow() {
        val frame = IosMorphTimeline.evaluate(elapsedSinceOpenMs = 200L, isDragging = true)
        assertEquals(0f, frame.narrowFraction, 0.0001f)
        assertEquals(IosMorphTimeline.WIDE_THICKNESS_DP, frame.thicknessDp, 0.0001f)
        assertEquals(IosMorphTimeline.WIDE_LENGTH_DP, frame.lengthDp, 0.0001f)
        assertEquals(1f, frame.iconAlpha, 0.0001f)
    }

    @Test
    fun morphsNarrowAndFadesIconDuringContinuousDrag() {
        val mid = IosMorphTimeline.evaluate(
            elapsedSinceOpenMs = IosMorphTimeline.WIDE_HOLD_MS + IosMorphTimeline.NARROW_DURATION_MS / 2,
            isDragging = true
        )
        assertTrue("Mid morph should narrow between wide and slim", mid.thicknessDp < IosMorphTimeline.WIDE_THICKNESS_DP)
        assertTrue("Mid morph should exceed final slim width", mid.thicknessDp > IosMorphTimeline.NARROW_THICKNESS_DP)

        val end = IosMorphTimeline.evaluate(
            elapsedSinceOpenMs = IosMorphTimeline.WIDE_HOLD_MS + IosMorphTimeline.NARROW_DURATION_MS + 100L,
            isDragging = true
        )
        assertEquals(1f, end.narrowFraction, 0.0001f)
        assertEquals(IosMorphTimeline.NARROW_THICKNESS_DP, end.thicknessDp, 0.0001f)
        assertEquals(IosMorphTimeline.NARROW_LENGTH_DP, end.lengthDp, 0.0001f)
        assertEquals(0f, end.iconAlpha, 0.0001f)
    }

    @Test
    fun returnsToWideWhenNotDragging() {
        val frame = IosMorphTimeline.evaluate(elapsedSinceOpenMs = 1500L, isDragging = false)
        assertEquals(0f, frame.narrowFraction, 0.0001f)
        assertEquals(1f, frame.iconAlpha, 0.0001f)
    }

    @Test
    fun rubberBandOverscrollIsZeroInsideRangeAndBoundedOutside() {
        assertEquals(0f, IosMorphTimeline.rubberBandOverscroll(0f), 0.0001f)
        assertEquals(0f, IosMorphTimeline.rubberBandOverscroll(0.5f), 0.0001f)
        assertEquals(0f, IosMorphTimeline.rubberBandOverscroll(1f), 0.0001f)
        assertTrue(IosMorphTimeline.rubberBandOverscroll(-0.3f) in -1f..-0.01f)
        assertTrue(IosMorphTimeline.rubberBandOverscroll(1.4f) in 0.01f..1f)
    }
}
