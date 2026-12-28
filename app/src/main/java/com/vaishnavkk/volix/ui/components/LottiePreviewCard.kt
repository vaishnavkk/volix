package com.vaishnavkk.volix.ui.components

import androidx.annotation.RawRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.compose.LottieAnimation
import com.vaishnavkk.volix.service.logic.HudShape
import kotlin.math.roundToInt

@Composable
fun LottiePreviewCard(
    presetName: String,
    @RawRes rawResId: Int?,
    isCustomSelected: Boolean,
    composition: LottieComposition?,
    hudShape: HudShape,
    barRotationDegrees: Float = 0f,
    useMaterialYouTint: Boolean,
    onUseMaterialYouTintChange: (Boolean) -> Unit,
    progress: Float,
    onProgressChange: (Float) -> Unit,
    onPreviewOnScreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = rememberVolumeTintPalette()
    val dynamicProperties = rememberVolumeLottieDynamicProperties(
        rawResId = rawResId,
        enabled = useMaterialYouTint,
        palette = palette,
    )
    val useDynamicCard = dynamicProperties != null
    val hudCardColor = if (useDynamicCard) {
        Color(palette.trackFill).copy(alpha = 0.91f)
    } else {
        Color(0xD9161925)
    }
    val hudBorderColor = if (useDynamicCard) {
        Color(palette.trackBorder).copy(alpha = 0.38f)
    } else {
        Color.White.copy(alpha = 0.20f)
    }
    val hudLabelColor = if (useDynamicCard) {
        Color(palette.ticks).copy(alpha = 0.76f)
    } else {
        Color(0xFFB8C0E0)
    }
    val hudValueColor = if (useDynamicCard) Color(palette.ticks) else Color.White

    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "previewProgress"
    )
    val haptic = LocalHapticFeedback.current
    var lastHapticBucket by remember { mutableIntStateOf((progress * 20f).roundToInt()) }

    val handleSliderChange: (Float) -> Unit = { raw ->
        val clamped = raw.coerceIn(0f, 1f)
        val bucket = (clamped * 20f).roundToInt()
        if (bucket != lastHapticBucket) {
            lastHapticBucket = bucket
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onProgressChange(clamped)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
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
                        text = if (hudShape == HudShape.HORIZONTAL_BAR) {
                            "$presetName • Horizontal"
                        } else {
                            presetName
                        },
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("Test", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Text(
                        text = "${(smoothProgress * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                // Keying on tint-active state recreates the LottieDrawable when switching
                // dynamicProperties from non-null -> null so GradientFillContent's shader
                // cache in lottie-compose 6.6.2 resets to original preset colors immediately.
                key(useDynamicCard) {
                    when (hudShape) {
                        HudShape.HORIZONTAL_BAR -> {
                            Row(
                                modifier = Modifier
                                    .size(width = 246.dp, height = 88.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(hudCardColor)
                                    .border(
                                        width = 1.dp,
                                        color = hudBorderColor,
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "MEDIA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hudLabelColor,
                                    fontWeight = FontWeight.Bold
                                )
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    LottieAnimation(
                                        composition = composition,
                                        progress = { smoothProgress.coerceIn(0f, 1f) },
                                        dynamicProperties = dynamicProperties,
                                        modifier = Modifier
                                            .requiredSize(width = maxHeight, height = maxWidth)
                                            .graphicsLayer { rotationZ = barRotationDegrees }
                                    )
                                }
                                Text(
                                    text = "${(smoothProgress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = hudValueColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        HudShape.VERTICAL_BAR -> {
                            Column(
                                modifier = Modifier
                                    .size(width = 96.dp, height = 216.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(hudCardColor)
                                    .border(
                                        width = 1.dp,
                                        color = hudBorderColor,
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "MEDIA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hudLabelColor,
                                    fontWeight = FontWeight.Bold
                                )
                                LottieAnimation(
                                    composition = composition,
                                    progress = { smoothProgress.coerceIn(0f, 1f) },
                                    dynamicProperties = dynamicProperties,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .graphicsLayer { rotationZ = barRotationDegrees }
                                )
                                Text(
                                    text = "${(smoothProgress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = hudValueColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        HudShape.SQUARE -> {
                            Column(
                                modifier = Modifier
                                    .size(156.dp)
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(hudCardColor)
                                    .border(
                                        width = 1.dp,
                                        color = hudBorderColor,
                                        shape = RoundedCornerShape(28.dp)
                                    )
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "MEDIA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = hudLabelColor,
                                    fontWeight = FontWeight.Bold
                                )
                                LottieAnimation(
                                    composition = composition,
                                    progress = { smoothProgress.coerceIn(0f, 1f) },
                                    dynamicProperties = dynamicProperties,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                                Text(
                                    text = "${(smoothProgress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = hudValueColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Slider(
                    value = progress,
                    onValueChange = handleSliderChange,
                    valueRange = 0f..1f
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { handleSliderChange(0f) },
                        modifier = Modifier.weight(1f)
                    ) { Text("0%") }
                    FilledTonalButton(
                        onClick = { handleSliderChange(0.5f) },
                        modifier = Modifier.weight(1f)
                    ) { Text("50%") }
                    FilledTonalButton(
                        onClick = { handleSliderChange(1f) },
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
                            "Applies to bundled presets only; custom files keep original colors"
                        } else {
                            "Match wallpaper colors (off uses original preset colors)"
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
