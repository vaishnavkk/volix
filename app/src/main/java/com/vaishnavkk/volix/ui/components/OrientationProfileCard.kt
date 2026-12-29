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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.EdgeSide
import com.vaishnavkk.volix.data.model.HudMode
import com.vaishnavkk.volix.data.model.OverlaySettings
import com.vaishnavkk.volix.service.logic.HudShape
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Edge handle styling card. Explicit bar-position controls and continuous scale sliders
 * are intentionally removed — placement is strictly governed by Compact / Standard mode
 * and locked display rotations (ROTATION_0, ROTATION_90, ROTATION_180, ROTATION_270).
 */
@Composable
fun OrientationProfileCard(
    edgeSide: EdgeSide,
    hudMode: HudMode,
    hudShape: HudShape,
    handleOpacity: Float,
    handleColorArgb: Long,
    sensitivity: Float,
    onEdgeSideChange: (EdgeSide) -> Unit,
    onHandleOpacityChange: (Float) -> Unit,
    onHandleColorChange: (Long) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Edge & Handle",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Automatically locked to your screen edge across portrait and landscape.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            MiniPhonePreview(
                edgeSide = edgeSide,
                hudMode = hudMode,
                hudShape = hudShape,
                handleOpacity = handleOpacity,
                handleColorArgb = handleColorArgb
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Edge Side",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdgeSide.SELECTABLE.forEach { side ->
                        FilterChip(
                            selected = edgeSide == side,
                            onClick = { onEdgeSideChange(side) },
                            label = { Text(side.label) }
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Handle Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OverlaySettings.PRESET_COLORS.forEach { argb ->
                        val isSelected = handleColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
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
