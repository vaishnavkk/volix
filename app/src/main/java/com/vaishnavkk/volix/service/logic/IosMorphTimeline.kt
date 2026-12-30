package com.vaishnavkk.volix.service.logic

/**
 * Pure Kotlin timing & interpolation curve matching current-gen iOS volume slider physics:
 * - On trigger/press: pure black edge bezel bulge swells out smoothly (`BULGE_IN_MS`).
 * - Pill enters wide-open showing the speaker icon + full rounded capsule.
 * - After [WIDE_HOLD_MS] of continuous volume adjustment, pill smoothly narrows to a slim bar
 *   while cross-fading the speaker icon out cleanly.
 * - On release: bezel bulge retracts smoothly and pill widens back on next open.
 */
object IosMorphTimeline {

    const val WIDE_HOLD_MS = 420L
    const val NARROW_DURATION_MS = 280L
    const val BULGE_IN_MS = 140L
    const val BULGE_OUT_MS = 240L

    const val WIDE_THICKNESS_DP = 64f
    const val NARROW_THICKNESS_DP = 26f
    const val WIDE_LENGTH_DP = 158f
    const val NARROW_LENGTH_DP = 172f

    data class Frame(
        /** 0f = fully wide open, 1f = fully narrow slim bar */
        val narrowFraction: Float,
        /** Current rendered cross-axis thickness in dp */
        val thicknessDp: Float,
        /** Current rendered primary-axis length in dp */
        val lengthDp: Float,
        /** 1f = speaker icon crisp, 0f = faded out during narrow state */
        val iconAlpha: Float
    )

    fun evaluate(elapsedSinceOpenMs: Long, isDragging: Boolean): Frame {
        val rawNarrow = if (!isDragging || elapsedSinceOpenMs <= WIDE_HOLD_MS) {
            0f
        } else {
            ((elapsedSinceOpenMs - WIDE_HOLD_MS).toFloat() / NARROW_DURATION_MS.toFloat())
                .coerceIn(0f, 1f)
        }
        val eased = easeOutCubic(rawNarrow)
        val thickness = lerp(WIDE_THICKNESS_DP, NARROW_THICKNESS_DP, eased)
        val length = lerp(WIDE_LENGTH_DP, NARROW_LENGTH_DP, eased)
        // Fade the speaker icon out gracefully during the first 60% of the narrow morph.
        val iconAlpha = (1f - (eased / 0.6f)).coerceIn(0f, 1f)
        return Frame(
            narrowFraction = eased,
            thicknessDp = thickness,
            lengthDp = length,
            iconAlpha = iconAlpha
        )
    }

    /**
     * Smooth ease-out curve for crisp zero-bounce settling.
     */
    fun easeOutCubic(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        val inv = 1f - clamped
        return 1f - inv * inv * inv
    }

    /**
     * Gentle iOS-like rubber-band stretch factor when the user tries to scrub past 0% or 100%.
     * Returns value in `-1f..1f` (`-1f` = pulling down past 0%, `+1f` = pulling up past 100%).
     */
    fun rubberBandOverscroll(rawUnclampedFraction: Float): Float = when {
        rawUnclampedFraction < 0f -> {
            val over = (-rawUnclampedFraction).coerceAtMost(0.6f)
            -(over / (over + 0.35f)).coerceIn(0f, 1f)
        }
        rawUnclampedFraction > 1f -> {
            val over = (rawUnclampedFraction - 1f).coerceAtMost(0.6f)
            (over / (over + 0.35f)).coerceIn(0f, 1f)
        }
        else -> 0f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
