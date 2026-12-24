package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.player.UpdateCheckResult

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "VeloPlay is designed to work 100% locally on your device.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "• Zero Tracking: We do not collect analytics, telemetry, or personal data.\n" +
                        "• Local Media Only: Videos and audio are read directly from your device via Android MediaStore and the system file picker.\n" +
                        "• Private Vault: Locked items stay hidden inside your device's local Room database and are protected by your PIN or biometric prompt.\n" +
                        "• Optional Update Check: Network access is only used when you explicitly configure an update manifest URL and enable update checks, or when you stream an online media link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "App Version: ${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun UpdateUrlConfigDialog(
    currentUrl: String,
    onSave: (String) -> Unit,
    onSaveAndCheck: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(currentUrl) { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Manifest URL", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter an HTTPS JSON endpoint returning { \"versionCode\", \"versionName\", \"notes\", \"downloadUrl\" }.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("JSON Manifest URL") },
                    placeholder = { Text("https://example.com/veloplay-update.json") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSaveAndCheck(draft.trim()) }) { Text("Save & Check") }
        },
        dismissButton = {
            TextButton(onClick = {
                onSave(draft.trim())
                onDismiss()
            }) { Text("Save Only") }
        },
    )
}

@Composable
fun UpdateAvailableDialog(
    update: UpdateCheckResult.UpdateAvailable,
    onOpenDownload: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Version Available: ${update.latestVersionName}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Current: ${BuildConfig.VERSION_NAME} → Latest: ${update.latestVersionName} (Code ${update.latestVersionCode})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    update.releaseNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (update.downloadUrl.isNotBlank()) {
                Button(onClick = { onOpenDownload(update.downloadUrl) }) {
                    Text("Download Update")
                }
            } else {
                Button(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Later") }
        },
    )
}
