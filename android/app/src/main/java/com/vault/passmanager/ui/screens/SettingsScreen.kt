package com.vault.passmanager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.passmanager.data.local.PreferencesManager
import com.vault.passmanager.data.model.ActivityDto
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultTextSecondary

@Composable
fun SettingsScreen(
    prefs: PreferencesManager,
    activities: List<ActivityDto>,
    onLoadActivity: () -> Unit,
    onSaveFirebaseConfig: (apiKey: String, projectId: String, appId: String) -> Unit,
    onEnableFingerprintClick: () -> Unit,
    onEnableFaceClick: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAutofillGuide: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (String) -> Unit,
    onChangeMasterPassword: (oldPass: String, newPass: String) -> Unit,
    onLockNow: () -> Unit,
    onLogout: () -> Unit,
) {
    var fingerprintEnabled by remember { mutableStateOf(prefs.fingerprintEnabled) }
    var faceEnabled by remember { mutableStateOf(prefs.faceEnabled) }
    var autoLockSec by remember { mutableStateOf(prefs.autoLockSeconds.toString()) }
    var clipboardSec by remember { mutableStateOf(prefs.clipboardClearSeconds.toString()) }

    var showChangePassDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showFirebaseDialog by remember { mutableStateOf(false) }
    var importJson by remember { mutableStateOf("") }

    var apiKey by remember { mutableStateOf(prefs.firebaseApiKey) }
    var projectId by remember { mutableStateOf(prefs.firebaseProjectId) }
    var appId by remember { mutableStateOf(prefs.firebaseAppId) }

    LaunchedEffect(Unit) {
        onLoadActivity()
    }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("Settings", style = MaterialTheme.typography.headlineMedium)

            VaultCard {
                Text("Account & Firebase Cloud", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(prefs.userEmail.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                Text("Project: ${prefs.firebaseProjectId}", style = MaterialTheme.typography.bodyMedium, color = VaultTextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = { showFirebaseDialog = true }) {
                    Text("Edit Firebase Config")
                }
            }

            VaultCard {
                Text("Security", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Fingerprint verify", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = fingerprintEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onEnableFingerprintClick()
                                fingerprintEnabled = true
                            } else {
                                prefs.fingerprintEnabled = false
                                fingerprintEnabled = false
                            }
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Face verify", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = faceEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onEnableFaceClick()
                                faceEnabled = true
                            } else {
                                prefs.faceEnabled = false
                                faceEnabled = false
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = autoLockSec,
                    onValueChange = {
                        autoLockSec = it
                        it.toIntOrNull()?.let { sec -> prefs.autoLockSeconds = sec.coerceAtLeast(10) }
                    },
                    label = { Text("Auto-lock timeout (seconds)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = clipboardSec,
                    onValueChange = {
                        clipboardSec = it
                        it.toIntOrNull()?.let { sec -> prefs.clipboardClearSeconds = sec.coerceAtLeast(5) }
                    },
                    label = { Text("Clipboard auto-clear (seconds)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { showChangePassDialog = true }) { Text("Change master password") }
                    TextButton(onClick = onLockNow) { Text("Lock now") }
                }
            }

            VaultCard {
                SettingsActionRow("Autofill setup guide", "Enable system & Chrome autofill", onOpenAutofillGuide)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsActionRow("Trash", "Restore deleted items (30-day retention)", onOpenTrash)
            }

            VaultCard {
                Text("Encrypted Backup", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = onExportBackup) { Text("Export encrypted file") }
                    TextButton(onClick = { showImportDialog = true }) { Text("Import backup") }
                }
            }

            VaultCard {
                Text("Recent Login Activity", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                if (activities.isEmpty()) {
                    Text("No activity loaded.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    activities.take(10).forEach { act ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("${act.client.uppercase()} • ${act.device}", style = MaterialTheme.typography.bodyLarge)
                            Text(act.time, style = MaterialTheme.typography.bodyMedium, color = VaultTextSecondary)
                        }
                    }
                }
            }

            TextButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Log out", color = VaultError)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showFirebaseDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseDialog = false },
            title = { Text("Firebase Config") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, singleLine = true)
                    OutlinedTextField(value = projectId, onValueChange = { projectId = it }, label = { Text("Project ID") }, singleLine = true)
                    OutlinedTextField(value = appId, onValueChange = { appId = it }, label = { Text("App ID") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveFirebaseConfig(apiKey, projectId, appId)
                        showFirebaseDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showFirebaseDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showChangePassDialog) {
        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePassDialog = false },
            title = { Text("Change Master Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = oldPass,
                        onValueChange = { oldPass = it },
                        label = { Text("Current master password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New master password (min 8 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = oldPass.isNotEmpty() && newPass.length >= 8,
                    onClick = {
                        onChangeMasterPassword(oldPass, newPass)
                        showChangePassDialog = false
                    },
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePassDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Encrypted Backup") },
            text = {
                OutlinedTextField(
                    value = importJson,
                    onValueChange = { importJson = it },
                    label = { Text("Paste encrypted backup JSON") },
                    minLines = 5,
                    maxLines = 10,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = importJson.isNotBlank(),
                    onClick = {
                        onImportBackup(importJson)
                        importJson = ""
                        showImportDialog = false
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}
