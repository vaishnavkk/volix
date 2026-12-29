package com.vaishnavkk.volix.ui.components

import androidx.annotation.RawRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.service.logic.HudShape
import com.vaishnavkk.volix.service.logic.OrientationPositionCalculator
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Zero-delay Live Preview card featuring unified pill glass clipping, optional playful blob
 * sound sprite, −/+ stepper buttons, snap markers, and explicit Compact / Standard toggles.
 */
@Composable
fun LottiePreviewCard(
    presetName: String,
    @RawRes rawResId: Int?,
    isCustomSelected: Boolean,
    composition: LottieComposition?,
    hudShape: HudShape,
    hudMode: HudMode,
    onHudModeChange: (HudMode) -> Unit,
    showSoundSprite: Boolean,
    onShowSoundSpriteChange: (Boolean) -> Unit,
    useMaterialYouTint: Boolean,
    onUseMaterialYouTintChange: (Boolean) -> Unit,
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onPreviewOnScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val palette = rememberVolumeTintPalette()
    val dynamicProperties = rememberVolumeLottieDynamicProperties(
        rawResId = rawResId,
        enabled = useMaterialYouTint,
        palette = palette,
    )
    val useDynamicCard = dynamicProperties != null
    val isLightDynamicGlass = !isDark && useDynamicCard

    val scrimColor = when {
        useDynamicCard -> Color(palette.trackFill).copy(alpha = if (isDark) 0.82f else 0.86f)
        isDark -> Color(0xD0121622)
        else -> Color(0xDAF0F4FC)
    }
    val accentTint = if (useDynamicCard) Color(palette.liquidEnd) else Color(0xFF48BCFF)
    val spriteBodyColor = if (useDynamicCard) Color(palette.liquidStart) else MaterialTheme.colorScheme.primary
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.58f else 0.86f),
            accentTint.copy(alpha = if (isDark) 0.30f else 0.38f),
            Color.White.copy(alpha = if (isDark) 0.36f else 0.64f)
        )
    )
    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.20f else 0.45f),
            Color.White.copy(alpha = if (isDark) 0.04f else 0.11f),
            Color.Transparent
        )
    )
    val textColor = if (isLightDynamicGlass) Color(0xFF121624) else Color.White
    val labelColor = if (isLightDynamicGlass) Color(0xFF262E46) else Color(0xFFECF2FF)
    val textShadow = Shadow(
        color = if (isLightDynamicGlass) Color.White.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.8f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    )

    val isCompact = hudMode == HudMode.COMPACT
    val barWidth = (if (isCompact) OrientationPositionCalculator.COMPACT_BAR_THICKNESS_DP else OrientationPositionCalculator.STANDARD_BAR_THICKNESS_DP).dp
    val barHeight = (if (isCompact) OrientationPositionCalculator.COMPACT_BAR_LENGTH_DP else OrientationPositionCalculator.STANDARD_BAR_LENGTH_DP).dp
    val squareSize = (if (isCompact) OrientationPositionCalculator.COMPACT_SQUARE_DP else OrientationPositionCalculator.STANDARD_SQUARE_DP).dp
    val labelSize = (if (isCompact) 7.5f else 9.5f).sp
    val valueSize = (if (isCompact) 10.5f else 13f).sp

    val clampedProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val haptic = LocalHapticFeedback.current
    var lastHapticBucket by remember { mutableIntStateOf((clampedProgress * 20f).roundToInt()) }

    val handleSliderChange: (Float) -> Unit = { raw ->
        val next = raw.coerceIn(0f, 1f)
        val bucket = (next * 20f).roundToInt()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onProgressChange(next)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Live Preview",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "$presetName • ${hudMode.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onPreviewOnScreen != null) {
                        OutlinedButton(
                            onClick = onPreviewOnScreen,
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text("Test", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text(
                        text = "${(clampedProgress * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Strictly 2 slider size options: Compact and Standard.
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                HudMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = hudMode == mode,
                        onClick = { onHudModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = HudMode.entries.size
                        ),
                        label = { Text(mode.label) }
                    )
                }
            }

            // Soft preview stage housing optional playful blob sprite above the unified glass pill.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.52f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showSoundSprite) {
                        PreviewSoundSprite(
                            progress = clampedProgress,
                            accentColor = spriteBodyColor,
                            mutedBg = MaterialTheme.colorScheme.surfaceVariant,
                            mutedInk = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(width = 34.dp, height = 28.dp)
                        )
                    }

                    key(useDynamicCard, rawResId) {
                        val pillModifier = if (hudShape == HudShape.SQUARE) {
                            Modifier.size(squareSize)
                        } else {
                            Modifier.size(width = barWidth, height = barHeight)
                        }
                        Box(
                            modifier = pillModifier
                                .clip(RoundedCornerShape(50))
                                .background(scrimColor)
                                .border(
                                    width = 1.25.dp,
                                    brush = rimBrush,
                                    shape = RoundedCornerShape(50)
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        horizontal = if (isCompact) 5.dp else 7.dp,
                                        vertical = if (isCompact) 8.dp else 11.dp
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 4.dp)
                            ) {
                                Text(
                                    text = "MEDIA",
                                    maxLines = 1,
                                    style = TextStyle(
                                        fontSize = labelSize,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (isCompact) 0.4.sp else 0.8.sp,
                                        color = labelColor,
                                        shadow = textShadow
                                    )
                                )
                                LottieAnimation(
                                    composition = composition,
                                    progress = { clampedProgress },
                                    dynamicProperties = dynamicProperties,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .graphicsLayer { rotationZ = 0f }
                                )
                                Text(
                                    text = "${(clampedProgress * 100f).roundToInt()}%",
                                    maxLines = 1,
                                    style = TextStyle(
                                        fontSize = valueSize,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor,
                                        shadow = textShadow
                                    )
                                )
                            }
                            // Inner liquid-glass sheen strictly clipped inside the unified pill outline.
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(sheenBrush)
                            )
                        }
                    }
                }
            }

            // Volume stepper + slider + 0/25/50/75/100 snap dots + quick preset pills.
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = { handleSliderChange(clampedProgress - 0.05f) },
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(
                            text = "−",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = clampedProgress,
                        onValueChange = handleSliderChange,
                        valueRange = 0f..1f,
                        steps = 3,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = { handleSliderChange(clampedProgress + 0.05f) },
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { handleSliderChange(0f) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("0%") }
                    FilledTonalButton(
                        onClick = { handleSliderChange(0.5f) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("50%") }
                    FilledTonalButton(
                        onClick = { handleSliderChange(1f) },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("100%") }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Sound sprite buddy",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Show optional playful blob above the volume bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = showSoundSprite,
                    onCheckedChange = onShowSoundSpriteChange
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Material You dynamic tint",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCustomSelected) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = if (isCustomSelected) {
                            "Applies to Standard Liquid Bar & Pulsing Speaker"
                        } else {
                            "Match wallpaper colors (off uses preset colors)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = useMaterialYouTint,
                    onCheckedChange = onUseMaterialYouTintChange,
                    enabled = !isCustomSelected
                )
            }
        }
    }
}

