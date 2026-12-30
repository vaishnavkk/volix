package com.vaishnavkk.volix.ui.components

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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.OverlaySettings

@Composable
fun BehaviorSettingsCard(
    settings: OverlaySettings,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onAutoHideDelayChange: (AutoHideDelay) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Behavior & System",
                style = MaterialTheme.typography.titleMedium
            )

            SettingSwitchRow(
                title = "Auto-detect active stream",
                checked = settings.autoDetectStream,
                onCheckedChange = onAutoDetectStreamChange
            )

            HorizontalDivider()

            SettingSwitchRow(
                title = "Auto-start on boot",
                checked = settings.autoStartOnBoot,
                onCheckedChange = onAutoStartOnBootChange
            )

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Auto-Hide Delay",
                    style = MaterialTheme.typography.titleSmall
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AutoHideDelay.entries.forEachIndexed { index, delay ->
                        SegmentedButton(
                            selected = settings.autoHideDelay == delay,
                            onClick = { onAutoHideDelayChange(delay) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = AutoHideDelay.entries.size
                            ),
                            label = { Text(delay.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier
                .weight(1f)
                .padding(end = 14.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
