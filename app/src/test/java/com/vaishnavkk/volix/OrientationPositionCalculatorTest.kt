package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudPosition
import com.vaishnavkk.volix.data.model.OrientationProfile
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.ScreenBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationPositionCalculatorTest {

    @Test
    fun rightAndLeftHandlesRespectInsetsAndPositionPercent() {
        val bounds = ScreenBounds(
            widthPx = 1080,
            heightPx = 2400,
            insetTopPx = 100,
            insetBottomPx = 100,
            insetLeftPx = 0,
            insetRightPx = 0
        )
        val density = 2f
        val rightProfile = OrientationProfile(
            edgeSide = EdgeSide.RIGHT,
            positionPercent = 0.5f,
            handleLengthDp = 100, // 200px
            handleThicknessDp = 20 // 40px
        )
        val rightRect = OrientationPositionCalculator.calculateHandleRect(bounds, density, rightProfile)
        assertEquals(1040, rightRect.x)
        assertEquals(40, rightRect.width)
        assertEquals(200, rightRect.height)
        assertEquals(1100, rightRect.y) // insetTop(100) + (2200 - 200) * 0.5

        val leftProfile = rightProfile.copy(edgeSide = EdgeSide.LEFT, positionPercent = 0f)
        val leftRect = OrientationPositionCalculator.calculateHandleRect(bounds, density, leftProfile)
        assertEquals(0, leftRect.x)
        assertEquals(100, leftRect.y)
    }

    @Test
    fun topHandleInLandscapeSpansHorizontallyAndStaysWithinCutoutInsets() {
        val landscape = ScreenBounds(
            widthPx = 2400,
            heightPx = 1080,
            insetTopPx = 40,
            insetBottomPx = 60,
            insetLeftPx = 80,
            insetRightPx = 80
        )
        val profile = OrientationProfile(
            edgeSide = EdgeSide.TOP,
            positionPercent = 1.0f,
            handleLengthDp = 160, // 320px
            handleThicknessDp = 20 // 40px
        )
        val rect = OrientationPositionCalculator.calculateHandleRect(landscape, density = 2f, profile)
        assertEquals(320, rect.width)
        assertEquals(40, rect.height)
        assertEquals(40, rect.y)
        assertEquals(2400 - 80 - 320, rect.x)
    }

    @Test
    fun systemGestureExclusionHeightIsCappedAt200Dp() {
        val density = 3f // 200dp = 600px
        val tall = OrientationPositionCalculator.calculateSystemGestureExclusionRect(
            handleWidthPx = 60,
            handleHeightPx = 900,
            density = density
        )
        assertEquals(600, tall.height)
        assertEquals(150, tall.y) // centered inside 900px

        val short = OrientationPositionCalculator.calculateSystemGestureExclusionRect(
            handleWidthPx = 60,
            handleHeightPx = 300,
            density = density
        )
        assertEquals(300, short.height)
        assertEquals(0, short.y)
    }

    @Test
    fun hudPositionModesStayInsideSafeBounds() {
        val bounds = ScreenBounds(
            widthPx = 1080,
            heightPx = 2400,
            insetTopPx = 80,
            insetBottomPx = 80
        )
        val base = OrientationProfile(hudSizeDp = 140, edgeSide = EdgeSide.RIGHT)

        val center = OrientationPositionCalculator.calculateHudRect(
            bounds, 2f, base.copy(hudPosition = HudPosition.CENTER)
        )
        assertEquals((1080 - 280) / 2, center.x)

        val top = OrientationPositionCalculator.calculateHudRect(
            bounds, 2f, base.copy(hudPosition = HudPosition.TOP_CENTER)
        )
        assertTrue(top.y >= bounds.insetTopPx)

        val bottom = OrientationPositionCalculator.calculateHudRect(
            bounds, 2f, base.copy(hudPosition = HudPosition.BOTTOM_CENTER)
        )
        assertTrue(bottom.y + bottom.height <= bounds.heightPx - bounds.insetBottomPx)

        val nearEdge = OrientationPositionCalculator.calculateHudRect(
            bounds, 2f, base.copy(hudPosition = HudPosition.NEAR_EDGE)
        )
        val handle = OrientationPositionCalculator.calculateHandleRect(bounds, 2f, base)
        assertTrue(nearEdge.x + nearEdge.width < handle.x)
    }

    @Test
    fun resolveHudShapeRotatesOnlyLiquidBarInLandscapeTopMode() {
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = false,
                edgeSide = EdgeSide.RIGHT
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.HORIZONTAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = false,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = true,
                edgeSide = EdgeSide.RIGHT
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.HORIZONTAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = true,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_SPEAKER,
                isLandscape = true,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShape(
                com.vaishnavkk.volix.data.model.PresetSource.CUSTOM,
                isLandscape = true,
                edgeSide = EdgeSide.TOP
            )
        )
    }

    @Test
    fun hudContainerDimensionsMatchVerticalBarHorizontalBarAndSquareSpeaker() {
        val portrait = ScreenBounds(widthPx = 1080, heightPx = 2400)
        val landscape = ScreenBounds(widthPx = 2400, heightPx = 1080)
        val profile = OrientationProfile(hudSizeDp = 140)

        val verticalBar = OrientationPositionCalculator.calculateHudRect(
            portrait, 2f, profile, com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR
        )
        val horizontalBar = OrientationPositionCalculator.calculateHudRect(
            landscape, 2f, profile, com.vaishnavkk.volix.service.logic.HudShape.HORIZONTAL_BAR
        )
        val speaker = OrientationPositionCalculator.calculateHudRect(
            landscape, 2f, profile, com.vaishnavkk.volix.service.logic.HudShape.SQUARE
        )

        assertTrue("Vertical bar should be taller than wide", verticalBar.height > verticalBar.width)
        assertTrue("Horizontal bar should be wider than tall", horizontalBar.width > horizontalBar.height)
        assertEquals("Speaker should remain square", speaker.width, speaker.height)
        assertEquals(280, speaker.width)
    }

    @Test
    fun resolvePhysicalEdgeLayoutTracksRightEdgeAndCentersInLandscape() {
        val portrait = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            userEdgeSide = EdgeSide.RIGHT,
            userPositionPercent = 0.8f,
            rotation = com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_0
        )
        assertEquals(EdgeSide.RIGHT, portrait.edgeSide)
        assertEquals(0.8f, portrait.positionPercent, 0.0001f)
        assertEquals(0f, portrait.barRotationDegrees, 0.0001f)
        assertEquals(false, portrait.increaseOnPositiveDelta)

        // 90° clockwise (camera on right): physical RIGHT -> screen BOTTOM, centered, +90°
        val clockwise = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            userEdgeSide = EdgeSide.RIGHT,
            userPositionPercent = 0.8f,
            rotation = com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_270
        )
        assertEquals(EdgeSide.BOTTOM, clockwise.edgeSide)
        assertEquals(0.5f, clockwise.positionPercent, 0.0001f)
        assertEquals(90f, clockwise.barRotationDegrees, 0.0001f)
        assertEquals(true, clockwise.increaseOnPositiveDelta)
        assertEquals(true, clockwise.isLandscape)

        // 90° counter-clockwise (camera on left): physical RIGHT -> screen TOP, centered, -90°
        val counterClockwise = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            userEdgeSide = EdgeSide.RIGHT,
            userPositionPercent = 0.2f,
            rotation = com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_90
        )
        assertEquals(EdgeSide.TOP, counterClockwise.edgeSide)
        assertEquals(0.5f, counterClockwise.positionPercent, 0.0001f)
        assertEquals(-90f, counterClockwise.barRotationDegrees, 0.0001f)
        assertEquals(false, counterClockwise.increaseOnPositiveDelta)
        assertEquals(true, counterClockwise.isLandscape)

        // 180° upside-down portrait: physical RIGHT -> screen LEFT, mirrored position, 180°
        val upsideDown = OrientationPositionCalculator.resolvePhysicalEdgeLayout(
            userEdgeSide = EdgeSide.RIGHT,
            userPositionPercent = 0.25f,
            rotation = com.vaishnavkk.volix.service.logic.DisplayRotation.ROTATION_180
        )
        assertEquals(EdgeSide.LEFT, upsideDown.edgeSide)
        assertEquals(0.75f, upsideDown.positionPercent, 0.0001f)
        assertEquals(180f, upsideDown.barRotationDegrees, 0.0001f)
        assertEquals(true, upsideDown.increaseOnPositiveDelta)
    }

    @Test
    fun resolveHudShapeForRotationOnlyFlipsLiquidBarOn90DegreeTurns() {
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.HORIZONTAL_BAR,
            OrientationPositionCalculator.resolveHudShapeForRotation(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                90f
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.HORIZONTAL_BAR,
            OrientationPositionCalculator.resolveHudShapeForRotation(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                -90f
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShapeForRotation(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                180f
            )
        )
        assertEquals(
            com.vaishnavkk.volix.service.logic.HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShapeForRotation(
                com.vaishnavkk.volix.data.model.PresetSource.BUNDLED_SPEAKER,
                90f
            )
        )
    }

    @Test
    fun bottomEdgeHandleSitsInsideBottomInsetAndCentersHorizontally() {
        val landscape = ScreenBounds(
            widthPx = 2400,
            heightPx = 1080,
            insetTopPx = 40,
            insetBottomPx = 60,
            insetLeftPx = 80,
            insetRightPx = 80
        )
        val profile = OrientationProfile(
            edgeSide = EdgeSide.BOTTOM,
            positionPercent = 0.5f,
            handleLengthDp = 160, // 320px
            handleThicknessDp = 20 // 40px
        )
        val rect = OrientationPositionCalculator.calculateHandleRect(landscape, density = 2f, profile)
        assertEquals(320, rect.width)
        assertEquals(40, rect.height)
        assertEquals(1080 - 60 - 40, rect.y)
        assertEquals(80 + (2240 - 320) / 2, rect.x)
    }

    @Test
    fun hudScaleScalesContainerProportionallyWithoutChangingHandleRect() {
        val portrait = ScreenBounds(widthPx = 1080, heightPx = 2400)
        val profile = OrientationProfile(handleLengthDp = 140, hudSizeDp = 140)
        val density = 2f

        val handleAtDefault = OrientationPositionCalculator.calculateHandleRect(portrait, density, profile)
        val standardHud = OrientationPositionCalculator.calculateHudRect(
            portrait, density, profile, com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR, hudScale = 1.0f
        )
        val compactHud = OrientationPositionCalculator.calculateHudRect(
            portrait, density, profile, com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR, hudScale = 0.6f
        )
        val minHud = OrientationPositionCalculator.calculateHudRect(
            portrait, density, profile, com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR, hudScale = 0.5f
        )
        val largeHud = OrientationPositionCalculator.calculateHudRect(
            portrait, density, profile, com.vaishnavkk.volix.service.logic.HudShape.VERTICAL_BAR, hudScale = 1.2f
        )

        assertEquals(280, handleAtDefault.height)
        assertEquals(standardHud.width * 0.6, compactHud.width.toDouble(), 1.0)
        assertEquals(standardHud.height * 0.6, compactHud.height.toDouble(), 1.0)
        assertEquals(standardHud.width * 0.5, minHud.width.toDouble(), 1.0)
        assertEquals(standardHud.height * 0.5, minHud.height.toDouble(), 1.0)
        assertEquals(standardHud.width * 1.2, largeHud.width.toDouble(), 1.0)
        assertEquals(standardHud.height * 1.2, largeHud.height.toDouble(), 1.0)
        assertEquals(1.0f, com.vaishnavkk.volix.data.model.OverlaySettings().hudScale, 0.0001f)
    }

    @Test
    fun staleRemovedPresetIdFallsBackToLiquidBar() {
        val settings = com.vaishnavkk.volix.data.model.OverlaySettings(
            selectedPresetId = "bundled_equalizer_bar"
        )
        assertEquals(
            com.vaishnavkk.volix.data.model.LottiePreset.BUNDLED_LIQUID_BAR,
            settings.activePreset
        )
    }
}
