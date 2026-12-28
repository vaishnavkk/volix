package com.vaishnavkk.volix.ui.components

import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.service.LottieMaterialYouTinter
import com.vaishnavkk.volix.service.VolumeTintPalette

/**
 * Resolves the same Android 12+ system_* Material You palette used by the overlay Service,
 * re-evaluating automatically on dark/light mode or configuration changes.
 */
@Composable
fun rememberVolumeTintPalette(): VolumeTintPalette {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        VolumeTintPalette.fromMaterialYou(context)
    }
}

/**
 * Returns [LottieDynamicProperties] matching [LottieMaterialYouTinter] for the two bundled
 * presets when [enabled] is true, or `null` when disabled or for custom imported `.json`/`.lottie`
 * files so original colors stay intact.
 */
@Composable
fun rememberVolumeLottieDynamicProperties(
    @RawRes rawResId: Int?,
    enabled: Boolean = true,
    palette: VolumeTintPalette = rememberVolumeTintPalette(),
): LottieDynamicProperties? {
    if (!LottieMaterialYouTinter.shouldApplyDynamicTint(rawResId, enabled)) return null
    return when (rawResId) {
        R.raw.minimal_vertical_liquid_bar -> rememberLiquidBarDynamicProperties(palette)
        R.raw.pulsing_speaker_icon -> rememberPulsingSpeakerDynamicProperties(palette)
        else -> null
    }
}

@Composable
private fun rememberLiquidBarDynamicProperties(
    palette: VolumeTintPalette,
): LottieDynamicProperties {
    // Remember the 3-stop array by its component values so recompositions don't allocate
    // a new Array<Int> reference on every slider tick.
    val liquidGradient = remember(palette.liquidStart, palette.liquidMid, palette.liquidEnd) {
        arrayOf(palette.liquidStart, palette.liquidMid, palette.liquidEnd)
    }

    return rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.GRADIENT_COLOR,
            value = liquidGradient,
            "Liquid Fill", "FillBar", "LiquidGradient",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.crest,
            "Liquid Crest", "Meniscus", "CrestFill",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.bubble,
            "Rising Bubbles", "Bubble 1", "Fill1",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.bubble,
            "Rising Bubbles", "Bubble 2", "Fill2",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.bubble,
            "Rising Bubbles", "Bubble 3", "Fill3",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.ticks,
            "Scale Ticks", "Ticks", "TickFill",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.COLOR,
            value = palette.trackFill,
            "Track Background", "Track", "BgFill",
        ),
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = palette.trackBorder,
            "Track Background", "Track", "Border",
        ),
    )
}

@Composable
private fun rememberPulsingSpeakerDynamicProperties(
    palette: VolumeTintPalette,
): LottieDynamicProperties = rememberLottieDynamicProperties(
    rememberLottieDynamicProperty(
        LottieProperty.COLOR,
        "Speaker Body", "Cone", "Fill",
    ) { frameInfo ->
        LottieMaterialYouTinter.resolveSpeakerColor(
            progress = frameInfo.overallProgress,
            mutedColor = palette.speakerMuted,
            activeColor = palette.speakerActive,
            peakColor = palette.speakerPeak,
        )
    },
    rememberLottieDynamicProperty(
        LottieProperty.STROKE_COLOR,
        "Speaker Body", "Cone", "Outline",
    ) { frameInfo ->
        LottieMaterialYouTinter.resolveSpeakerColor(
            progress = frameInfo.overallProgress,
            mutedColor = palette.speakerMuted,
            activeColor = palette.speakerActive,
            peakColor = palette.speakerPeak,
        )
    },
    rememberLottieDynamicProperty(
        property = LottieProperty.STROKE_COLOR,
        value = palette.muteCross,
        "Mute Cross", "Cross", "CrossStroke",
    ),
    rememberLottieDynamicProperty(
        property = LottieProperty.STROKE_COLOR,
        value = palette.waveInner,
        "Wave 1 Inner", "Arc1", "Stroke1",
    ),
    rememberLottieDynamicProperty(
        property = LottieProperty.STROKE_COLOR,
        value = palette.waveMid,
        "Wave 2 Mid", "Arc2", "Stroke2",
    ),
    rememberLottieDynamicProperty(
        property = LottieProperty.STROKE_COLOR,
        value = palette.waveOuter,
        "Wave 3 Outer", "Arc3", "Stroke3",
    ),
)
