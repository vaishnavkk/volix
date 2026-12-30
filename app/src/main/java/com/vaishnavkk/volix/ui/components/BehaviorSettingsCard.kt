package com.vaishnavkk.volix.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vaishnavkk.volix.data.model.AppThemeMode
import com.vaishnavkk.volix.data.model.AutoHideDelay
import com.vaishnavkk.volix.data.model.OverlaySettings

@Composable
fun BehaviorSettingsCard(
    settings: OverlaySettings,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onAutoDetectStreamChange: (Boolean) -> Unit,
    onAutoStartOnBootChange: (Boolean) -> Unit,
    onAutoHideDelayChange: (AutoHideDelay) -> Unit,
    modifier: Modifier = Modifier
) {
    VolixCard(modifier = modifier) {
        Text(
            text = "System",
            style = MaterialTheme.typography.titleMedium
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Theme",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SlidingPillSelector(
                options = AppThemeMode.entries,
                selectedOption = settings.themeMode,
                labelFor = { it.label },
                onSelect = onThemeModeChange
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        CleanSwitchRow(
            title = "Auto stream",
            checked = settings.autoDetectStream,
            onCheckedChange = onAutoDetectStreamChange
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        CleanSwitchRow(
            title = "Start on boot",
            checked = settings.autoStartOnBoot,
            onCheckedChange = onAutoStartOnBootChange
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Auto-hide",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SlidingPillSelector(
                options = AutoHideDelay.entries,
                selectedOption = settings.autoHideDelay,
                labelFor = { it.label },
                onSelect = onAutoHideDelayChange
            )
        }
    }
}
