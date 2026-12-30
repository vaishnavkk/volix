package com.vaishnavkk.volix.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HandleThickness
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.data.model.SwipePosition
import com.vaishnavkk.volix.service.logic.HudShape
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean subtitle-free Edge & Handle settings card.
 * Chosen edge position (Top / Center / Bottom) is preserved faithfully across rotations.
 */
@Composable
fun OrientationProfileCard(
    edgeSide: EdgeSide,
    swipePosition: SwipePosition,
    hudMode: HudMode,
    hudShape: HudShape,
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
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Edge & Handle",
                style = MaterialTheme.typography.titleMedium
            )

            MiniPhonePreview(
                edgeSide = edgeSide,
                swipePosition = swipePosition,
                hudMode = hudMode,
                hudShape = hudShape,
                handleThickness = handleThickness,
                handleOpacity = handleOpacity,
                handleColorArgb = handleColorArgb
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Edge Side",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EdgeSide.SELECTABLE.forEach { side ->
                        FilterChip(
                            selected = edgeSide == side,
                            onClick = { onEdgeSideChange(side) },
                            label = { Text(side.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Position",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SwipePosition.entries.forEachIndexed { index, position ->
                        SegmentedButton(
                            selected = swipePosition == position,
                            onClick = { onSwipePositionChange(position) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = SwipePosition.entries.size
                            ),
                            label = { Text(position.label) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Swipe Area Thickness",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = handleThickness.dpLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    HandleThickness.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = handleThickness == option,
                            onClick = { onHandleThicknessChange(option) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = HandleThickness.entries.size
                            ),
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            LabeledSlider(
                label = "Handle Opacity",
                valueText = if (handleOpacity <= 0.01f) "Invisible" else "${(handleOpacity * 100f).roundToInt()}%",
                value = handleOpacity,
                valueRange = 0f..1f,
                onValueChange = onHandleOpacityChange
            )

            LabeledSlider(
                label = "Swipe Sensitivity",
                valueText = String.format(Locale.US, "%.1fx", sensitivity),
                value = sensitivity,
                valueRange = OverlaySettings.MIN_SENSITIVITY..OverlaySettings.MAX_SENSITIVITY,
                onValueChange = onSensitivityChange
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Handle Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    OverlaySettings.PRESET_COLORS.forEach { argb ->
                        val isSelected = handleColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 3.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                    }
                                )
                                .clickable { onHandleColorChange(argb) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}
