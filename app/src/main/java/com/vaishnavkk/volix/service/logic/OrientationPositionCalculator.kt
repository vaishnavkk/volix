package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.VolumeStyle
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HudShape {
    VERTICAL_BAR,
    HORIZONTAL_BAR
}

enum class DisplayRotation {
    ROTATION_0,   // Upright portrait
    ROTATION_90,  // Landscape (camera on left / 90° CCW)
    ROTATION_180, // Upside-down portrait
    ROTATION_270  // Landscape (camera on right / 90° CW)
}

enum class OverlayAnchor {
    LEFT_TOP,
    RIGHT_TOP,
    TOP_LEFT,
    BOTTOM_LEFT
}

data class EffectiveEdgeLayout(
    val edgeSide: EdgeSide,
    val barRotationDegrees: Float,
    val increaseOnPositiveDelta: Boolean,
    val isLandscape: Boolean,
    /** When true, the physical edge axis runs reversed on screen (180° / 270°). */
    val invertEdgeAxis: Boolean
)

data class ScreenBounds(
    val widthPx: Int,
    val heightPx: Int,
    val insetTopPx: Int = 0,
    val insetBottomPx: Int = 0,
    val insetLeftPx: Int = 0,
    val insetRightPx: Int = 0
) {
    val usableWidthPx: Int get() = (widthPx - insetLeftPx - insetRightPx).coerceAtLeast(1)
    val usableHeightPx: Int get() = (heightPx - insetTopPx - insetBottomPx).coerceAtLeast(1)
}

data class OverlayRect(
    val anchor: OverlayAnchor,
    val offsetX: Int,
    val offsetY: Int,
    val width: Int,
    val height: Int
)

/**
 * Pure Kotlin layout calculator computing tight WindowManager bounds with:
 * - Inward bezel inset (`HANDLE_EDGE_INSET_DP`) so the trigger handle is comfortable with screen guards
 * - Rigid-body relative edge position preservation across ROTATION_0 / 90 / 180 / 270
 *   (NO auto-recentering on rotation)
 * - Dedicated comfortable bounds for iOS (including morph shadow/stretch room), One UI, and Liquid Bar
 */
object OrientationPositionCalculator {

    const val MAX_EXCLUSION_HEIGHT_DP = 200f
    const val HANDLE_EDGE_INSET_DP = 6f
    const val DEFAULT_HANDLE_LENGTH_DP = 148f

    // Overlay pill dimensions (plus small breathing room for shadow & rubber-band stretch)
    const val DEFAULT_WINDOW_THICKNESS_DP = 72f
    const val DEFAULT_WINDOW_LENGTH_DP = 200f
    const val IOS_WINDOW_THICKNESS_DP = 82f
    const val IOS_WINDOW_LENGTH_DP = 192f

    const val ONE_UI_BAR_THICKNESS_DP = 74f
    const val ONE_UI_BAR_LENGTH_DP = 216f

    const val LIQUID_BAR_THICKNESS_DP = 72f
    const val LIQUID_BAR_LENGTH_DP = 220f

    const val EDGE_GAP_DP = 10f
    const val IOS_BULGE_THICKNESS_DP = 18f
    const val IOS_BULGE_LENGTH_DP = 132f

    // Vertical allowance reserved strictly above the pill when optional Buddy is enabled
    const val BUDDY_HEIGHT_DP = 32f
    const val BUDDY_GAP_DP = 6f
    const val BUDDY_EXTRA_HEIGHT_DP = BUDDY_HEIGHT_DP + BUDDY_GAP_DP

    const val DEFAULT_RELATIVE_EDGE_POSITION = 0.5f

    fun resolvePhysicalEdgeLayout(
        userEdgeSide: EdgeSide,
        rotation: DisplayRotation
    ): EffectiveEdgeLayout {
        val baseSide = if (userEdgeSide == EdgeSide.LEFT) EdgeSide.LEFT else EdgeSide.RIGHT
        return when (rotation) {
            DisplayRotation.ROTATION_0 -> EffectiveEdgeLayout(
                edgeSide = baseSide,
                barRotationDegrees = 0f,
                increaseOnPositiveDelta = false, // swipe UP increases volume
                isLandscape = false,
                invertEdgeAxis = false
            )

            DisplayRotation.ROTATION_180 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.LEFT else EdgeSide.RIGHT,
                barRotationDegrees = 180f,
                increaseOnPositiveDelta = true,
                isLandscape = false,
                invertEdgeAxis = true
            )

            DisplayRotation.ROTATION_90 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.TOP else EdgeSide.BOTTOM,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true, // swipe RIGHT increases along horizontal bar
                isLandscape = true,
                invertEdgeAxis = false
            )

