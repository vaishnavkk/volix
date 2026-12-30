package com.vaishnavkk.volix.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.vaishnavkk.volix.R
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.VolumeStyle
import com.vaishnavkk.volix.service.BezelBulgeView
import com.vaishnavkk.volix.service.IosVolumeSliderView
import com.vaishnavkk.volix.service.OneUiVolumeSliderView
import com.vaishnavkk.volix.service.SoundSpriteView
import kotlin.math.roundToInt

/**
 * Decluttered interactive style selector showcasing:
 * - **System** (uses Android's native volume slider directly)
 * - **iOS** (elastic black bezel bulge + wide-to-narrow morph)
 * - **One UI** (frosted shell + slim Signal Orange track + round knob + badge)
 * - **Liquid** (Signal Orange Lottie liquid fill)
 */
@Composable
fun StyleSelectorCard(
    selectedStyle: VolumeStyle,
    showBuddy: Boolean,
    onStyleChange: (VolumeStyle) -> Unit,
    onShowBuddyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var previewLevel by remember { mutableFloatStateOf(0.64f) }
    var iosTriggerToken by remember { mutableIntStateOf(0) }
    val isSystemStyle = selectedStyle == VolumeStyle.DEFAULT
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val mutedBgArgb = (if (isDark) Color(0xFF27272A) else Color(0xFFE4E4E7)).toArgb()
    val mutedInkArgb = (if (isDark) Color(0xFFA1A1AA) else Color(0xFF3F3F46)).toArgb()

    VolixCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Style",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = selectedStyle == VolumeStyle.IOS,
                    enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.55f), initialScale = 0.85f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.85f)
                ) {
                    TextButton(onClick = { iosTriggerToken++ }) {
                        Text(
                            text = "Bulge",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (!isSystemStyle) {
                    Text(
                        text = "${(previewLevel * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isSystemStyle) 132.dp else 232.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInput(selectedStyle) {
                    if (isSystemStyle) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = {
                            if (selectedStyle == VolumeStyle.IOS) iosTriggerToken++
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        previewLevel = (previewLevel - dragAmount / 240f).coerceIn(0f, 1f)
                    }
                }
        ) {
            if (selectedStyle == VolumeStyle.IOS) {
                AndroidView(
                    factory = { ctx ->
                        BezelBulgeView(ctx).apply {
                            edgeSide = EdgeSide.RIGHT
                            tag = 0
                        }
                    },
                    update = { view ->
                        val lastToken = view.tag as? Int ?: 0
                        if (iosTriggerToken != lastToken) {
                            view.tag = iosTriggerToken
                            view.swellIn()
                            view.postDelayed({ view.meltOut() }, 1050L)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(20.dp)
                        .height(140.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedVisibility(
                    visible = showBuddy && !isSystemStyle,
                    enter = expandVertically(spring(dampingRatio = 0.6f)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                ) {
                    AndroidView(
                        factory = { ctx -> SoundSpriteView(ctx) },
                        update = { view ->
                            view.applyTheme(primaryArgb, mutedBgArgb, mutedInkArgb)
                            view.updateVolume(previewLevel)
                        },
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .size(width = 48.dp, height = 36.dp)
                    )
                }

                AnimatedContent(
                    targetState = selectedStyle,
                    transitionSpec = {
                        (fadeIn(tween(200)) + scaleIn(
                            initialScale = 0.86f,
                            animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium)
                        )).togetherWith(
                            fadeOut(tween(130)) + scaleOut(targetScale = 0.90f, animationSpec = tween(130))
                        )
                    },
                    label = "sliderStyleTransition"
                ) { style ->
                    when (style) {
                        VolumeStyle.DEFAULT -> {
                            val iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Canvas(modifier = Modifier.size(30.dp)) {
                                    val w = size.width
                                    val h = size.height
                                    val cone = Path().apply {
                                        moveTo(w * 0.16f, h * 0.38f)
                                        lineTo(w * 0.34f, h * 0.38f)
                                        lineTo(w * 0.56f, h * 0.18f)
                                        lineTo(w * 0.56f, h * 0.82f)
                                        lineTo(w * 0.34f, h * 0.62f)
                                        lineTo(w * 0.16f, h * 0.62f)
                                        close()
                                    }
                                    drawPath(cone, color = iconTint)
                                    val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
                                    drawArc(
                                        color = iconTint,
                                        startAngle = -42f,
                                        sweepAngle = 84f,
                                        useCenter = false,
                                        topLeft = Offset(w * 0.48f, h * 0.30f),
                                        size = Size(w * 0.24f, h * 0.40f),
                                        style = stroke
                                    )
                                    drawArc(
                                        color = iconTint,
                                        startAngle = -44f,
                                        sweepAngle = 88f,
                                        useCenter = false,
                                        topLeft = Offset(w * 0.52f, h * 0.17f),
                                        size = Size(w * 0.36f, h * 0.66f),
                                        style = stroke
                                    )
                                }
                                Text(
                                    text = "Android system slider",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = iconTint
                                )
                            }
                        }

                        VolumeStyle.IOS -> {
                            AndroidView(
                                factory = { ctx ->
                                    IosVolumeSliderView(ctx).apply {
                                        setOrientation(false)
                                        tag = 0
                                    }
                                },
                                update = { view ->
                                    view.setVolumeImmediate(previewLevel)
                                    val lastToken = view.tag as? Int ?: 0
                                    if (iosTriggerToken != lastToken) {
                                        view.tag = iosTriggerToken
                                        view.onGestureStarted()
                                        view.postDelayed({ view.onGestureEnded() }, 1050L)
                                    }
                                },
                                modifier = Modifier
                                    .width(84.dp)
                                    .height(174.dp)
                            )
                        }

                        VolumeStyle.ONE_UI -> {
                            AndroidView(
                                factory = { ctx ->
                                    OneUiVolumeSliderView(ctx).apply {
                                        setOrientation(false)
                                    }
                                },
                                update = { view ->
                                    view.applyTheme(isDark)
                                    view.setVolumeImmediate(previewLevel)
                                },
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(180.dp)
                            )
                        }

                        VolumeStyle.LIQUID_BAR -> {
                            val composition by rememberLottieComposition(
                                LottieCompositionSpec.RawRes(R.raw.minimal_vertical_liquid_bar)
                            )
                            Box(
                                modifier = Modifier
                                    .width(70.dp)
                                    .height(174.dp)
                                    .clip(RoundedCornerShape(35.dp))
                                    .background(if (isDark) Color(0xFF121214) else Color(0xFF18181B)),
                                contentAlignment = Alignment.Center
                            ) {
                                LottieAnimation(
                                    composition = composition,
                                    progress = { previewLevel },
                                    modifier = Modifier
                                        .width(62.dp)
                                        .height(160.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SlidingPillSelector(
            options = VolumeStyle.entries,
            selectedOption = selectedStyle,
            labelFor = { it.label },
            onSelect = onStyleChange
        )

        AnimatedVisibility(
            visible = !isSystemStyle,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                CleanSwitchRow(
                    title = "Buddy",
                    checked = showBuddy,
                    onCheckedChange = onShowBuddyChange
                )
            }
        }
    }
}
