package com.vaishnavkk.volix.service.logic

import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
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
 * - Inward bezel inset (`HANDLE_EDGE_INSET_DP`) so the trigger handle is not flush with the edge
 * - Rigid-body relative edge position preservation across ROTATION_0 / 90 / 180 / 270
 *   (NO auto-recentering to the middle on rotation)
 * - Compact / Standard tight bounding boxes with zero dead padding
 */
object OrientationPositionCalculator {

    const val MAX_EXCLUSION_HEIGHT_DP = 200f

    // Move trigger handle slightly inward away from the extreme screen bezel.
    const val HANDLE_EDGE_INSET_DP = 6f

    // Tight Compact mode dimensions
    const val COMPACT_HANDLE_LENGTH_DP = 120f
    const val COMPACT_HANDLE_THICKNESS_DP = 16f
    const val COMPACT_BAR_THICKNESS_DP = 56f
    const val COMPACT_BAR_LENGTH_DP = 178f
    const val COMPACT_SQUARE_DP = 96f
    const val COMPACT_EDGE_GAP_DP = 6f

    // Comfortable One UI-inspired Standard mode dimensions
    const val STANDARD_HANDLE_LENGTH_DP = 156f
    const val STANDARD_HANDLE_THICKNESS_DP = 22f
    const val STANDARD_BAR_THICKNESS_DP = 76f
    const val STANDARD_BAR_LENGTH_DP = 228f
    const val STANDARD_SQUARE_DP = 128f
    const val STANDARD_EDGE_GAP_DP = 8f

    // Vertical allowance reserved strictly above the pill when optional Buddy is enabled
    const val SPIRIT_BUDDY_HEIGHT_DP = 28f
    const val SPIRIT_BUDDY_GAP_DP = 6f
    const val SPIRIT_BUDDY_EXTRA_HEIGHT_DP = SPIRIT_BUDDY_HEIGHT_DP + SPIRIT_BUDDY_GAP_DP

    // Default relative edge position (0f = top end of physical edge, 1f = bottom end).
    const val DEFAULT_RELATIVE_EDGE_POSITION = 0.5f

