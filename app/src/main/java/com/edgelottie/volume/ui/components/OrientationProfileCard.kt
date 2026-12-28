package com.edgelottie.volume.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.edgelottie.volume.data.model.EdgeSide
import com.edgelottie.volume.data.model.HudPosition
import com.edgelottie.volume.data.model.OrientationProfile
import com.edgelottie.volume.ui.OrientationTab
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OrientationProfileCard(
    selectedTab: OrientationTab,
    portraitProfile: OrientationProfile,
    landscapeProfile: OrientationProfile,
    hudShape: com.edgelottie.volume.service.logic.HudShape,
    onSelectTab: (OrientationTab) -> Unit,
    onUpdateProfile: ((OrientationProfile) -> OrientationProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscape = selectedTab == OrientationTab.LANDSCAPE
    val profile = if (isLandscape) landscapeProfile else portraitProfile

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
            Text(
                text = "Orientation Profiles",
                style = MaterialTheme.typography.titleMedium
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OrientationTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = OrientationTab.entries.size
                        ),
                        label = { Text("${tab.label} Settings") }
                    )
                }
            }

            MiniPhonePreview(profile = profile, isLandscape = isLandscape, hudShape = hudShape)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isLandscape) "Enable in Landscape" else "Enable in Portrait",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (isLandscape) {
                            "Turn off to avoid accidental swipes in fullscreen games/videos."
                        } else {
                            "Keep the edge swipe handle active in portrait mode."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = profile.enabled,
                    onCheckedChange = { enabled ->
                        onUpdateProfile { it.copy(enabled = enabled) }
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (profile.edgeSide == EdgeSide.TOP) {
                        "Edge Side (horizontal swipe)"
                    } else {
                        "Edge Side (vertical swipe)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdgeSide.entries.forEach { side ->
                        FilterChip(
                            selected = profile.edgeSide == side,
                            onClick = { onUpdateProfile { it.copy(edgeSide = side) } },
                            label = { Text(side.label) }
                        )
                    }
                }
            }

            LabeledSlider(
                label = "Position",
                valueText = "${(profile.positionPercent * 100f).roundToInt()}%",
                value = profile.positionPercent,
                valueRange = 0f..1f,
                onValueChange = { v -> onUpdateProfile { it.copy(positionPercent = v) } }
            )

            LabeledSlider(
                label = "Handle Length",
                valueText = "${profile.handleLengthDp} dp",
                value = profile.handleLengthDp.toFloat(),
                valueRange = OrientationProfile.MIN_LENGTH_DP.toFloat()..OrientationProfile.MAX_LENGTH_DP.toFloat(),
                onValueChange = { v -> onUpdateProfile { it.copy(handleLengthDp = v.roundToInt()) } }
            )

            LabeledSlider(
                label = "Handle Thickness",
                valueText = "${profile.handleThicknessDp} dp",
                value = profile.handleThicknessDp.toFloat(),
                valueRange = OrientationProfile.MIN_THICKNESS_DP.toFloat()..OrientationProfile.MAX_THICKNESS_DP.toFloat(),
                onValueChange = { v -> onUpdateProfile { it.copy(handleThicknessDp = v.roundToInt()) } }
            )

            LabeledSlider(
                label = "Handle Opacity",
                valueText = if (profile.handleOpacity <= 0.01f) "Invisible" else "${(profile.handleOpacity * 100f).roundToInt()}%",
                value = profile.handleOpacity,
                valueRange = 0f..1f,
                onValueChange = { v -> onUpdateProfile { it.copy(handleOpacity = v) } }
            )

            LabeledSlider(
                label = "Swipe Sensitivity",
                valueText = String.format(Locale.US, "%.1fx", profile.sensitivity),
                value = profile.sensitivity,
                valueRange = OrientationProfile.MIN_SENSITIVITY..OrientationProfile.MAX_SENSITIVITY,
                onValueChange = { v -> onUpdateProfile { it.copy(sensitivity = v) } }
            )

            LabeledSlider(
                label = "HUD Size",
                valueText = "${profile.hudSizeDp} dp",
                value = profile.hudSizeDp.toFloat(),
                valueRange = OrientationProfile.MIN_HUD_SIZE_DP.toFloat()..OrientationProfile.MAX_HUD_SIZE_DP.toFloat(),
                onValueChange = { v -> onUpdateProfile { it.copy(hudSizeDp = v.roundToInt()) } }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Handle Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OrientationProfile.PRESET_COLORS.forEach { argb ->
                        val isSelected = profile.handleColorArgb == argb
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
                                .clickable {
                                    onUpdateProfile { it.copy(handleColorArgb = argb) }
                                }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "HUD Screen Position",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = profile.hudPosition == pos,
                            onClick = { onUpdateProfile { it.copy(hudPosition = pos) } },
                            label = { Text(pos.label) }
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
