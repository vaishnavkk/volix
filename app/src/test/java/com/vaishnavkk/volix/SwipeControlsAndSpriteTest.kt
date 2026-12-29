package com.vaishnavkk.volix

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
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
    fun settingsDefaultsMatchDesignPlan() {
        val defaults = OverlaySettings()
        assertEquals(SwipePosition.CENTER, defaults.swipePosition)
        assertEquals(HandleThickness.STANDARD, defaults.handleThickness)
        assertFalse(defaults.showSoundSprite)
        assertEquals(listOf(EdgeSide.LEFT, EdgeSide.RIGHT), EdgeSide.SELECTABLE)
        assertEquals(listOf(HudMode.COMPACT, HudMode.STANDARD), HudMode.entries)
    }

    @Test
    fun swipePositionMovesPortraitHandleAndHudWithoutLeavingInsets() {
        val top = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            swipePosition = SwipePosition.TOP, handleThickness = HandleThickness.WIDE
        )
        val center = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            swipePosition = SwipePosition.CENTER, handleThickness = HandleThickness.STANDARD
        )
        val bottom = OrientationPositionCalculator.calculateHandleRect(
            portraitBounds, density = 3f, mode = HudMode.STANDARD, edgeSide = EdgeSide.RIGHT,
            swipePosition = SwipePosition.BOTTOM, handleThickness = HandleThickness.THIN
        )

        assertTrue("Top must sit above Center", top.offsetY < center.offsetY)
        assertTrue("Bottom must sit below Center", bottom.offsetY > center.offsetY)
        assertEquals(108, top.width)    // 36dp * 3
        assertEquals(66, center.width)  // 22dp * 3
        assertEquals(42, bottom.width)  // 14dp * 3
    }

    @Test
    fun landscapeAlwaysAutoCentersAndSpriteReservesExactExtraHeight() {
        val withoutSprite = OrientationPositionCalculator.calculateHudRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP,
            hudShape = HudShape.HORIZONTAL_BAR, swipePosition = SwipePosition.TOP,
            includeSoundSprite = false
        )
        val withSprite = OrientationPositionCalculator.calculateHudRect(
            landscapeBounds, density = 2f, mode = HudMode.STANDARD, edgeSide = EdgeSide.TOP,
            hudShape = HudShape.HORIZONTAL_BAR, swipePosition = SwipePosition.BOTTOM,
            includeSoundSprite = true
        )

        assertEquals(withoutSprite.offsetX, withSprite.offsetX)
        val expectedExtraPx = (OrientationPositionCalculator.SOUND_SPRITE_EXTRA_HEIGHT_DP * 2f).toInt()
        assertEquals(withoutSprite.height + expectedExtraPx, withSprite.height)
    }
}
