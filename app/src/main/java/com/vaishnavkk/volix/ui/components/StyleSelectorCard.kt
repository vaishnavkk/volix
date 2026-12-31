package com.vaishnavkk.volix.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import android.content.res.Configuration
import com.vaishnavkk.volix.data.model.VolumeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure GPU-accelerated Jetpack Compose style selector (zero AndroidView / zero Lottie JSON lag).
 *
 * - **System**: triggers Android's native system volume slider directly.
 * - **iOS**: elastic black bezel bulge + wide-to-narrow morphing white pill.
 * - **One UI**: frosted outer shell + slim Signal Orange track + floating round knob + speaker badge.
 * - **Liquid**: Signal Orange ember-gradient liquid fill with meniscus crest and rising bubbles.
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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val accent = MaterialTheme.colorScheme.primary
    val mutedBg = if (isDark) Color(0xFF27272A) else Color(0xFFD4D4D8)
    val mutedInk = if (isDark) Color(0xFFA1A1AA) else Color(0xFF3F3F46)

    // Native Compose animation state for iOS bezel bulge + wide-to-narrow morph
    val bulgeAmount = remember { Animatable(0f) }
    val narrowAmount = remember { Animatable(0f) }

    LaunchedEffect(iosTriggerToken) {
        if (iosTriggerToken == 0) return@LaunchedEffect
        launch {
            bulgeAmount.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessHigh))
        }
        launch {
            narrowAmount.animateTo(0f, tween(70, easing = FastOutSlowInEasing))
            delay(220L)
            narrowAmount.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            delay(380L)
            narrowAmount.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium))
        }
        delay(820L)
        bulgeAmount.animateTo(0f, tween(160, easing = FastOutSlowInEasing))
    }

    val stageHeight = when {
        isSystemStyle -> 104.dp
        isLandscape -> 176.dp
        else -> 218.dp
    }
    val sliderHeight = if (isLandscape) 122.dp else 156.dp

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
                    enter = fadeIn(tween(110)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessHigh), initialScale = 0.85f),
                    exit = fadeOut(tween(80)) + scaleOut(tween(80), targetScale = 0.85f)
                ) {
                    TextButton(onClick = { iosTriggerToken++ }) {
                        Text(
                            text = "Bulge",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }
                if (!isSystemStyle) {
                    Text(
                        text = "${(previewLevel * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = accent
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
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
                        previewLevel = (previewLevel - dragAmount / 220f).coerceIn(0f, 1f)
                    }
                }
        ) {
            if (selectedStyle == VolumeStyle.IOS) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(18.dp)
                        .height(128.dp)
                ) {
                    val amount = bulgeAmount.value.coerceIn(0f, 1f)
                    if (amount > 0.01f) {
                        val w = size.width
                        val h = size.height
                        val peakX = w * (1f - 0.88f * amount)
                        val bulge = Path().apply {
                            moveTo(w, 0f)
                            cubicTo(w, h * 0.22f, peakX, h * 0.28f, peakX, h * 0.5f)
                            cubicTo(peakX, h * 0.72f, w, h * 0.78f, w, h)
                            close()
                        }
                        drawPath(bulge, color = Color.Black)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnimatedVisibility(
                    visible = showBuddy && !isSystemStyle,
                    enter = expandVertically(tween(110)) + fadeIn(tween(100)),
                    exit = shrinkVertically(tween(90)) + fadeOut(tween(70))
                ) {
                    BuddyCanvas(
                        level = previewLevel,
                        accent = accent,
                        mutedBg = mutedBg,
                        mutedInk = mutedInk,
                        modifier = Modifier
                            .padding(bottom = 5.dp)
                            .size(width = 44.dp, height = if (isLandscape) 28.dp else 34.dp)
                    )
                }

                AnimatedContent(
                    targetState = selectedStyle,
                    transitionSpec = {
                        (fadeIn(tween(100)) + scaleIn(
                            initialScale = 0.90f,
                            animationSpec = spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessHigh)
                        )).togetherWith(
                            fadeOut(tween(65)) + scaleOut(targetScale = 0.92f, animationSpec = tween(65))
                        )
                    },
                    label = "sliderStyleTransition"
                ) { style ->
                    when (style) {
                        VolumeStyle.DEFAULT -> {
                            SystemSliderHint(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        VolumeStyle.IOS -> {
                            IosSliderCanvas(
                                level = previewLevel,
                                narrowFraction = narrowAmount.value,
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(sliderHeight)
                            )
                        }

                        VolumeStyle.ONE_UI -> {
                            OneUiSliderCanvas(
                                level = previewLevel,
                                isDark = isDark,
                                accent = accent,
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(sliderHeight)
                            )
                        }

                        VolumeStyle.LIQUID_BAR -> {
                            LiquidBarCanvas(
                                level = previewLevel,
                                isDark = isDark,
                                modifier = Modifier
                                    .width(58.dp)
                                    .height(sliderHeight)
                            )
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
            enter = expandVertically(tween(110)) + fadeIn(tween(90)),
            exit = shrinkVertically(tween(80)) + fadeOut(tween(65))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

@Composable
private fun SystemSliderHint(color: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            drawSpeakerIcon(level = 0.75f, color = color)
        }
        Text(
            text = "Android system slider",
            style = MaterialTheme.typography.bodyMedium,
            color = color
        )
    }
}

@Composable
private fun IosSliderCanvas(
    level: Float,
    narrowFraction: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val narrow = narrowFraction.coerceIn(0f, 1f)
        val pillW = lerp(w * 0.86f, w * 0.38f, narrow)
        val pillH = lerp(h * 0.92f, h, narrow)
        val left = (w - pillW) / 2f
        val top = (h - pillH) / 2f
        val radius = pillW * if (narrow > 0.5f) 0.5f else 0.44f
        val clip = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = left,
                    top = top,
                    right = left + pillW,
                    bottom = top + pillH,
                    cornerRadius = CornerRadius(radius, radius)
                )
            )
        }
        clipPath(clip) {
            drawRect(color = Color(0xE8242428), topLeft = Offset(left, top), size = Size(pillW, pillH))
            val fillH = pillH * level.coerceIn(0f, 1f)
            val fillTop = top + pillH - fillH
            if (fillH > 0f) {
                drawRect(color = Color.White, topLeft = Offset(left, fillTop), size = Size(pillW, fillH))
            }
            val iconAlpha = (1f - narrow * 1.8f).coerceIn(0f, 1f)
            if (iconAlpha > 0.02f) {
                val iconSize = pillW * 0.34f
                val iconX = left + (pillW - iconSize) / 2f
                val iconY = top + pillH - iconSize - pillH * 0.09f
                val iconColor = if (level > 0.16f) Color(0xFF18181B) else Color.White
                drawSpeakerIconAt(
                    level = level,
                    color = iconColor.copy(alpha = iconAlpha),
                    origin = Offset(iconX, iconY),
                    boxSize = iconSize
                )
            }
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(left, top),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
private fun OneUiSliderCanvas(
    level: Float,
    isDark: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shellColor = if (isDark) Color(0xDC121214) else Color(0xEAFAFAFC)
        val borderColor = if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)
        val trackColor = if (isDark) Color(0xFF2C2C30) else Color(0xFFE0E0E4)
        val badgeColor = if (isDark) Color(0xFF202024) else Color(0xFFECECF0)
        val iconColor = if (isDark) Color(0xFFFAFAFA) else Color(0xFF18181B)

        val r = w / 2f
        drawRoundRect(color = shellColor, cornerRadius = CornerRadius(r, r))
        drawRoundRect(
            color = borderColor,
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = 1.dp.toPx())
        )

        val padTop = h * 0.09f
        val badgeRadius = (w * 0.26f).coerceAtMost(h * 0.12f)
        val badgeCenter = Offset(w / 2f, h - badgeRadius - h * 0.06f)

        val trackW = w * 0.20f
        val trackTop = padTop
        val trackBottom = badgeCenter.y - badgeRadius - h * 0.08f
        val trackH = (trackBottom - trackTop).coerceAtLeast(1f)
        val trackLeft = (w - trackW) / 2f

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(trackLeft, trackTop),
            size = Size(trackW, trackH),
            cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
        )

        val clamped = level.coerceIn(0f, 1f)
        val fillH = trackH * clamped
        if (fillH > 0f) {
            drawRoundRect(
                color = accent,
                topLeft = Offset(trackLeft, trackBottom - fillH),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
            )
        }

        val thumbR = trackW * 0.88f
        val thumbY = (trackBottom - fillH).coerceIn(trackTop + thumbR * 0.5f, trackBottom - thumbR * 0.5f)
        drawCircle(color = Color.White, radius = thumbR, center = Offset(w / 2f, thumbY))
        drawCircle(
            color = accent,
            radius = thumbR,
            center = Offset(w / 2f, thumbY),
            style = Stroke(width = 2.dp.toPx())
        )

        drawCircle(color = badgeColor, radius = badgeRadius, center = badgeCenter)
        val iconSize = badgeRadius * 1.15f
        drawSpeakerIconAt(
            level = clamped,
            color = iconColor,
            origin = Offset(badgeCenter.x - iconSize / 2f, badgeCenter.y - iconSize / 2f),
            boxSize = iconSize
        )
    }
}

