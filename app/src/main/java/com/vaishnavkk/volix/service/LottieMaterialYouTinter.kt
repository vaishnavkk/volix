package com.vaishnavkk.volix.service

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.ColorInt
import androidx.annotation.RawRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieOnCompositionLoadedListener
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.model.KeyPath
import com.airbnb.lottie.value.LottieFrameInfo
import com.airbnb.lottie.value.LottieValueCallback
import com.vaishnavkk.volix.R
import java.util.WeakHashMap

/**
 * Resolved Material You color roles for both bundled Lottie volume presets.
 * Pass [fromMaterialYou] inside the overlay Service, or construct directly from
 * MaterialTheme.colorScheme.* (.toArgb()) inside Compose.
 */
data class VolumeTintPalette(
    @ColorInt val liquidStart: Int,
    @ColorInt val liquidMid: Int,
    @ColorInt val liquidEnd: Int,
    @ColorInt val crest: Int,
    @ColorInt val bubble: Int,
    @ColorInt val ticks: Int,
    @ColorInt val trackFill: Int,
    @ColorInt val trackBorder: Int,
    @ColorInt val speakerMuted: Int,
    @ColorInt val speakerActive: Int,
    @ColorInt val speakerPeak: Int,
    @ColorInt val waveInner: Int,
    @ColorInt val waveMid: Int,
    @ColorInt val waveOuter: Int,
    @ColorInt val muteCross: Int,
) {
    companion object {
        fun fromMaterialYou(context: Context): VolumeTintPalette {
            val isDark = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val primary = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_accent1_200)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_accent1_600)
                }
                val primarySoft = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_accent1_100)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_accent1_300)
                }
                val secondary = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_accent2_200)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_accent2_500)
                }
                val tertiary = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_accent3_200)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_accent3_600)
                }
                val surfaceTrack = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_neutral1_900)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_neutral1_100)
                }
                val neutralOutline = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_neutral2_600)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_neutral2_300)
                }
                val muted = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_neutral2_400)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_neutral2_500)
                }
                val onSurfaceTicks = if (isDark) {
                    ContextCompat.getColor(context, android.R.color.system_neutral1_100)
                } else {
                    ContextCompat.getColor(context, android.R.color.system_neutral1_800)
                }
                // system_error_* was added in API 34; use standard M3 error tones for API 31–33 compatibility.
                val errorRed = if (isDark) 0xFFF2B8B5.toInt() else 0xFFB3261E.toInt()

                return VolumeTintPalette(
                    liquidStart = primary,
                    liquidMid = ColorUtils.blendARGB(primary, tertiary, 0.5f),
                    liquidEnd = tertiary,
                    crest = primarySoft,
                    bubble = if (isDark) 0xFFFFFFFF.toInt() else surfaceTrack,
                    ticks = onSurfaceTicks,
                    trackFill = surfaceTrack,
                    trackBorder = neutralOutline,
                    speakerMuted = muted,
                    speakerActive = primary,
                    speakerPeak = primarySoft,
                    waveInner = primary,
                    waveMid = ColorUtils.blendARGB(primary, tertiary, 0.45f),
                    waveOuter = tertiary,
                    muteCross = errorRed,
                ).copy(
                    // Keep bubble/crest crisp even on light wallpaper themes.
                    bubble = ColorUtils.blendARGB(secondary, 0xFFFFFFFF.toInt(), 0.7f),
                )
            }

            // Material 3 baseline fallback for Android 8–11 (API 26–30)
            return if (isDark) {
                VolumeTintPalette(
                    liquidStart = 0xFFD0BCFF.toInt(),
                    liquidMid = 0xFF9ACBFF.toInt(),
                    liquidEnd = 0xFFEFB8C8.toInt(),
                    crest = 0xFFEADDFF.toInt(),
                    bubble = 0xFFFFFFFF.toInt(),
                    ticks = 0xFFE6E0E9.toInt(),
                    trackFill = 0xFF1D1B20.toInt(),
                    trackBorder = 0xFF938F99.toInt(),
                    speakerMuted = 0xFF938F99.toInt(),
                    speakerActive = 0xFFD0BCFF.toInt(),
                    speakerPeak = 0xFFEADDFF.toInt(),
                    waveInner = 0xFFD0BCFF.toInt(),
                    waveMid = 0xFFBAC3FF.toInt(),
                    waveOuter = 0xFFEFB8C8.toInt(),
                    muteCross = 0xFFF2B8B5.toInt(),
                )
            } else {
                VolumeTintPalette(
                    liquidStart = 0xFF6750A4.toInt(),
                    liquidMid = 0xFF4F6B9E.toInt(),
                    liquidEnd = 0xFF7D5260.toInt(),
                    crest = 0xFFEADDFF.toInt(),
                    bubble = 0xFFFFFFFF.toInt(),
                    ticks = 0xFF1D1B20.toInt(),
                    trackFill = 0xFFF3EDF7.toInt(),
                    trackBorder = 0xFF79747E.toInt(),
                    speakerMuted = 0xFF79747E.toInt(),
                    speakerActive = 0xFF6750A4.toInt(),
                    speakerPeak = 0xFF4F378B.toInt(),
                    waveInner = 0xFF6750A4.toInt(),
                    waveMid = 0xFF625B71.toInt(),
                    waveOuter = 0xFF7D5260.toInt(),
                    muteCross = 0xFFB3261E.toInt(),
                )
            }
        }
    }
}

