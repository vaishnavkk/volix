package com.edgelottie.volume

import com.edgelottie.volume.data.model.EdgeSide
import com.edgelottie.volume.data.model.HudPosition
import com.edgelottie.volume.data.model.OrientationProfile
import com.edgelottie.volume.service.logic.OrientationPositionCalculator
import com.edgelottie.volume.service.logic.ScreenBounds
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
            com.edgelottie.volume.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = false,
                edgeSide = EdgeSide.RIGHT
            )
        )
        assertEquals(
            com.edgelottie.volume.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = false,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.edgelottie.volume.service.logic.HudShape.VERTICAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = true,
                edgeSide = EdgeSide.RIGHT
            )
        )
        assertEquals(
            com.edgelottie.volume.service.logic.HudShape.HORIZONTAL_BAR,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.BUNDLED_LIQUID_BAR,
                isLandscape = true,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.edgelottie.volume.service.logic.HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.BUNDLED_SPEAKER,
                isLandscape = true,
                edgeSide = EdgeSide.TOP
            )
        )
        assertEquals(
            com.edgelottie.volume.service.logic.HudShape.SQUARE,
            OrientationPositionCalculator.resolveHudShape(
                com.edgelottie.volume.data.model.PresetSource.CUSTOM,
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
            portrait, 2f, profile, com.edgelottie.volume.service.logic.HudShape.VERTICAL_BAR
        )
        val horizontalBar = OrientationPositionCalculator.calculateHudRect(
            landscape, 2f, profile, com.edgelottie.volume.service.logic.HudShape.HORIZONTAL_BAR
        )
        val speaker = OrientationPositionCalculator.calculateHudRect(
            landscape, 2f, profile, com.edgelottie.volume.service.logic.HudShape.SQUARE
        )

        assertTrue("Vertical bar should be taller than wide", verticalBar.height > verticalBar.width)
        assertTrue("Horizontal bar should be wider than tall", horizontalBar.width > horizontalBar.height)
        assertEquals("Speaker should remain square", speaker.width, speaker.height)
        assertEquals(280, speaker.width)
    }

    @Test
    fun staleRemovedPresetIdFallsBackToLiquidBar() {
        val settings = com.edgelottie.volume.data.model.OverlaySettings(
            selectedPresetId = "bundled_equalizer_bar"
        )
        assertEquals(
            com.edgelottie.volume.data.model.LottiePreset.BUNDLED_LIQUID_BAR,
            settings.activePreset
        )
    }
}