@Composable
private fun LiquidBarCanvas(
    level: Float,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "liquidBubbles")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubblePhase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outerR = w / 2f
        val shellBg = if (isDark) Color(0xFF121214) else Color(0xFF18181B)
        drawRoundRect(color = shellBg, cornerRadius = CornerRadius(outerR, outerR))
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            cornerRadius = CornerRadius(outerR, outerR),
            style = Stroke(width = 1.dp.toPx())
        )

        val inset = 5.dp.toPx()
        val innerW = (w - inset * 2f).coerceAtLeast(1f)
        val innerH = (h - inset * 2f).coerceAtLeast(1f)
        val innerR = innerW / 2f
        val clip = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = inset,
                    top = inset,
                    right = inset + innerW,
                    bottom = inset + innerH,
                    cornerRadius = CornerRadius(innerR, innerR)
                )
            )
        }

        clipPath(clip) {
            drawRect(
                color = Color(0xFF0E0E10),
                topLeft = Offset(inset, inset),
                size = Size(innerW, innerH)
            )
            val clamped = level.coerceIn(0f, 1f)
            val fillH = innerH * clamped
            if (fillH > 0.5f) {
                val fillTop = inset + innerH - fillH
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF8A4F), Color(0xFFFF5722), Color(0xFFD13800)),
                        startY = fillTop,
                        endY = inset + innerH
                    ),
                    topLeft = Offset(inset, fillTop),
                    size = Size(innerW, fillH)
                )

                // Liquid crest meniscus highlight
                drawRoundRect(
                    color = Color(0xFFFFE6D6).copy(alpha = 0.72f),
                    topLeft = Offset(inset + innerW * 0.24f, fillTop + 3.dp.toPx()),
                    size = Size(innerW * 0.52f, 3.5.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )

                // Subtle rising bubbles strictly clipped inside the liquid level
                if (clamped > 0.12f) {
                    val b1Y = inset + innerH - fillH * ((phase + 0.1f) % 1f)
                    val b2Y = inset + innerH - fillH * ((phase + 0.55f) % 1f)
                    val b3Y = inset + innerH - fillH * ((phase + 0.8f) % 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.42f),
                        radius = 3.dp.toPx(),
                        center = Offset(inset + innerW * 0.34f, b1Y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.34f),
                        radius = 2.2.dp.toPx(),
                        center = Offset(inset + innerW * 0.68f, b2Y)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
                        radius = 1.8.dp.toPx(),
                        center = Offset(inset + innerW * 0.50f, b3Y)
                    )
                }
            }

            // Crisp 25 / 50 / 75% scale ticks
            listOf(0.25f to 0.24f, 0.50f to 0.38f, 0.75f to 0.24f).forEach { (frac, widthFrac) ->
                val ty = inset + innerH * frac
                val tw = innerW * widthFrac
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(w / 2f - tw / 2f, ty),
                    end = Offset(w / 2f + tw / 2f, ty),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun BuddyCanvas(
    level: Float,
    accent: Color,
    mutedBg: Color,
    mutedInk: Color,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "buddyIdle")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breathPhase"
    )

    Canvas(modifier = modifier) {
        val clamped = level.coerceIn(0f, 1f)
        val muted = clamped <= 0.01f
        val quiet = clamped in 0.01f..0.399f
        val loud = clamped >= 0.80f

        val bodyColor = if (muted || quiet) mutedBg else accent
        val faceColor = if (muted || quiet) mutedInk else Color.White
        val bobY = sin(breath) * 1.4.dp.toPx()

        val w = size.width
        val h = size.height
        val bodyW = w * 0.82f
        val bodyH = h * 0.76f
        val left = (w - bodyW) / 2f
        val top = (h - bodyH) / 2f + bobY

        // Pulsing energy dots when >= 85%
        if (clamped >= 0.85f) {
            val pulse = 0.7f + 0.3f * sin(breath * 2f)
            drawCircle(color = accent.copy(alpha = 0.85f * pulse), radius = 2.4.dp.toPx(), center = Offset(left - 2.dp.toPx(), top + 3.dp.toPx()))
            drawCircle(color = accent.copy(alpha = 0.85f * pulse), radius = 2.0.dp.toPx(), center = Offset(left + bodyW + 2.dp.toPx(), top + 2.dp.toPx()))
        }

        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(left, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyH / 2f, bodyH / 2f)
        )

        val eyeY = top + bodyH * 0.42f
        val eyeDX = bodyW * 0.20f
        val cx = w / 2f
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when {
            muted -> {
                drawLine(faceColor, Offset(cx - eyeDX - 3.dp.toPx(), eyeY), Offset(cx - eyeDX + 3.dp.toPx(), eyeY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(faceColor, Offset(cx + eyeDX - 3.dp.toPx(), eyeY), Offset(cx + eyeDX + 3.dp.toPx(), eyeY), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(faceColor, Offset(cx - 2.5.dp.toPx(), top + bodyH * 0.70f), Offset(cx + 2.5.dp.toPx(), top + bodyH * 0.70f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            loud -> {
                val leftEye = Path().apply {
                    moveTo(cx - eyeDX - 3.2.dp.toPx(), eyeY + 1.5.dp.toPx())
                    quadraticTo(cx - eyeDX, eyeY - 3.2.dp.toPx(), cx - eyeDX + 3.2.dp.toPx(), eyeY + 1.5.dp.toPx())
                }
                val rightEye = Path().apply {
                    moveTo(cx + eyeDX - 3.2.dp.toPx(), eyeY + 1.5.dp.toPx())
                    quadraticTo(cx + eyeDX, eyeY - 3.2.dp.toPx(), cx + eyeDX + 3.2.dp.toPx(), eyeY + 1.5.dp.toPx())
                }
                drawPath(leftEye, faceColor, style = stroke)
                drawPath(rightEye, faceColor, style = stroke)
                drawCircle(faceColor, radius = 2.8.dp.toPx(), center = Offset(cx, top + bodyH * 0.70f))
            }
            quiet -> {
                drawCircle(faceColor, radius = 2.2.dp.toPx(), center = Offset(cx - eyeDX, eyeY))
                drawCircle(faceColor, radius = 2.2.dp.toPx(), center = Offset(cx + eyeDX, eyeY))
                val smile = Path().apply {
                    moveTo(cx - 3.dp.toPx(), top + bodyH * 0.66f)
                    quadraticTo(cx, top + bodyH * 0.76f, cx + 3.dp.toPx(), top + bodyH * 0.66f)
                }
                drawPath(smile, faceColor, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
            else -> {
                drawCircle(faceColor, radius = 2.5.dp.toPx(), center = Offset(cx - eyeDX, eyeY))
                drawCircle(faceColor, radius = 2.5.dp.toPx(), center = Offset(cx + eyeDX, eyeY))
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 1.8.dp.toPx(), center = Offset(cx - eyeDX - 4.dp.toPx(), top + bodyH * 0.60f))
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 1.8.dp.toPx(), center = Offset(cx + eyeDX + 4.dp.toPx(), top + bodyH * 0.60f))
                drawCircle(faceColor, radius = 2.1.dp.toPx(), center = Offset(cx, top + bodyH * 0.70f))
            }
        }
    }
}

private fun DrawScope.drawSpeakerIcon(level: Float, color: Color) {
    drawSpeakerIconAt(level = level, color = color, origin = Offset.Zero, boxSize = size.minDimension)
}

private fun DrawScope.drawSpeakerIconAt(
    level: Float,
    color: Color,
    origin: Offset,
    boxSize: Float
) {
    val ox = origin.x
    val oy = origin.y
    val s = boxSize
    val cone = Path().apply {
        moveTo(ox + s * 0.14f, oy + s * 0.38f)
        lineTo(ox + s * 0.33f, oy + s * 0.38f)
        lineTo(ox + s * 0.54f, oy + s * 0.18f)
        lineTo(ox + s * 0.54f, oy + s * 0.82f)
        lineTo(ox + s * 0.33f, oy + s * 0.62f)
        lineTo(ox + s * 0.14f, oy + s * 0.62f)
        close()
    }
    drawPath(cone, color = color)
    val stroke = Stroke(width = s * 0.08f, cap = StrokeCap.Round)
    if (level <= 0.01f) {
        drawLine(color, Offset(ox + s * 0.66f, oy + s * 0.36f), Offset(ox + s * 0.88f, oy + s * 0.64f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(color, Offset(ox + s * 0.88f, oy + s * 0.36f), Offset(ox + s * 0.66f, oy + s * 0.64f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    } else {
        drawArc(
            color = color,
            startAngle = -42f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(ox + s * 0.48f, oy + s * 0.30f),
            size = Size(s * 0.24f, s * 0.40f),
            style = stroke
        )
        if (level >= 0.45f) {
            drawArc(
                color = color,
                startAngle = -44f,
                sweepAngle = 88f,
                useCenter = false,
                topLeft = Offset(ox + s * 0.52f, oy + s * 0.17f),
                size = Size(s * 0.36f, s * 0.66f),
                style = stroke
            )
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction
