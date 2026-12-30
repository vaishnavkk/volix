package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.logic.DisplayRotation
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.OverlayAnchor
import com.vaishnavkk.volix.service.logic.ScreenBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrientationPositionCalculatorTest {

    @Test
    fun handleIsInsetFromBezelAndScalesWithThickness() {
        val portrait = ScreenBounds(widthPx = 1080, heightPx = 2400, insetTopPx = 100, insetBottomPx = 100)
        val density = 2f
        val thin = OrientationPositionCalculator.calculateHandleRect(portrait, density, EdgeSide.RIGHT, HandleThickness.THIN)
        val std = OrientationPositionCalculator.calculateHandleRect(portrait, density, EdgeSide.RIGHT, HandleThickness.STANDARD)
        val wide = OrientationPositionCalculator.calculateHandleRect(portrait, density, EdgeSide.RIGHT, HandleThickness.WIDE)

        val expectedInsetPx = (OrientationPositionCalculator.HANDLE_EDGE_INSET_DP * density).toInt()
        assertEquals(OverlayAnchor.RIGHT_TOP, std.anchor)
        assertEquals(expectedInsetPx, std.offsetX)
        assertTrue(thin.width < std.width && std.width < wide.width)
    }

    @Test
    fun bulgeHugsExtremeEdgeAcrossRotations() {
        val portrait = ScreenBounds(widthPx = 1080, heightPx = 2400, insetTopPx = 96, insetBottomPx = 72)
        val rightBulge = OrientationPositionCalculator.calculateBulgeRect(portrait, 2f, EdgeSide.RIGHT)
        assertEquals(OverlayAnchor.RIGHT_TOP, rightBulge.anchor)
        assertEquals(0, rightBulge.offsetX)

        val landscape = ScreenBounds(widthPx = 2400, heightPx = 1080, insetLeftPx = 80, insetRightPx = 80)
        val topBulge = OrientationPositionCalculator.calculateBulgeRect(landscape, 2f, EdgeSide.TOP, relativeEdgePosition = 0.14f)
        assertEquals(OverlayAnchor.TOP_LEFT, topBulge.anchor)
        assertEquals(0, topBulge.offsetY)
        assertTrue(topBulge.offsetX < landscape.widthPx / 3)
    }

    @Test
    fun landscapeRotationsPreserveRelativePositionAndOrientHorizontally() {
        val rightRot90 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(EdgeSide.RIGHT, DisplayRotation.ROTATION_90)
        assertEquals(EdgeSide.TOP, rightRot90.edgeSide)
        assertEquals(90f, rightRot90.barRotationDegrees, 0.0001f)
        assertTrue(rightRot90.isLandscape)
        assertFalse(rightRot90.invertEdgeAxis)
        assertEquals(HudShape.HORIZONTAL_BAR, OrientationPositionCalculator.resolveHudShape(rightRot90.barRotationDegrees))

        val rightRot270 = OrientationPositionCalculator.resolvePhysicalEdgeLayout(EdgeSide.RIGHT, DisplayRotation.ROTATION_270)
        assertEquals(EdgeSide.BOTTOM, rightRot270.edgeSide)
        assertTrue(rightRot270.invertEdgeAxis)
    }

    @Test
    fun buddyReservesExtraVerticalSpaceForAllStyles() {
        val portrait = ScreenBounds(widthPx = 1080, heightPx = 2400)
        val density = 2f
        val without = OrientationPositionCalculator.calculateHudRect(
            portrait, density, VolumeStyle.IOS, EdgeSide.RIGHT, HudShape.VERTICAL_BAR, includeBuddy = false
        )
        val withBuddy = OrientationPositionCalculator.calculateHudRect(
            portrait, density, VolumeStyle.IOS, EdgeSide.RIGHT, HudShape.VERTICAL_BAR, includeBuddy = true
        )
        val expectedExtra = (OrientationPositionCalculator.BUDDY_EXTRA_HEIGHT_DP * density).toInt()
        assertEquals(without.height + expectedExtra, withBuddy.height)
    }

    @Test
    fun systemGestureExclusionHeightIsCappedAt200Dp() {
        val density = 3f
        val tall = OrientationPositionCalculator.calculateSystemGestureExclusionRect(60, 900, density)
        assertEquals(600, tall.height)
        assertEquals(150, tall.y)
    }

    @Test
    fun settingsDefaultsExposeV2StylesAndThemes() {
        val settings = OverlaySettings()
        assertEquals(VolumeStyle.DEFAULT, settings.volumeStyle)
        assertEquals(
            listOf(VolumeStyle.DEFAULT, VolumeStyle.IOS, VolumeStyle.ONE_UI, VolumeStyle.LIQUID_BAR),
            VolumeStyle.entries
        )
        assertEquals(
            listOf("System", "iOS", "One UI", "Liquid"),
            VolumeStyle.entries.map { it.label }
        )
        assertEquals(AppThemeMode.SYSTEM, settings.themeMode)
        assertEquals(listOf("System", "Light", "OLED"), AppThemeMode.entries.map { it.label })
        assertEquals(SwipePosition.CENTER, settings.swipePosition)
        assertEquals(listOf(500L, 1000L, 2000L), AutoHideDelay.entries.map { it.millis })
        assertFalse(settings.showBuddy)
        assertEquals(0xFFFF5722L, settings.handleColorArgb)
    }
}