    /**
     * Maps the user's physical Left / Right edge across all four display rotations while
     * recording whether the edge's physical coordinate runs inverted on screen so the
     * handle/bar stays locked at the exact same physical spot (no auto-recentering).
     */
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
                increaseOnPositiveDelta = true, // swipe DOWN increases volume
                isLandscape = false,
                invertEdgeAxis = true
            )

            // Landscape (camera on left / 90° CCW):
            // Physical top-right moves to top-left; physical top-left moves to bottom-left.
            DisplayRotation.ROTATION_90 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.TOP else EdgeSide.BOTTOM,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true, // swipe RIGHT increases along 90° CW bar
                isLandscape = true,
                invertEdgeAxis = false
            )

            // Landscape (camera on right / 90° CW):
            // Physical top-right moves to bottom-right; physical top-left moves to top-right.
            DisplayRotation.ROTATION_270 -> EffectiveEdgeLayout(
                edgeSide = if (baseSide == EdgeSide.RIGHT) EdgeSide.BOTTOM else EdgeSide.TOP,
                barRotationDegrees = 90f,
                increaseOnPositiveDelta = true, // swipe RIGHT increases along 90° CW bar
                isLandscape = true,
                invertEdgeAxis = true
            )
        }
    }

    fun resolveHudShape(
        presetSource: PresetSource,
        barRotationDegrees: Float
    ): HudShape = when (presetSource) {
        PresetSource.BUNDLED_SPEAKER,
        PresetSource.CUSTOM -> HudShape.SQUARE

        PresetSource.BUNDLED_WAVE,
        PresetSource.BUNDLED_SOUND_ASSISTANT,
        PresetSource.BUNDLED_LIQUID_BAR,
        PresetSource.BUNDLED_EQUALIZER,
        PresetSource.BUNDLED_NEON_PILL -> {
            if (abs(barRotationDegrees) == 90f) HudShape.HORIZONTAL_BAR else HudShape.VERTICAL_BAR
        }
    }

    /**
     * Speaker and custom animations always stay upright (0°); bar presets rotate 90° CW in landscape.
     */
    fun resolveContentRotationDegrees(
        presetSource: PresetSource,
        barRotationDegrees: Float
    ): Float = when (presetSource) {
        PresetSource.BUNDLED_SPEAKER,
        PresetSource.CUSTOM -> 0f
        else -> barRotationDegrees
    }

    fun handleThicknessDp(
        mode: HudMode,
        thickness: HandleThickness = HandleThickness.STANDARD
    ): Float = when (thickness) {
        HandleThickness.THIN -> HandleThickness.THIN.dp
        HandleThickness.WIDE -> HandleThickness.WIDE.dp
        HandleThickness.STANDARD -> if (mode == HudMode.COMPACT) COMPACT_HANDLE_THICKNESS_DP else STANDARD_HANDLE_THICKNESS_DP
    }

    fun handleLengthDp(mode: HudMode): Float =
        if (mode == HudMode.COMPACT) COMPACT_HANDLE_LENGTH_DP else STANDARD_HANDLE_LENGTH_DP

    /**
     * Maps a normalized physical edge fraction (`0f..1f`) onto the screen's axis without
     * auto-recentering when rotating between portrait and landscape.
     */
    fun mapEdgeOffsetPx(
        edgeStartInsetPx: Int,
        usableEdgeSpanPx: Int,
        viewSpanAlongEdgePx: Int,
        relativeEdgePosition: Float,
        invertEdgeAxis: Boolean
    ): Int {
        val safeRel = if (relativeEdgePosition.isFinite()) relativeEdgePosition.coerceIn(0f, 1f) else DEFAULT_RELATIVE_EDGE_POSITION
        val effectiveRel = if (invertEdgeAxis) 1f - safeRel else safeRel
        val available = (usableEdgeSpanPx - viewSpanAlongEdgePx).coerceAtLeast(0)
        return edgeStartInsetPx + (available * effectiveRel).roundToInt()
    }

    /**
     * Inverse of [mapEdgeOffsetPx], used when a user drags the handle along an edge so the
     * physical relative coordinate stays synchronized across subsequent rotations.
     */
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
        mode: HudMode,
        edgeSide: EdgeSide,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val lengthPx = (handleLengthDp(mode) * safeDensity).roundToInt().coerceAtLeast(1)
        val thicknessPx = (handleThicknessDp(mode, handleThickness) * safeDensity).roundToInt().coerceAtLeast(1)
        val bezelInsetPx = (HANDLE_EDGE_INSET_DP * safeDensity).roundToInt()

        return when (edgeSide) {
            EdgeSide.LEFT -> {
                val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
                val w = thicknessPx.coerceAtMost((bounds.usableWidthPx - bezelInsetPx).coerceAtLeast(1))
                val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, h, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.LEFT_TOP,
                    offsetX = (bounds.insetLeftPx + bezelInsetPx).coerceAtMost((bounds.widthPx - bounds.insetRightPx - w).coerceAtLeast(0)),
                    offsetY = y,
                    width = w,
                    height = h
                )
            }

            EdgeSide.RIGHT -> {
                val h = lengthPx.coerceAtMost(bounds.usableHeightPx)
                val w = thicknessPx.coerceAtMost((bounds.usableWidthPx - bezelInsetPx).coerceAtLeast(1))
                val y = mapEdgeOffsetPx(bounds.insetTopPx, bounds.usableHeightPx, h, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.RIGHT_TOP,
                    offsetX = (bounds.insetRightPx + bezelInsetPx).coerceAtMost((bounds.widthPx - bounds.insetLeftPx - w).coerceAtLeast(0)),
                    offsetY = y,
                    width = w,
                    height = h
                )
            }

            EdgeSide.TOP -> {
                val w = lengthPx.coerceAtMost(bounds.usableWidthPx)
                val h = thicknessPx.coerceAtMost((bounds.usableHeightPx - bezelInsetPx).coerceAtLeast(1))
                val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, w, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.TOP_LEFT,
                    offsetX = x,
                    offsetY = (bounds.insetTopPx + bezelInsetPx).coerceAtMost((bounds.heightPx - bounds.insetBottomPx - h).coerceAtLeast(0)),
                    width = w,
                    height = h
                )
            }

            EdgeSide.BOTTOM -> {
                val w = lengthPx.coerceAtMost(bounds.usableWidthPx)
                val h = thicknessPx.coerceAtMost((bounds.usableHeightPx - bezelInsetPx).coerceAtLeast(1))
                val x = mapEdgeOffsetPx(bounds.insetLeftPx, bounds.usableWidthPx, w, relativeEdgePosition, invertEdgeAxis)
                OverlayRect(
                    anchor = OverlayAnchor.BOTTOM_LEFT,
                    offsetX = x,
                    offsetY = (bounds.insetBottomPx + bezelInsetPx).coerceAtMost((bounds.heightPx - bounds.insetTopPx - h).coerceAtLeast(0)),
                    width = w,
                    height = h
                )
            }
        }
    }

    /**
     * Computes tight WindowManager bounds aligned cleanly with the inset trigger handle and
     * locked to [relativeEdgePosition] across all 4 display rotations (never auto-recentering).
     */
    fun calculateHudRect(
        bounds: ScreenBounds,
        density: Float,
        mode: HudMode,
        edgeSide: EdgeSide,
        hudShape: HudShape,
        handleThickness: HandleThickness = HandleThickness.STANDARD,
        relativeEdgePosition: Float = DEFAULT_RELATIVE_EDGE_POSITION,
        invertEdgeAxis: Boolean = false,
        includeSpiritBuddy: Boolean = false
    ): OverlayRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val isCompact = mode == HudMode.COMPACT
        val barThick = (if (isCompact) COMPACT_BAR_THICKNESS_DP else STANDARD_BAR_THICKNESS_DP) * safeDensity
        val barLen = (if (isCompact) COMPACT_BAR_LENGTH_DP else STANDARD_BAR_LENGTH_DP) * safeDensity
        val square = (if (isCompact) COMPACT_SQUARE_DP else STANDARD_SQUARE_DP) * safeDensity
        val bezelInsetPx = (HANDLE_EDGE_INSET_DP * safeDensity).roundToInt()
        val gapFromHandlePx = ((if (isCompact) COMPACT_EDGE_GAP_DP else STANDARD_EDGE_GAP_DP) * safeDensity).roundToInt()
        val handleThickPx = (handleThicknessDp(mode, handleThickness) * safeDensity).roundToInt()
        val edgeClearancePx = bezelInsetPx + handleThickPx + gapFromHandlePx
        val buddyExtraPx = if (includeSpiritBuddy) {
            (SPIRIT_BUDDY_EXTRA_HEIGHT_DP * safeDensity).roundToInt()
        } else {
            0
        }

        val (desiredW, desiredH) = when (hudShape) {
            HudShape.VERTICAL_BAR -> barThick.roundToInt() to (barLen.roundToInt() + buddyExtraPx)
            HudShape.HORIZONTAL_BAR -> barLen.roundToInt() to (barThick.roundToInt() + buddyExtraPx)
            HudShape.SQUARE -> square.roundToInt() to (square.roundToInt() + buddyExtraPx)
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

    /**
     * Returns a view-local exclusion rectangle capped at Android's 200dp per-edge
     * system gesture exclusion limit.
     */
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
