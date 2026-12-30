package com.vaishnavkk.volix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Clean flat hairline card container (Nothing OS / Teenage Engineering style).
 */
@Composable
fun VolixCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val animatedContainer by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(durationMillis = 220),
        label = "cardContainerColor"
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = animatedContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

/**
 * Monochrome segmented control with iOS Liquid Glass jump-in / jump-out spring physics.
 */
@Composable
fun <T> SlidingPillSelector(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val thumbColor = MaterialTheme.colorScheme.primaryContainer // #18181B light / #27272A OLED

    var isPopping by remember { mutableStateOf(false) }
    LaunchedEffect(selectedIndex) {
        isPopping = true
        delay(120L)
        isPopping = false
    }

    val pillScaleX by animateFloatAsState(
        targetValue = if (isPopping) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = 0.52f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pillPopScaleX"
    )
    val pillScaleY by animateFloatAsState(
        targetValue = if (isPopping) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = 0.50f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pillPopScaleY"
    )

    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
            Color.White.copy(alpha = if (isDark) 0.04f else 0.14f)
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor.copy(alpha = if (isDark) 0.88f else 0.90f))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.60f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "pillIndicatorOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = pillScaleX
                    scaleY = pillScaleY
                }
                .clip(RoundedCornerShape(999.dp))
                .background(thumbColor)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isPopping) 0.22f else 0.10f),
                            Color.Transparent
                        )
                    )
                )
                .border(0.8.dp, rimBrush, RoundedCornerShape(999.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(160),
                    label = "pillTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(option) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

/**
 * iOS Liquid Glass toggle switch with jump-in / jump-out elastic pill morphing.
 *
 * When pressed or toggled, the knob inflates into a crystal-clear translucent capsule,
 * glides across with an overshoot spring, and snaps back into a glossy glass bead.
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    var isJumping by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(checked) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        isJumping = true
        delay(170L)
        isJumping = false
    }

    val expanded = isPressed || isJumping

    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primary
        } else {
            if (isDark) Color(0xFF222226) else Color(0xFFE4E4E7)
        },
        animationSpec = tween(200),
        label = "glassSwitchTrack"
    )
    val rimColor by animateColorAsState(
        targetValue = if (checked) {
            Color.White.copy(alpha = if (expanded) 0.52f else 0.30f)
        } else {
            if (isDark) Color.White.copy(alpha = if (expanded) 0.32f else 0.14f)
            else Color.Black.copy(alpha = 0.08f)
        },
        animationSpec = tween(180),
        label = "glassSwitchRim"
    )

    val trackScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else if (isJumping) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        label = "glassSwitchTrackScale"
    )

    val knobWidth by animateDpAsState(
        targetValue = if (expanded) 34.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "glassSwitchKnobW"
    )
    val knobHeight by animateDpAsState(
        targetValue = if (expanded) 26.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium),
        label = "glassSwitchKnobH"
    )
    val knobOffset by animateDpAsState(
        targetValue = when {
            checked -> (56.dp - 6.dp - knobWidth).coerceAtLeast(0.dp)
            else -> 0.dp
        },
        animationSpec = spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium),
        label = "glassSwitchKnobX"
    )
    val knobTransparency by animateFloatAsState(
        targetValue = if (expanded) 0.38f else 0.96f,
        animationSpec = tween(130),
        label = "glassSwitchGlassAlpha"
    )

    Box(
        modifier = modifier
            .width(56.dp)
            .height(30.dp)
            .graphicsLayer {
                scaleX = trackScale
                scaleY = trackScale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (checked) 0.24f else 0.14f),
                        Color.Transparent
                    )
                )
            )
            .border(1.dp, rimColor, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .width(knobWidth)
                .height(knobHeight)
                .shadow(
                    elevation = if (expanded) 6.dp else 2.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = Color.Black.copy(alpha = 0.28f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = knobTransparency),
                            Color(0xFFE4E4E7).copy(alpha = (knobTransparency * 0.72f).coerceIn(0.18f, 0.90f))
                        )
                    )
                )
                .border(
                    width = if (expanded) 1.2.dp else 0.8.dp,
                    color = Color.White.copy(alpha = if (expanded) 0.88f else 0.72f),
                    shape = RoundedCornerShape(999.dp)
                )
        )
    }
}

/**
 * iOS Liquid Glass slider: on touch, the thumb jumps outward into a crystal-clear
 * refractive pill so the Signal Orange track glows through underneath, then springs
 * back smoothly on release.
 */
@Composable
fun GlassSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    var isDragging by remember { mutableStateOf(false) }
    var isTapJumping by remember { mutableStateOf(false) }
    var tapToken by remember { mutableStateOf(0) }

    LaunchedEffect(tapToken) {
        if (tapToken == 0) return@LaunchedEffect
        isTapJumping = true
        delay(160L)
        isTapJumping = false
    }

    val active = isDragging || isTapJumping
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    val trackHeight by animateDpAsState(
        targetValue = if (active) 10.dp else 7.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "glassTrackH"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (active) 40.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "glassThumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (active) 26.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "glassThumbH"
    )
    val glassAlpha by animateFloatAsState(
        targetValue = if (active) 0.28f else 0.96f,
        animationSpec = tween(140),
        label = "glassThumbAlpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    tapToken++
                    val next = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + next * (valueRange.endInclusive - valueRange.start))
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false }
                ) { change, _ ->
                    change.consume()
                    val next = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + next * (valueRange.endInclusive - valueRange.start))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // Frosted translucent track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isDark) Color.White.copy(alpha = 0.13f) else Color.Black.copy(alpha = 0.10f)
                )
                .border(
                    0.8.dp,
                    if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                    RoundedCornerShape(999.dp)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }

        val usable = (maxWidth - thumbWidth).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .offset(x = usable * fraction)
                .width(thumbWidth)
                .height(thumbHeight)
                .shadow(
                    elevation = if (active) 8.dp else 2.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = Color.Black.copy(alpha = if (active) 0.34f else 0.18f),
                    spotColor = Color.Black.copy(alpha = if (active) 0.34f else 0.18f)
                )
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (glassAlpha + 0.16f).coerceAtMost(0.98f)),
                            Color.White.copy(alpha = (glassAlpha * 0.62f).coerceIn(0.14f, 0.88f)),
                            Color.White.copy(alpha = (glassAlpha + 0.06f).coerceAtMost(0.92f))
                        )
                    )
                )
                .border(
                    width = if (active) 1.3.dp else 0.9.dp,
                    color = if (active) {
                        Color.White.copy(alpha = 0.90f)
                    } else {
                        if (isDark) Color.White.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.12f)
                    },
                    shape = RoundedCornerShape(999.dp)
                )
        )
    }
}

/**
 * Clean switch row using [GlassSwitch] with zero subtitles.
 */
@Composable
fun CleanSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        GlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