            DisplayRotation.ROTATION_270 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.BOTTOM else EdgeSide.TOP,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true,
                isLandscape = true,
                invertEdgeAxis = true
            )
        }
    }

    fun resolveHudShape(barRotationDegrees: Float): HudShape =
        if (abs(barRotationDegrees) == 90f) HudShape.HORIZONTAL_BAR else HudShape.VERTICAL_BAR

    fun handleThicknessDp(thickness: HandleThickness = HandleThickness.STANDARD): Float =
        thickness.dp

    fun mapEdgeOffsetPx(
        edgeStartInsetPx: Int,
        usableEdgeSpanPx: Int,
        viewSpanAlongEdgePx: Int,
        relativeEdgePosition: Float,
        invertEdgeAxis: Boolean
    ): Int {
        val safeRel = if (relativeEdgePosition.isFinite()) {
            relativeEdgePosition.coerceIn(0f, 1f)
        } else {
            DEFAULT_RELATIVE_EDGE_POSITION
        }
        val effectiveRel = if (invertEdgeAxis) 1f - safeRel else safeRel
        val available = (usableEdgeSpanPx - viewSpanAlongEdgePx).coerceAtLeast(0)
        return edgeStartInsetPx + (available * effectiveRel).roundToInt()
    }

    fun resolveRelativeFromScreenOffset(
        screenCenterAlongEdgePx: Float,
        edgeStartInsetPx: Int,
        usableEdgeSpanPx: Int,
        viewSpanAlongEdgePx: Int,
        invertEdgeAxis: Boolean
    ): Float {
        val available = (usableEdgeSpanPx - viewSpanAlongEdgePx).coerceAtLeast(1).toFloat()
        val rawStart = screenCenterAlongEdgePx - viewSpanAlongEdgePx / 2f - edgeStartInsetPx
        val onScreenRel = (rawStart / available).coerceIn(0f, 1f)
        return if (invertEdgeAxis) 1f - onScreenRel else onScreenRel
    }

    fun calculateHandleRect(
        bounds: ScreenBounds,
        density: Float,
        edgeSide: EdgeSide,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val lengthPx = (DEFAULT_HANDLE_LENGTH_DP * safeDensity).roundToInt().coerceAtLeast(1)
        val thicknessPx = (handleThicknessDp(handleThickness) * safeDensity).roundToInt().coerceAtLeast(1)
        val bezelInsetPx = (HANDLE_EDGE_INSET_DP * safeDensity).roundToInt()

        return anchorToEdge(bounds, edgeSide, thicknessPx, lengthPx, bezelInsetPx, relativeEdgePosition, invertEdgeAxis)
    }

    fun calculateBulgeRect(
        bounds: ScreenBounds,
        density: Float,
        edgeSide: EdgeSide,
        relativeEdgePosition: Float = DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val lengthPx = (IOS_BULGE_LENGTH_DP * safeDensity).roundToInt().coerceAtLeast(1)
        val thicknessPx = (IOS_BULGE_THICKNESS_DP * safeDensity).roundToInt().coerceAtLeast(1)
        // Bezel bulge always hugs the extreme physical edge seamlessly (offset = 0).
        return anchorToEdge(bounds, edgeSide, thicknessPx, lengthPx, 0, relativeEdgePosition, invertEdgeAxis)
    }

    fun calculateHudRect(
        bounds: ScreenBounds,
        density: Float,
        style: VolumeStyle,
        edgeSide: EdgeSide,
        hudShape: HudShape,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false,
        includeBuddy: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val (baseThickDp, baseLenDp) = when (style) {
            VolumeStyle.DEFAULT -> DEFAULT_WINDOW_THICKNESS_DP to DEFAULT_WINDOW_LENGTH_DP
            VolumeStyle.IOS -> IOS_WINDOW_THICKNESS_DP to IOS_WINDOW_LENGTH_DP
            VolumeStyle.ONE_UI -> ONE_UI_BAR_THICKNESS_DP to ONE_UI_BAR_LENGTH_DP
            VolumeStyle.LIQUID_BAR -> LIQUID_BAR_THICKNESS_DP to LIQUID_BAR_LENGTH_DP
        }
        val bezelInsetPx = (HANDLE_EDGE_INSET_DP * safeDensity).roundToInt()
        val gapFromHandlePx = (EDGE_GAP_DP * safeDensity).roundToInt()
        val handleThickPx = (handleThicknessDp(handleThickness) * safeDensity).roundToInt()
        val bulgeClearance = if (style == VolumeStyle.IOS) (IOS_BULGE_THICKNESS_DP * 0.45f * safeDensity).roundToInt() else 0
        val edgeClearancePx = bezelInsetPx + handleThickPx + gapFromHandlePx + bulgeClearance
        val buddyExtraPx = if (includeBuddy) (BUDDY_EXTRA_HEIGHT_DP * safeDensity).roundToInt() else 0

        val (desiredW, desiredH) = when (hudShape) {
            HudShape.VERTICAL_BAR -> (baseThickDp * safeDensity).roundToInt() to ((baseLenDp * safeDensity).roundToInt() + buddyExtraPx)
            HudShape.HORIZONTAL_BAR -> (baseLenDp * safeDensity).roundToInt() to ((baseThickDp * safeDensity).roundToInt() + buddyExtraPx)
        }

        val hudWidth = desiredW.coerceIn(1, bounds.usableWidthPx)
        val hudHeight = desiredH.coerceIn(1, bounds.usableHeightPx)

        return when (edgeSide) {
            EdgeSide.LEFT -> {
                val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, hudHeight, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.LEFT_TOP,
                    offsetX = (bounds.insetLeftPx + edgeClearancePx)
                        .coerceAtMost((bounds.widthPx - bounds.insetRightPx - hudWidth).coerceAtLeast(0)),
                    offsetY = y,
                    width = hudWidth,
                    height = hudHeight
                )
            }

            EdgeSide.RIGHT -> {
                val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, hudHeight, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.RIGHT_TOP,
                    offsetX = (bounds.insetRightPx + edgeClearancePx)
                        .coerceAtMost((bounds.widthPx - bounds.insetLeftPx - hudWidth).coerceAtLeast(0)),
                    offsetY = y,
                    width = hudWidth,
                    height = hudHeight
                )
            }

            EdgeSide.TOP -> {
                val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, hudWidth, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.TOP_LEFT,
                    offsetX = x,
                    offsetY = (bounds.insetTopPx + edgeClearancePx)
                        .coerceAtMost((bounds.heightPx - bounds.insetBottomPx - hudHeight).coerceAtLeast(0)),
                    width = hudWidth,
                    height = hudHeight
                )
            }

            EdgeSide.BOTTOM -> {
                val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, hudWidth, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.BOTTOM_LEFT,
                    offsetX = x,
                    offsetY = (bounds.insetBottomPx + edgeClearancePx)
                        .coerceAtMost((bounds.heightPx - bounds.insetTopPx - hudHeight).coerceAtLeast(0)),
                    width = hudWidth,
                    height = hudHeight
                )
            }
        }
    }

    private fun anchorToEdge(
        bounds: ScreenBounds,
        edgeSide: EdgeSide,
        thicknessPx: Int,
        lengthPx: Int,
        edgeOffsetPx: Int,
        relativeEdgePosition: Float,
        invertEdgeAxis: Boolean
    ): OverlayRect = when (edgeSide) {
        EdgeSide.LEFT -> {
            val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
            val w = thicknessPx.coerceAtMost((bounds.usableWidthPx - edgeOffsetPx).coerceAtLeast(1))
            val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, h, relativeEdgePosition, invertEdgeAxis)
            OverlayRect(
                anchor = OverlayAnchor.LEFT_TOP,
                offsetX = (bounds.insetLeftPx + edgeOffsetPx).coerceAtMost((bounds.widthPx - bounds.insetRightPx - w).coerceAtLeast(0)),
                offsetY = y,
                width = w,
                height = h
            )
        }

        EdgeSide.RIGHT -> {
            val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
            val w = thicknessPx.coerceAtMost((bounds.usableWidthPx - edgeOffsetPx).coerceAtLeast(1))
            val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, h, relativeEdgePosition, invertEdgeAxis)
            OverlayRect(
                anchor = OverlayAnchor.RIGHT_TOP,
                offsetX = (bounds.insetRightPx + edgeOffsetPx).coerceAtMost((bounds.widthPx - bounds.insetLeftPx - w).coerceAtLeast(0)),
                offsetY = y,
                width = w,
                height = h
            )
        }

        EdgeSide.TOP -> {
            val w = lengthPx.coerceAtMost(bounds.usableWidthPx)
            val h = thicknessPx.coerceAtMost((bounds.usableHeightPx - edgeOffsetPx).coerceAtLeast(1))
            val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, w, relativeEdgePosition, invertEdgeAxis)
            OverlayRect(
                anchor = OverlayAnchor.TOP_LEFT,
                offsetX = x,
                offsetY = (bounds.insetTopPx + edgeOffsetPx).coerceAtMost((bounds.heightPx - bounds.insetBottomPx - h).coerceAtLeast(0)),
                width = w,
                height = h
            )
        }

        EdgeSide.BOTTOM -> {
            val w = lengthPx.coerceAtMost(bounds.usableWidthPx)
            val h = thicknessPx.coerceAtMost((bounds.usableHeightPx - edgeOffsetPx).coerceAtLeast(1))
            val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, w, relativeEdgePosition, invertEdgeAxis)
            OverlayRect(
                anchor = OverlayAnchor.BOTTOM_LEFT,
                offsetX = x,
                offsetY = (bounds.insetBottomPx + edgeOffsetPx).coerceAtMost((bounds.heightPx - bounds.insetTopPx - h).coerceAtLeast(0)),
                width = w,
                height = h
            )
        }
    }

    fun calculateSystemGestureExclusionRect(
        handleWidthPx: Int,
        handleHeightPx: Int,
        density: Float
    ): SimpleRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val safeW = handleWidthPx.coerceAtLeast(0)
        val safeH = handleHeightPx.coerceAtLeast(0)
        val maxExclusionPx = (MAX_EXCLUSION_HEIGHT_DP * safeDensity).roundToInt().coerceAtLeast(1)

        if (safeH <= maxExclusionPx) {
            return SimpleRect(x = 0, y = 0, width = safeW, height = safeH)
        }

        val topOffset = (safeH - maxExclusionPx) / 2
        return SimpleRect(
            x = 0,
            y = topOffset,
            width = safeW,
            height = maxExclusionPx
        )
    }
}

data class SimpleRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)