/**
 * Applies dynamic Material You tinting via [LottieAnimationView.addValueCallback]
 * to the bundled `minimal_vertical_liquid_bar` and `pulsing_speaker_icon` presets.
 *
 * Call all methods on the main thread.
 */
object LottieMaterialYouTinter {

    // Tracks the active listener per view without holding strong references to destroyed views.
    private val activeListeners = WeakHashMap<LottieAnimationView, LottieOnCompositionLoadedListener>()

    /**
     * Loads a bundled raw preset, waits for its composition to resolve,
     * applies [palette], pauses playback, and jumps to [initialProgress].
     */
    fun loadAndTint(
        lottieView: LottieAnimationView,
        @RawRes rawResId: Int,
        palette: VolumeTintPalette = VolumeTintPalette.fromMaterialYou(lottieView.context),
        initialProgress: Float = lottieView.progress,
    ) {
        detach(lottieView)

        // Calling setAnimation first clears the old composition so the listener
        // only fires for the newly requested preset (even on memory-cache hits).
        lottieView.setAnimation(rawResId)

        val listener = LottieOnCompositionLoadedListener {
            applyTint(lottieView, rawResId, palette)
            lottieView.pauseAnimation()
            lottieView.progress = initialProgress.coerceIn(0f, 1f)
            lottieView.invalidate()
        }
        activeListeners[lottieView] = listener
        lottieView.addLottieOnCompositionLoadedListener(listener)
    }

    /**
     * Re-applies [palette] immediately to an already-loaded preset
     * (useful on dark/light theme flips or wallpaper changes inside onConfigurationChanged).
     */
    fun applyTint(
        lottieView: LottieAnimationView,
        @RawRes rawResId: Int,
        palette: VolumeTintPalette = VolumeTintPalette.fromMaterialYou(lottieView.context),
    ) {
        if (lottieView.composition == null) return

        when (rawResId) {
            R.raw.minimal_vertical_liquid_bar -> tintLiquidBar(lottieView, palette)
            R.raw.pulsing_speaker_icon -> tintPulsingSpeaker(lottieView, palette)
        }
        lottieView.invalidate()
    }

    /**
     * Removes any registered composition listener for [lottieView].
     * Call from Service.onDestroy() alongside WindowManager.removeView().
     */
    fun detach(lottieView: LottieAnimationView) {
        activeListeners.remove(lottieView)?.let { previous ->
            lottieView.removeLottieOnCompositionLoadedListener(previous)
        }
    }

