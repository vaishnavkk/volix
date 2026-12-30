package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import com.vaishnavkk.volix.service.logic.ScreenBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeControlsAndSpriteTest {

    private val portraitBounds = ScreenBounds(widthPx = 1080, heightPx = 2400, insetTopPx = 96, insetBottomPx = 72)
    private val landscapeBounds = ScreenBounds(widthPx = 2400, heightPx = 1080, insetLeftPx = 96, insetRightPx = 72)

    @Test
    fun settingsDefaultsMatchCleanSpec() {
        val defaults = OverlaySettings()
        assertEquals(HandleThickness.STANDARD, defaults.handleThickness)
        assertEquals(AutoHideDelay.MEDIUM, defaults.autoHideDelay)
        assertFalse(defaults.showSpiritBuddy)
        assertEquals(listOf(EdgeSide.LEFT, EdgeSide.RIGHT), EdgeSide.SELECTABLE)
        assertEquals(listOf(HudMode.COMPACT, HudMode.STANDARD), HudMode.entries)
    }

    @Test
    fun handleInsetAndThicknessApplyCleanlyWithoutRequiringPositionSetting() {
        val thin = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            handleThickness = HandleThickness.THIN, relativeEdgePosition = 0.25f
        )
        val std = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            handleThickness = HandleThickness.STANDARD, relativeEdgePosition = 0.25f
        )
        val wide = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            handleThickness = HandleThickness.WIDE, relativeEdgePosition = 0.25f
        )

        val expectedInsetPx = (OrientationPositionCalculator.HANDLE_EDGE_INSET_DP * 3f).toInt()
        assertEquals(expectedInsetPx, thin.offsetX)
        assertEquals(expectedInsetPx, std.offsetX)
        assertEquals(expectedInsetPx, wide.offsetX)
        assertEquals(42, thin.width)   // 14dp * 3
        assertEquals(66, std.width)    // 22dp * 3
        assertEquals(108, wide.width)  // 36dp * 3
    }

    @Test
    fun relativePositionRoundTripsAcrossRotationsAndBuddyReservesExtraHeight() {
        val rel = 0.22f
        val withoutBuddy = OrientationPositionCalculator.calculateHudRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP,
            hudShape = HudShape.HORIZONTAL_BAR, relativeEdgePosition = rel,
            invertEdgeAxis = false, includeSpiritBuddy = false
        )
        val withBuddy = OrientationPositionCalculator.calculateHudRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP,
            hudShape = HudShape.HORIZONTAL_BAR, relativeEdgePosition = rel,
            invertEdgeAxis = false, includeSpiritBuddy = true
        )

        assertEquals(withoutBuddy.offsetX, withBuddy.offsetX)
        val expectedExtraPx = (OrientationPositionCalculator.SPIRIT_BUDDY_EXTRA_HEIGHT_DP * 2f).toInt()
        assertEquals(withoutBuddy.height + expectedExtraPx, withBuddy.height)

        val recovered = OrientationPositionCalculator.resolveRelativeFromScreenOffset(
            screenCenterAlongEdgePx = withoutBuddy.offsetX + withoutBuddy.width / 2f,
            edgeStartInsetPx = landscapeBounds.insetLeftPx,
            usableEdgeSpanPx = landscapeBounds.usableWidthPx,
            viewSpanAlongEdgePx = withoutBuddy.width,
            invertEdgeAxis = false
        )
        assertTrue("Relative position should round-trip faithfully: $recovered vs $rel", kotlin.math.abs(recovered - rel) < 0.01f)
    }

    @Test
    fun swipePositionPlacesHandleAtTopCenterAndBottomAndPreservesAcrossRotation() {
        val topPos = com.vaishnavkk.volix.data.model.SwipePosition.TOP
        val centerPos = com.vaishnavkk.volix.data.model.SwipePosition.CENTER
        val bottomPos = com.vaishnavkk.volix.data.model.SwipePosition.BOTTOM

        val topHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = topPos.relativePosition
        )
        val centerHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = centerPos.relativePosition
        )
        val bottomHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = bottomPos.relativePosition
        )

        assertTrue("TOP must sit above CENTER", topHandle.offsetY < centerHandle.offsetY)
        assertTrue("CENTER must sit above BOTTOM", centerHandle.offsetY < bottomHandle.offsetY)

        val landscapeTop = OrientationPositionCalculator.calculateHandleRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP,
            relativeEdgePosition = topPos.relativePosition, invertEdgeAxis = false
        )
        assertTrue("TOP must stay near left end in ROTATION_90", landscapeTop.offsetX < landscapeBounds.widthPx / 3)

        val landscapeBottomInverted = OrientationPositionCalculator.calculateHandleRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.BOTTOM,
            relativeEdgePosition = topPos.relativePosition, invertEdgeAxis = true
        )
        assertTrue("TOP must mirror near right end in ROTATION_270", landscapeBottomInverted.offsetX > landscapeBounds.widthPx / 2)
    }
}
