package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.data.model.VolumeStyle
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
    fun settingsDefaultsMatchV2Spec() {
        val defaults = OverlaySettings()
        assertEquals(VolumeStyle.DEFAULT, defaults.volumeStyle)
        assertEquals(HandleThickness.STANDARD, defaults.handleThickness)
        assertEquals(AutoHideDelay.MEDIUM, defaults.autoHideDelay)
        assertEquals(SwipePosition.CENTER, defaults.swipePosition)
        assertFalse(defaults.showBuddy)
    }

    @Test
    fun swipePositionPlacesHandleAtTopCenterAndBottomAndPreservesAcrossRotation() {
        val topHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = SwipePosition.TOP.relativePosition
        )
        val centerHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = SwipePosition.CENTER.relativePosition
        )
        val bottomHandle = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 2f, edgeSide = EdgeSide.RIGHT,
            relativeEdgePosition = SwipePosition.BOTTOM.relativePosition
        )

        assertTrue(topHandle.offsetY < centerHandle.offsetY)
        assertTrue(centerHandle.offsetY < bottomHandle.offsetY)

        val landscapeTop = OrientationPositionCalculator.calculateHandleRect(
            landscapeBounds, density = 2f, edgeSide = EdgeSide.TOP,
            relativeEdgePosition = SwipePosition.TOP.relativePosition, invertEdgeAxis = false
        )
        assertTrue(landscapeTop.offsetX < landscapeBounds.widthPx / 3)

        val landscapeBottomInverted = OrientationPositionCalculator.calculateHandleRect(
            landscapeBounds, density = 2f, edgeSide = EdgeSide.BOTTOM,
            relativeEdgePosition = SwipePosition.TOP.relativePosition, invertEdgeAxis = true
        )
        assertTrue(landscapeBottomInverted.offsetX > landscapeBounds.widthPx / 2)
    }

    @Test
    fun relativePositionRoundTripsInLandscape() {
        val rel = 0.22f
        val rect = OrientationPositionCalculator.calculateHudRect(
            landscapeBounds, density = 2f, style = VolumeStyle.ONE_UI, edgeSide = EdgeSide.TOP,
            hudShape = HudShape.HORIZONTAL_BAR, relativeEdgePosition = rel, invertEdgeAxis = false
        )
        val recovered = OrientationPositionCalculator.resolveRelativeFromScreenOffset(
            screenCenterAlongEdgePx = rect.offsetX + rect.width / 2f,
            edgeStartInsetPx = landscapeBounds.insetLeftPx,
            usableEdgeSpanPx = landscapeBounds.usableWidthPx,
            viewSpanAlongEdgePx = rect.width,
            invertEdgeAxis = false
        )
        assertTrue(kotlin.math.abs(recovered - rel) < 0.01f)
    }
}
