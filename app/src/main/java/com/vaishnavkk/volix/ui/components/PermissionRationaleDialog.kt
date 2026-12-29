package com.vaishnavkk.volix.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class PermissionRequestTarget {
    OVERLAY,
    NOTIFICATION
}

/**
 * Mandatory pre-permission rationale dialog explaining both the persistent foreground
 * service notification and the screen-edge overlay permission before opening Android prompts.
 */
@Composable
fun PermissionRationaleDialog(
    target: PermissionRequestTarget,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (target == PermissionRequestTarget.OVERLAY) {
                    "Enable Edge Overlay & Background Service"
                } else {
                    "Foreground Service Notification"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Volix stays active to display the edge volume overlay instantly when you swipe from the screen edge.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Display over other apps",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Lets Volix attach the slim edge swipe handle and floating liquid glass volume bar over any app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Silent persistent notification",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Required on Android 14+/15+ for foreground services so the system does not kill Volix. Includes Pause and Settings buttons.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.heightIn(min = 46.dp)
            ) {
                Text(
                    text = if (target == PermissionRequestTarget.OVERLAY) {
                        "Continue to Settings"
                    } else {
                        "Allow Notification"
                    },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        },
        dismissButton = {
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Not now",
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    )
}
