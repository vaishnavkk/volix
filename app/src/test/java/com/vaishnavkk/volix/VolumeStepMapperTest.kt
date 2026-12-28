package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.service.logic.GestureLockResult
import com.vaishnavkk.volix.service.logic.VolumeStepMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeStepMapperTest {

    @Test
    fun verticalEdge_locksOnlyWhenVerticalExceedsHorizontalAndSlop() {
        val slop = 24f

        assertEquals(
            GestureLockResult.UNDECIDED,
            VolumeStepMapper.shouldLockGesture(dx = 10f, dy = 20f, EdgeSide.RIGHT, slop)
        )
        assertEquals(
            GestureLockResult.LOCKED,
            VolumeStepMapper.shouldLockGesture(dx = 12f, dy = -40f, EdgeSide.RIGHT, slop)
        )
        assertEquals(
            GestureLockResult.CANCELLED_WRONG_AXIS,
            VolumeStepMapper.shouldLockGesture(dx = -50f, dy = 20f, EdgeSide.RIGHT, slop)
        )
        assertEquals(
            GestureLockResult.CANCELLED_WRONG_AXIS,
            VolumeStepMapper.shouldLockGesture(dx = 30f, dy = 30f, EdgeSide.LEFT, slop)
        )
    }

    @Test
    fun topEdge_locksOnlyWhenHorizontalExceedsVerticalAndSlop() {
        val slop = 24f

        assertEquals(
            GestureLockResult.UNDECIDED,
            VolumeStepMapper.shouldLockGesture(dx = 18f, dy = 10f, EdgeSide.TOP, slop)
        )
        assertEquals(
            GestureLockResult.LOCKED,
            VolumeStepMapper.shouldLockGesture(dx = 45f, dy = 15f, EdgeSide.TOP, slop)
        )
        assertEquals(
            GestureLockResult.CANCELLED_WRONG_AXIS,
            VolumeStepMapper.shouldLockGesture(dx = 15f, dy = 45f, EdgeSide.TOP, slop)
        )
    }

    @Test
    fun verticalDragUpIncreasesVolumeAndDownDecreases() {
        val up = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.5f,
            deltaX = 0f,
            deltaY = -120f,
            edgeSide = EdgeSide.RIGHT,
            travelRangePx = 480f,
            sensitivity = 1.0f,
            minVolume = 0,
            maxVolume = 16
        )
        assertEquals(0.75f, up.progress, 0.0001f)
        assertEquals(12, up.step)

        val down = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.5f,
            deltaX = 0f,
            deltaY = 120f,
            edgeSide = EdgeSide.LEFT,
            travelRangePx = 480f,
            sensitivity = 1.0f,
            minVolume = 0,
            maxVolume = 16
        )
        assertEquals(0.25f, down.progress, 0.0001f)
        assertEquals(4, down.step)
    }

    @Test
    fun topEdgeDragRightIncreasesVolumeAndRespectsSensitivityAndClamping() {
        val right = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.25f,
            deltaX = 120f,
            deltaY = 0f,
            edgeSide = EdgeSide.TOP,
            travelRangePx = 480f,
            sensitivity = 2.0f,
            minVolume = 0,
            maxVolume = 10
        )
        assertEquals(0.75f, right.progress, 0.0001f)
        assertEquals(8, right.step)

        val clampedHigh = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.9f,
            deltaX = 400f,
            deltaY = 0f,
            edgeSide = EdgeSide.TOP,
            travelRangePx = 200f,
            sensitivity = 1.5f,
            minVolume = 0,
            maxVolume = 15
        )
        assertEquals(1f, clampedHigh.progress, 0.0001f)
        assertEquals(15, clampedHigh.step)

        val clampedLow = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.1f,
            deltaX = -500f,
            deltaY = 0f,
            edgeSide = EdgeSide.TOP,
            travelRangePx = 200f,
            sensitivity = 1.0f,
            minVolume = 1,
            maxVolume = 15
        )
        assertEquals(0f, clampedLow.progress, 0.0001f)
        assertEquals(1, clampedLow.step)
    }

    @Test
    fun stepAndProgressConversionRespectsNonZeroMinVolume() {
        val progress = VolumeStepMapper.stepToProgress(step = 3, minVolume = 1, maxVolume = 5)
        assertEquals(0.5f, progress, 0.0001f)
        assertEquals(3, VolumeStepMapper.progressToStep(progress, minVolume = 1, maxVolume = 5))
    }

    @Test
    fun bottomEdgeAndExplicitDirectionOverrideWorkCorrectly() {
        assertEquals(
            GestureLockResult.LOCKED,
            VolumeStepMapper.shouldLockGesture(dx = -40f, dy = 10f, EdgeSide.BOTTOM, touchSlopPx = 20f)
        )
        assertEquals(
            GestureLockResult.CANCELLED_WRONG_AXIS,
            VolumeStepMapper.shouldLockGesture(dx = 10f, dy = -40f, EdgeSide.BOTTOM, touchSlopPx = 20f)
        )

        // ROTATION_90 (camera on left): swiping LEFT (-deltaX) increases volume when override is false.
        val swipeLeftIncreases = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.5f,
            deltaX = -100f,
            deltaY = 0f,
            edgeSide = EdgeSide.TOP,
            travelRangePx = 400f,
            sensitivity = 1.0f,
            minVolume = 0,
            maxVolume = 16,
            increaseOnPositiveDelta = false
        )
        assertEquals(0.75f, swipeLeftIncreases.progress, 0.0001f)
        assertEquals(12, swipeLeftIncreases.step)

        // ROTATION_180: swiping DOWN (+deltaY) increases volume when override is true.
        val swipeDownIncreases = VolumeStepMapper.mapDragToVolume(
            anchorProgress = 0.5f,
            deltaX = 0f,
            deltaY = 100f,
            edgeSide = EdgeSide.LEFT,
            travelRangePx = 400f,
            sensitivity = 1.0f,
            minVolume = 0,
            maxVolume = 16,
            increaseOnPositiveDelta = true
        )
        assertEquals(0.75f, swipeDownIncreases.progress, 0.0001f)
        assertEquals(12, swipeDownIncreases.step)
    }
}
