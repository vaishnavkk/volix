package com.edgelottie.volume.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edgelottie.volume.data.model.OverlaySettings
import java.util.Locale

@Composable
fun BehaviorSettingsCard(
    settings: OverlaySettings,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onHudTimeoutChange: (Long) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Behavior & System",
                style = MaterialTheme.typography.titleMedium
            )

            SettingSwitchRow(
                title = "Auto-detect active stream",
                subtitle = "Automatically switch between Media, Call, Ring, and Alarm.",
                checked = settings.autoDetectStream,
                onCheckedChange = onAutoDetectStreamChange
            )

            HorizontalDivider()

            SettingSwitchRow(
                title = "Haptic feedback",
                subtitle = "Subtle tick on each volume step change.",
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsChange
            )

            HorizontalDivider()

            SettingSwitchRow(
                title = "Auto-start on boot",
                subtitle = "Restart the overlay service automatically after reboot.",
                checked = settings.autoStartOnBoot,
                onCheckedChange = onAutoStartOnBootChange
            )

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "HUD Auto-Hide Delay",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fs", settings.hudTimeoutMs / 1000f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.hudTimeoutMs.toFloat(),
                    onValueChange = { onHudTimeoutChange(it.toLong()) },
                    valueRange = OverlaySettings.MIN_HUD_TIMEOUT_MS.toFloat()..OverlaySettings.MAX_HUD_TIMEOUT_MS.toFloat(),
                    steps = 8
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
