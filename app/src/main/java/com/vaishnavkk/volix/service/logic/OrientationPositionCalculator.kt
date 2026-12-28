package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudPosition
import com.vaishnavkk.volix.data.model.OrientationProfile
import com.vaishnavkk.volix.data.model.PresetSource
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HudShape {
    SQUARE,
    VERTICAL_BAR,
    HORIZONTAL_BAR
}

enum class DisplayRotation {
    ROTATION_0,   // Upright portrait
    ROTATION_90,  // Phone rotated 90° counter-clockwise (camera on left)
    ROTATION_180, // Upside-down portrait
    ROTATION_270  // Phone rotated 90° clockwise (camera on right)
}

data class EffectiveEdgeLayout(
    val edgeSide: EdgeSide,
    val positionPercent: Float,
    val barRotationDegrees: Float,
    val increaseOnPositiveDelta: Boolean,
    val isLandscape: Boolean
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
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

/**
 * Pure Kotlin layout calculator for the edge trigger handle, rigid-body screen rotation,
 * Android 10+ system gesture exclusion rect (capped at 200dp height), and the floating bar.
 */
object OrientationPositionCalculator {

    const val MAX_EXCLUSION_HEIGHT_DP = 200f
    private const val HUD_EDGE_MARGIN_DP = 20f

    private const val VERTICAL_BAR_WIDTH_RATIO = 0.64f
    private const val VERTICAL_BAR_HEIGHT_RATIO = 1.50f
    private const val MIN_VERTICAL_BAR_WIDTH_DP = 88f

    private const val HORIZONTAL_BAR_WIDTH_RATIO = 1.65f
    private const val HORIZONTAL_BAR_HEIGHT_RATIO = 0.60f
    private const val MIN_HORIZONTAL_BAR_HEIGHT_DP = 76f

    /**
     * Maps the user's single portrait edge preference onto the active physical screen edge
     * as the device rotates clockwise or counter-clockwise.
     *
     * In landscape ([DisplayRotation.ROTATION_90] and [DisplayRotation.ROTATION_270]),
     * the slider handle is always centered along its edge (`positionPercent = 0.5f`).
     */
    fun resolvePhysicalEdgeLayout(
        userEdgeSide: EdgeSide,
        userPositionPercent: Float,
        rotation: DisplayRotation
    ): EffectiveEdgeLayout {
        val clampedPos = userPositionPercent.coerceIn(0f, 1f)
        return when (rotation) {
            DisplayRotation.ROTATION_0 -> when (userEdgeSide) {
                EdgeSide.RIGHT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.RIGHT,
                    positionPercent = clampedPos,
                    barRotationDegrees = 0f,
                    increaseOnPositiveDelta = false,
                    isLandscape = false
                )

                EdgeSide.LEFT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.LEFT,
                    positionPercent = clampedPos,
                    barRotationDegrees = 0f,
                    increaseOnPositiveDelta = false,
                    isLandscape = false
                )

                EdgeSide.TOP -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.TOP,
                    positionPercent = clampedPos,
                    barRotationDegrees = 90f,
                    increaseOnPositiveDelta = true,
                    isLandscape = false
                )

                EdgeSide.BOTTOM -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.BOTTOM,
                    positionPercent = clampedPos,
                    barRotationDegrees = 90f,
                    increaseOnPositiveDelta = true,
                    isLandscape = false
                )
            }

            // Phone rotated 90° clockwise (top/camera on RIGHT of screen)
            DisplayRotation.ROTATION_270 -> when (userEdgeSide) {
                EdgeSide.RIGHT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.BOTTOM,
                    positionPercent = 0.5f,
                    barRotationDegrees = 90f,
                    increaseOnPositiveDelta = true,
                    isLandscape = true
                )

                EdgeSide.LEFT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.TOP,
                    positionPercent = 0.5f,
                    barRotationDegrees = 90f,
                    increaseOnPositiveDelta = true,
                    isLandscape = true
                )

                EdgeSide.TOP -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.RIGHT,
                    positionPercent = 0.5f,
                    barRotationDegrees = 180f,
                    increaseOnPositiveDelta = true,
                    isLandscape = true
                )

                EdgeSide.BOTTOM -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.LEFT,
                    positionPercent = 0.5f,
                    barRotationDegrees = 180f,
                    increaseOnPositiveDelta = true,
                    isLandscape = true
                )
            }

            // Phone rotated 90° counter-clockwise (top/camera on LEFT of screen)
            DisplayRotation.ROTATION_90 -> when (userEdgeSide) {
                EdgeSide.RIGHT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.TOP,
                    positionPercent = 0.5f,
                    barRotationDegrees = -90f,
                    increaseOnPositiveDelta = false,
                    isLandscape = true
                )

                EdgeSide.LEFT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.BOTTOM,
                    positionPercent = 0.5f,
                    barRotationDegrees = -90f,
                    increaseOnPositiveDelta = false,
                    isLandscape = true
                )

                EdgeSide.TOP -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.LEFT,
                    positionPercent = 0.5f,
                    barRotationDegrees = 0f,
                    increaseOnPositiveDelta = false,
                    isLandscape = true
                )

                EdgeSide.BOTTOM -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.RIGHT,
                    positionPercent = 0.5f,
                    barRotationDegrees = 0f,
                    increaseOnPositiveDelta = false,
                    isLandscape = true
                )
            }

            // Upside-down portrait
            DisplayRotation.ROTATION_180 -> when (userEdgeSide) {
                EdgeSide.RIGHT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.LEFT,
                    positionPercent = 1f - clampedPos,
                    barRotationDegrees = 180f,
                    increaseOnPositiveDelta = true,
                    isLandscape = false
                )

                EdgeSide.LEFT -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.RIGHT,
                    positionPercent = 1f - clampedPos,
                    barRotationDegrees = 180f,
                    increaseOnPositiveDelta = true,
                    isLandscape = false
                )

                EdgeSide.TOP -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.BOTTOM,
                    positionPercent = 1f - clampedPos,
                    barRotationDegrees = -90f,
                    increaseOnPositiveDelta = false,
                    isLandscape = false
                )

                EdgeSide.BOTTOM -> EffectiveEdgeLayout(
                    edgeSide = EdgeSide.TOP,
                    positionPercent = 1f - clampedPos,
                    barRotationDegrees = -90f,
                    increaseOnPositiveDelta = false,
                    isLandscape = false
                )
            }
        }
    }

    fun resolveHudShape(
        presetSource: PresetSource,
        isLandscape: Boolean,
        edgeSide: EdgeSide
    ): HudShape {
        return when (presetSource) {
            PresetSource.BUNDLED_LIQUID_BAR -> {
                if (edgeSide == EdgeSide.TOP || edgeSide == EdgeSide.BOTTOM) {
                    HudShape.HORIZONTAL_BAR
                } else {
                    HudShape.VERTICAL_BAR
                }
            }

            PresetSource.BUNDLED_SPEAKER,
            PresetSource.CUSTOM -> HudShape.SQUARE
        }
    }

    fun resolveHudShapeForRotation(
        presetSource: PresetSource,
        barRotationDegrees: Float
    ): HudShape {
        return when (presetSource) {
            PresetSource.BUNDLED_LIQUID_BAR -> {
                val isHorizontal = abs(barRotationDegrees) == 90f
                if (isHorizontal) HudShape.HORIZONTAL_BAR else HudShape.VERTICAL_BAR
            }

            PresetSource.BUNDLED_SPEAKER,
            PresetSource.CUSTOM -> HudShape.SQUARE
        }
    }

    fun calculateHandleRect(
        bounds: ScreenBounds,
        density: Float,
        profile: OrientationProfile
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val p = profile.sanitized()
        val lengthPx = (p.handleLengthDp * safeDensity).roundToInt().coerceAtLeast(1)
        val thicknessPx = (p.handleThicknessDp * safeDensity).roundToInt().coerceAtLeast(1)

        return when (p.edgeSide) {
            EdgeSide.LEFT -> {
                val height = lengthPx.coerceAtMost(bounds.usableHeightPx)
                val maxTravel = (bounds.usableHeightPx - height).coerceAtLeast(0)
                val y = bounds.insetTopPx + (maxTravel * p.positionPercent).roundToInt()
                OverlayRect(
                    x = bounds.insetLeftPx,
                    y = y,
                    width = thicknessPx.coerceAtMost(bounds.usableWidthPx),
                    height = height
                )
            }

            EdgeSide.RIGHT -> {
                val width = thicknessPx.coerceAtMost(bounds.usableWidthPx)
                val height = lengthPx.coerceAtMost(bounds.usableHeightPx)
                val maxTravel = (bounds.usableHeightPx - height).coerceAtLeast(0)
                val y = bounds.insetTopPx + (maxTravel * p.positionPercent).roundToInt()
                val x = (bounds.widthPx - bounds.insetRightPx - width).coerceAtLeast(bounds.insetLeftPx)
                OverlayRect(
                    x = x,
                    y = y,
                    width = width,
                    height = height
                )
            }

            EdgeSide.TOP -> {
                val width = lengthPx.coerceAtMost(bounds.usableWidthPx)
                val height = thicknessPx.coerceAtMost(bounds.usableHeightPx)
                val maxTravel = (bounds.usableWidthPx - width).coerceAtLeast(0)
                val x = bounds.insetLeftPx + (maxTravel * p.positionPercent).roundToInt()
                OverlayRect(
                    x = x,
                    y = bounds.insetTopPx,
                    width = width,
                    height = height
                )
            }

            EdgeSide.BOTTOM -> {
                val width = lengthPx.coerceAtMost(bounds.usableWidthPx)
                val height = thicknessPx.coerceAtMost(bounds.usableHeightPx)
                val maxTravel = (bounds.usableWidthPx - width).coerceAtLeast(0)
                val x = bounds.insetLeftPx + (maxTravel * p.positionPercent).roundToInt()
                val y = (bounds.heightPx - bounds.insetBottomPx - height).coerceAtLeast(bounds.insetTopPx)
                OverlayRect(
                    x = x,
                    y = y,
                    width = width,
                    height = height
                )
            }
        }
    }

    /**
     * Returns a view-local exclusion rectangle whose height never exceeds Android's
     * 200dp per-edge system gesture exclusion cap.
     */
    fun calculateSystemGestureExclusionRect(
        handleWidthPx: Int,
        handleHeightPx: Int,
        density: Float
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val safeW = handleWidthPx.coerceAtLeast(0)
        val safeH = handleHeightPx.coerceAtLeast(0)
        val maxExclusionPx = (MAX_EXCLUSION_HEIGHT_DP * safeDensity).roundToInt().coerceAtLeast(1)

        if (safeH <= maxExclusionPx) {
            return OverlayRect(x = 0, y = 0, width = safeW, height = safeH)
        }

        val topOffset = (safeH - maxExclusionPx) / 2
        return OverlayRect(
            x = 0,
            y = topOffset,
            width = safeW,
            height = maxExclusionPx
        )
    }

    fun calculateHudRect(
        bounds: ScreenBounds,
        density: Float,
        profile: OrientationProfile,
        hudShape: HudShape = HudShape.SQUARE,
        hudScale: Float = 1.0f
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val safeScale = hudScale.coerceIn(
            com.vaishnavkk.volix.data.model.OverlaySettings.MIN_HUD_SCALE,
            com.vaishnavkk.volix.data.model.OverlaySettings.MAX_HUD_SCALE
        )
        val p = profile.sanitized()
        val marginPx = (HUD_EDGE_MARGIN_DP * safeDensity).roundToInt()

        val (baseW, baseH) = when (hudShape) {
            HudShape.SQUARE -> {
                val size = p.hudSizeDp * safeDensity
                size to size
            }

            HudShape.VERTICAL_BAR -> {
                val minW = MIN_VERTICAL_BAR_WIDTH_DP * safeDensity
                val w = (p.hudSizeDp * VERTICAL_BAR_WIDTH_RATIO * safeDensity).coerceAtLeast(minW)
                val h = p.hudSizeDp * VERTICAL_BAR_HEIGHT_RATIO * safeDensity
                w to h
            }

            HudShape.HORIZONTAL_BAR -> {
                val minH = MIN_HORIZONTAL_BAR_HEIGHT_DP * safeDensity
                val w = p.hudSizeDp * HORIZONTAL_BAR_WIDTH_RATIO * safeDensity
                val h = (p.hudSizeDp * HORIZONTAL_BAR_HEIGHT_RATIO * safeDensity).coerceAtLeast(minH)
                w to h
            }
        }

        val desiredW = (baseW * safeScale).roundToInt()
        val desiredH = (baseH * safeScale).roundToInt()

        val hudWidth = desiredW.coerceIn(1, bounds.usableWidthPx)
        val hudHeight = desiredH.coerceIn(1, bounds.usableHeightPx)

        val centerX = bounds.insetLeftPx + (bounds.usableWidthPx - hudWidth) / 2
        val centerY = bounds.insetTopPx + (bounds.usableHeightPx - hudHeight) / 2
        val minX = bounds.insetLeftPx
        val maxX = (bounds.widthPx - bounds.insetRightPx - hudWidth).coerceAtLeast(minX)
        val minY = bounds.insetTopPx
        val maxY = (bounds.heightPx - bounds.insetBottomPx - hudHeight).coerceAtLeast(minY)

        val (x, y) = when (p.hudPosition) {
            HudPosition.CENTER -> centerX to centerY
            HudPosition.TOP_CENTER -> centerX to (bounds.insetTopPx + marginPx).coerceIn(minY, maxY)
            HudPosition.BOTTOM_CENTER -> centerX to (bounds.heightPx - bounds.insetBottomPx - hudHeight - marginPx).coerceIn(minY, maxY)
            HudPosition.NEAR_EDGE -> {
                val handle = calculateHandleRect(bounds, safeDensity, p)
                when (p.edgeSide) {
                    EdgeSide.LEFT -> {
                        val hx = (handle.x + handle.width + marginPx).coerceIn(minX, maxX)
                        val hy = (handle.y + (handle.height - hudHeight) / 2).coerceIn(minY, maxY)
                        hx to hy
                    }

                    EdgeSide.RIGHT -> {
                        val hx = (handle.x - hudWidth - marginPx).coerceIn(minX, maxX)
                        val hy = (handle.y + (handle.height - hudHeight) / 2).coerceIn(minY, maxY)
                        hx to hy
                    }

                    EdgeSide.TOP -> {
                        val hx = (handle.x + (handle.width - hudWidth) / 2).coerceIn(minX, maxX)
                        val hy = (handle.y + handle.height + marginPx).coerceIn(minY, maxY)
                        hx to hy
                    }

                    EdgeSide.BOTTOM -> {
                        val hx = (handle.x + (handle.width - hudWidth) / 2).coerceIn(minX, maxX)
                        val hy = (handle.y - hudHeight - marginPx).coerceIn(minY, maxY)
                        hx to hy
                    }
                }
            }
        }

        return OverlayRect(x = x, y = y, width = hudWidth, height = hudHeight)
    }
}
