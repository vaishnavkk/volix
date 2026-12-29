package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.LottiePreset
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.PresetSource
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.ScreenBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationPositionCalculatorTest {

    @Test
    fun compactAndStandardHandlesAreTightAndCenteredPerEdge() {
        val portrait = ScreenBounds(
            widthPx = 1080,
            heightPx = 2400,
            insetTopPx = 100,
            insetBottomPx = 100
        )
        val density = 2f

        val compactRight = OrientationPositionCalculator.calculateHandleRect(
            portrait, density, HudMode.COMPACT, EdgeSide.RIGHT
        )
        val standardRight = OrientationPositionCalculator.calculateHandleRect(
            portrait, density, HudMode.STANDARD, EdgeSide.RIGHT
        )

        assertEquals(OverlayAnchor.END_CENTER_VERTICAL, compactRight.anchor)
        assertEquals(0, compactRight.offsetX)
        assertTrue("Compact handle must be slimmer than Standard", compactRight.width < standardRight.width)
        assertTrue("Compact handle must be shorter than Standard", compactRight.height < standardRight.height)
    }

    @Test
    fun landscapeRotationsLockBothLeftAndRightAndRotateBars90Clockwise() {
        val rightRot90 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            EdgeSide.RIGHT, DisplayRotation.ROTATION_90
        )
        assertEquals(EdgeSide.TOP, rightRot90.edgeSide)
        assertEquals(90f, rightRot90.barRotationDegrees, 0.0001f)
        assertTrue(rightRot90.increaseOnPositiveDelta)
        assertTrue(rightRot90.isLandscape)

        val leftRot90 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            EdgeSide.LEFT, DisplayRotation.ROTATION_90
        )
        assertEquals(EdgeSide.BOTTOM, leftRot90.edgeSide)
        assertEquals(90f, leftRot90.barRotationDegrees, 0.0001f)
        assertTrue(leftRot90.increaseOnPositiveDelta)

        val rightRot270 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            EdgeSide.RIGHT, DisplayRotation.ROTATION_270
        )
        assertEquals(EdgeSide.BOTTOM, rightRot270.edgeSide)
        assertEquals(90f, rightRot270.barRotationDegrees, 0.0001f)
        assertTrue(rightRot270.increaseOnPositiveDelta)

        val leftRot270 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            EdgeSide.LEFT, DisplayRotation.ROTATION_270
        )
        assertEquals(EdgeSide.TOP, leftRot270.edgeSide)
        assertEquals(90f, leftRot270.barRotationDegrees, 0.0001f)
        assertTrue(leftRot270.increaseOnPositiveDelta)
    }

    @Test
    fun upsideDownRotationFlipsEdgeAndInvertsDragAxis() {
        val upsideDown = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            EdgeSide.RIGHT, DisplayRotation.ROTATION_180
        )
        assertEquals(EdgeSide.LEFT, upsideDown.edgeSide)
        assertEquals(180f, upsideDown.barRotationDegrees, 0.0001f)
        assertTrue(upsideDown.increaseOnPositiveDelta)
    }

    @Test
    fun speakerAlwaysStaysUprightWhileBarStylesRotateInLandscape() {
        assertEquals(
            HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShape(PresetSource.BUNDLED_SPEAKER, 90f)
        )
        assertEquals(
            0f,
            OrientationPositionCalculator.resolveContentRotationDegrees(PresetSource.BUNDLED_SPEAKER, 90f),
            0.0001f
        )
        assertEquals(
            0f,
            OrientationPositionCalculator.resolveContentRotationDegrees(PresetSource.CUSTOM, 90f),
            0.0001f
        )

        listOf(
            PresetSource.BUNDLED_WAVE,
            PresetSource.BUNDLED_SOUND_ASSISTANT,
            PresetSource.BUNDLED_LIQUID_BAR,
            PresetSource.BUNDLED_EQUALIZER,
            PresetSource.BUNDLED_NEON_PILL
        ).forEach { barPreset ->
            assertEquals(
                HudShape.HORIZONTAL_BAR,
                OrientationPositionCalculator.resolveHudShape(barPreset, 90f)
            )
            assertEquals(
                90f,
                OrientationPositionCalculator.resolveContentRotationDegrees(barPreset, 90f),
                0.0001f
            )
        }
    }

    @Test
    fun compactAndStandardHudBoundsAreTightWithProperAnchors() {
        val landscape = ScreenBounds(
            widthPx = 2400,
            heightPx = 1080,
            insetTopPx = 40,
            insetBottomPx = 60,
            insetLeftPx = 80,
            insetRightPx = 80
        )
        val compactBar = OrientationPositionCalculator.calculateHudRect(
            landscape, density = 2f, mode = HudMode.COMPACT, edgeSide = EdgeSide.TOP, hudShape = HudShape.HORIZONTAL_BAR
        )
        val standardBar = OrientationPositionCalculator.calculateHudRect(
            landscape, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP, hudShape = HudShape.HORIZONTAL_BAR
        )

        assertEquals(OverlayAnchor.TOP_CENTER_HORIZONTAL, compactBar.anchor)
        assertTrue(compactBar.width > compactBar.height)
        assertTrue(compactBar.height < standardBar.height)
        assertTrue(compactBar.width < standardBar.width)
        assertTrue(compactBar.offsetY >= landscape.insetTopPx)
    }

    @Test
    fun systemGestureExclusionHeightIsCappedAt200Dp() {
        val density = 3f
        val tall = OrientationPositionCalculator.calculateSystemGestureExclusionRect(
            handleWidthPx = 60,
            handleHeightPx = 900,
            density = density
        )
        assertEquals(600, tall.height)
        assertEquals(150, tall.y)

        val short = OrientationPositionCalculator.calculateSystemGestureExclusionRect(
            handleWidthPx = 60,
            handleHeightPx = 300,
            density = density
        )
        assertEquals(300, short.height)
        assertEquals(0, short.y)
    }

    @Test
    fun settingsDefaultsExposeAllSixBundledPresetsAndNoManualPosition() {
        val settings = OverlaySettings(selectedPresetId = "stale_removed_id")
        assertEquals(6, LottiePreset.BUNDLED_DEFAULTS.size)
        assertEquals(LottiePreset.BUNDLED_LIQUID_BAR, settings.activePreset)
        assertEquals(HudMode.STANDARD, settings.hudMode)
        assertEquals(EdgeSide.RIGHT, settings.edgeSide)
        assertEquals(listOf(EdgeSide.LEFT, EdgeSide.RIGHT), EdgeSide.SELECTABLE)
    }
}