    private fun tintLiquidBar(view: LottieAnimationView, p: VolumeTintPalette) {
        // 3-stop gradient matching "p": 3 inside minimal_vertical_liquid_bar.json
        val gradientCallback = LottieValueCallback<Array<Int>>(
            arrayOf(p.liquidStart, p.liquidMid, p.liquidEnd)
        )
        view.addValueCallback(
            KeyPath("Liquid Fill", "FillBar", "LiquidGradient"),
            LottieProperty.GRADIENT_COLOR,
            gradientCallback,
        )

        view.addValueCallback(
            KeyPath("Liquid Crest", "Meniscus", "CrestFill"),
            LottieProperty.COLOR,
            LottieValueCallback(p.crest),
        )
        view.addValueCallback(
            KeyPath("Rising Bubbles", "Bubble 1", "Fill1"),
            LottieProperty.COLOR,
            LottieValueCallback(p.bubble),
        )
        view.addValueCallback(
            KeyPath("Rising Bubbles", "Bubble 2", "Fill2"),
            LottieProperty.COLOR,
            LottieValueCallback(p.bubble),
        )
        view.addValueCallback(
            KeyPath("Rising Bubbles", "Bubble 3", "Fill3"),
            LottieProperty.COLOR,
            LottieValueCallback(p.bubble),
        )
        view.addValueCallback(
            KeyPath("Scale Ticks", "Ticks", "TickFill"),
            LottieProperty.COLOR,
            LottieValueCallback(p.ticks),
        )
        view.addValueCallback(
            KeyPath("Track Background", "Track", "BgFill"),
            LottieProperty.COLOR,
            LottieValueCallback(p.trackFill),
        )
        view.addValueCallback(
            KeyPath("Track Background", "Track", "Border"),
            LottieProperty.STROKE_COLOR,
            LottieValueCallback(p.trackBorder),
        )
    }

    private fun tintPulsingSpeaker(view: LottieAnimationView, p: VolumeTintPalette) {
        val speakerCallback = speakerTransitionCallback(
            mutedColor = p.speakerMuted,
            activeColor = p.speakerActive,
            peakColor = p.speakerPeak,
        )
        view.addValueCallback(
            KeyPath("Speaker Body", "Cone", "Fill"),
            LottieProperty.COLOR,
            speakerCallback,
        )
        view.addValueCallback(
            KeyPath("Speaker Body", "Cone", "Outline"),
            LottieProperty.STROKE_COLOR,
            speakerCallback,
        )
        view.addValueCallback(
            KeyPath("Mute Cross", "Cross", "CrossStroke"),
            LottieProperty.STROKE_COLOR,
            LottieValueCallback(p.muteCross),
        )
        view.addValueCallback(
            KeyPath("Wave 1 Inner", "Arc1", "Stroke1"),
            LottieProperty.STROKE_COLOR,
            LottieValueCallback(p.waveInner),
        )
        view.addValueCallback(
            KeyPath("Wave 2 Mid", "Arc2", "Stroke2"),
            LottieProperty.STROKE_COLOR,
            LottieValueCallback(p.waveMid),
        )
        view.addValueCallback(
            KeyPath("Wave 3 Outer", "Arc3", "Stroke3"),
            LottieProperty.STROKE_COLOR,
            LottieValueCallback(p.waveOuter),
        )
    }

    /**
     * Mirrors the speaker keyframe timeline:
     * - Frames 0..15 (progress 0.00..0.25): muted neutral -> active primary
     * - Frames 15..60 (progress 0.25..1.00): active primary -> peak highlight
     */
    @ColorInt
    internal fun resolveSpeakerColor(
        progress: Float,
        @ColorInt mutedColor: Int,
        @ColorInt activeColor: Int,
        @ColorInt peakColor: Int,
    ): Int {
        val clamped = progress.coerceIn(0f, 1f)
        return if (clamped <= 0.25f) {
            ColorUtils.blendARGB(mutedColor, activeColor, clamped / 0.25f)
        } else {
            val highMix = ((clamped - 0.25f) / 0.75f).coerceIn(0f, 1f)
            ColorUtils.blendARGB(activeColor, peakColor, highMix)
        }
    }

    private fun speakerTransitionCallback(
        @ColorInt mutedColor: Int,
        @ColorInt activeColor: Int,
        @ColorInt peakColor: Int,
    ): LottieValueCallback<Int> = object : LottieValueCallback<Int>() {
        override fun getValue(frameInfo: LottieFrameInfo<Int>): Int =
            resolveSpeakerColor(
                progress = frameInfo.overallProgress,
                mutedColor = mutedColor,
                activeColor = activeColor,
                peakColor = peakColor,
            )
    }
}