@Composable
private fun PreviewSoundSprite(
    progress: Float,
    accentColor: Color,
    mutedBg: Color,
    mutedInk: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val isMuted = progress <= 0.01f
        val baseH = min(h * 0.88f, w * 0.8f)
        val drawH = if (isMuted) baseH * 0.84f else baseH
        val drawW = (drawH * 1.2f).coerceAtMost(w * 0.96f)
        val cx = w / 2f
        val cy = h / 2f + if (isMuted) h * 0.06f else 0f

        drawRoundRect(
            color = if (isMuted) mutedBg else accentColor,
            topLeft = Offset(cx - drawW / 2f, cy - drawH / 2f),
            size = Size(drawW, drawH),
            cornerRadius = CornerRadius(drawH * 0.48f, drawH * 0.48f)
        )

        val eyeOffsetX = drawW * 0.21f
        val eyeY = cy - drawH * 0.05f
        val ink = if (isMuted) mutedInk else Color.White
        if (isMuted) {
            val ew = drawW * 0.12f
            val stroke = drawH * 0.09f
            drawLine(ink, Offset(cx - eyeOffsetX - ew / 2f, eyeY), Offset(cx - eyeOffsetX + ew / 2f, eyeY), stroke, StrokeCap.Round)
            drawLine(ink, Offset(cx + eyeOffsetX - ew / 2f, eyeY), Offset(cx + eyeOffsetX + ew / 2f, eyeY), stroke, StrokeCap.Round)
            drawLine(ink, Offset(cx - ew * 0.35f, cy + drawH * 0.18f), Offset(cx + ew * 0.35f, cy + drawH * 0.18f), stroke, StrokeCap.Round)
        } else {
            val eyeR = drawH * 0.095f
            drawCircle(ink, eyeR, Offset(cx - eyeOffsetX, eyeY))
            drawCircle(ink, eyeR, Offset(cx + eyeOffsetX, eyeY))
            drawCircle(ink.copy(alpha = 0.38f), drawH * 0.055f, Offset(cx - eyeOffsetX * 1.48f, eyeY + drawH * 0.16f))
            drawCircle(ink.copy(alpha = 0.38f), drawH * 0.055f, Offset(cx + eyeOffsetX * 1.48f, eyeY + drawH * 0.16f))
            drawCircle(ink, drawH * (0.045f + progress * 0.038f), Offset(cx, cy + drawH * 0.17f))
        }
    }
}
