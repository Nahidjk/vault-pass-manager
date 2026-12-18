package com.vault.passmanager.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.vault.passmanager.data.model.BackupCode
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.ui.components.LetterAvatar
import com.vault.passmanager.ui.components.TotpLiveRow
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailScreen(
    entry: DecryptedVaultItem.Login,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onUpdatePayload: (LoginPayload) -> Unit,
) {
    var showPassword by remember { mutableStateOf(false) }
    var showBatchCodesDialog by remember { mutableStateOf(false) }
    var batchCodesText by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val data = entry.data

    Scaffold(
        containerColor = VaultWhite,
        topBar = {
            TopAppBar(
                title = { Text(data.site) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VaultWhite),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = VaultError)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VaultWhite)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LetterAvatar(name = data.site, size = 52.dp)
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(data.site, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${data.folder.ifBlank { "General" }}${if (data.favorite) " • Favorite" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            VaultCard {
                DetailCopyRow("Username", data.username, onCopy = { onCopy("Username", data.username) })
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Password", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (showPassword) data.password else "••••••••••••",
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password",
                        )
                    }
                    IconButton(onClick = { onCopy("Password", data.password) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy password")
                    }
                }
            }

            if (data.totpSecret.isNotBlank()) {
                VaultCard {
                    TotpLiveRow(
                        secret = data.totpSecret,
                        onCopy = { code -> onCopy("2FA Code", code) },
                    )
                }
            }

            if (data.recoveryEmail.isNotBlank() || data.recoveryPhone.isNotBlank()) {
                VaultCard {
                    Text("Recovery Info", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    if (data.recoveryEmail.isNotBlank()) {
                        DetailCopyRow(
                            "Recovery Email",
                            data.recoveryEmail,
                            onCopy = { onCopy("Recovery Email", data.recoveryEmail) },
                        )
                    }
                    if (data.recoveryPhone.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        DetailCopyRow(
                            "Recovery Phone",
                            data.recoveryPhone,
                            onCopy = { onCopy("Recovery Phone", data.recoveryPhone) },
                        )
                    }
                }
            }

            VaultCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Backup Codes", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showBatchCodesDialog = true }) {
                        Text("Add multiple codes")
                    }
                }
                if (data.backupCodes.isEmpty()) {
                    Text("No backup codes saved.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    data.backupCodes.forEachIndexed { idx, bc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = bc.used,
                                onCheckedChange = { checked ->
                                    val updated = data.backupCodes.toMutableList()
                                    updated[idx] = bc.copy(used = checked)
                                    onUpdatePayload(data.copy(backupCodes = updated))
                                },
                            )
                            Text(
                                text = bc.code,
                                modifier = Modifier.weight(1f),
                                fontFamily = FontFamily.Monospace,
                                textDecoration = if (bc.used) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (bc.used) VaultTextSecondary else MaterialTheme.colorScheme.onSurface,
                            )
                            IconButton(onClick = { onCopy("Backup Code", bc.code) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy backup code")
                            }
                        }
                    }
                }
            }

            if (data.customFields.isNotEmpty()) {
                VaultCard {
                    Text("Custom Fields", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    data.customFields.forEach { cf ->
                        DetailCopyRow(cf.label, cf.value, onCopy = { onCopy(cf.label, cf.value) })
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            if (data.note.isNotBlank()) {
                VaultCard {
                    Text("Note", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(data.note, style = MaterialTheme.typography.bodyLarge)
                }
            }

            if (data.passwordHistory.isNotEmpty()) {
                VaultCard {
                    Text("Password History", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    data.passwordHistory.takeLast(5).reversed().forEach { hist ->
                        DetailCopyRow(
                            label = "Previous",
                            value = hist.password,
                            onCopy = { onCopy("Previous Password", hist.password) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showBatchCodesDialog) {
        AlertDialog(
            onDismissRequest = { showBatchCodesDialog = false },
            title = { Text("Add multiple backup codes") },
            text = {
                OutlinedTextField(
                    value = batchCodesText,
                    onValueChange = { batchCodesText = it },
                    label = { Text("Paste one code per line") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = batchCodesText.lines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { BackupCode(code = it, used = false) }
                        if (parsed.isNotEmpty()) {
                            onUpdatePayload(data.copy(backupCodes = data.backupCodes + parsed))
                        }
                        batchCodesText = ""
                        showBatchCodesDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showBatchCodesDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Move to Trash?") },
            text = { Text("You can restore this login from Trash within 30 days.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                ) { Text("Delete", color = VaultError) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DetailCopyRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodyLarge)
        }
        if (value.isNotBlank()) {
            IconButton(onClick = onCopy) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy $label")
            }
        }
    }
}
