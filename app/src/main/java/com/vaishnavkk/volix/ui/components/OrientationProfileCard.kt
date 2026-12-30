package com.vaishnavkk.volix.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean monochrome Edge settings card using Liquid Glass sliders & sliding pill controls
 * with tabular numerals in neutral secondary gray.
 */
@Composable
fun OrientationProfileCard(
    edgeSide: EdgeSide,
    swipePosition: SwipePosition,
    handleThickness: HandleThickness,
    handleOpacity: Float,
    handleColorArgb: Long,
    sensitivity: Float,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onSwipePositionChange: (SwipePosition) -> Unit,
    onHandleThicknessChange: (HandleThickness) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    onHandleColorChange: (Long) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    VolixCard(modifier = modifier) {
        Text(
            text = "Edge",
            style = MaterialTheme.typography.titleMedium
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Side",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SlidingPillSelector(
                options = EdgeSide.SELECTABLE,
                selectedOption = edgeSide,
                labelFor = { it.label },
                onSelect = onEdgeSideChange
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Position",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SlidingPillSelector(
                options = SwipePosition.entries,
                selectedOption = swipePosition,
                labelFor = { it.label },
                onSelect = onSwipePositionChange
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Thickness",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = handleThickness.dpLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SlidingPillSelector(
                options = HandleThickness.entries,
                selectedOption = handleThickness,
                labelFor = { it.label },
                onSelect = onHandleThicknessChange
            )
        }

        LabeledGlassSlider(
            label = "Opacity",
            valueText = if (handleOpacity <= 0.01f) "Hidden" else "${(handleOpacity * 100f).roundToInt()}%",
            value = handleOpacity,
            valueRange = 0f..1f,
            onValueChange = onHandleOpacityChange
        )

        LabeledGlassSlider(
            label = "Sensitivity",
            valueText = String.format(Locale.US, "%.1fx", sensitivity),
            value = sensitivity,
            valueRange = OverlaySettings.MIN_SENSITIVITY..OverlaySettings.MAX_SENSITIVITY,
            onValueChange = onSensitivityChange
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Color",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlaySettings.PRESET_COLORS.forEach { argb ->
                    val isSelected = handleColorArgb == argb
                    val ringWidth by animateDpAsState(
                        targetValue = if (isSelected) 3.dp else 1.dp,
                        animationSpec = spring(dampingRatio = 0.72f),
                        label = "swatchRing"
                    )
                    val swatchSize by animateDpAsState(
                        targetValue = if (isSelected) 36.dp else 30.dp,
                        animationSpec = spring(dampingRatio = 0.72f),
                        label = "swatchSize"
                    )
                    Box(
                        modifier = Modifier
                            .size(swatchSize)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = ringWidth,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape
                            )
                            .clickable { onHandleColorChange(argb) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledGlassSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        GlassSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            valueRange = valueRange,
            onValueChange = onValueChange
        )
    }
}
