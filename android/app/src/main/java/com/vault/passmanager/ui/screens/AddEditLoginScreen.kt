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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.vault.passmanager.crypto.PasswordGenerator
import com.vault.passmanager.data.model.BackupCode
import com.vault.passmanager.data.model.CustomField
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.data.model.PasswordHistoryItem
import com.vault.passmanager.ui.theme.VaultWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditLoginScreen(
    existingPayload: LoginPayload?,
    onBack: () -> Unit,
    onSave: (LoginPayload) -> Unit,
) {
    var site by remember { mutableStateOf(existingPayload?.site.orEmpty()) }
    var category by remember { mutableStateOf(existingPayload?.resolvedCategory() ?: "website") }
    var url by remember { mutableStateOf(existingPayload?.url.orEmpty()) }
    var packageName by remember { mutableStateOf(existingPayload?.packageName.orEmpty()) }
    var username by remember { mutableStateOf(existingPayload?.username.orEmpty()) }
    var password by remember { mutableStateOf(existingPayload?.password.orEmpty()) }
    var recoveryEmail by remember { mutableStateOf(existingPayload?.recoveryEmail.orEmpty()) }
    var recoveryPhone by remember { mutableStateOf(existingPayload?.recoveryPhone.orEmpty()) }
    var totpSecret by remember { mutableStateOf(existingPayload?.totpSecret.orEmpty()) }
    var folder by remember { mutableStateOf(existingPayload?.folder ?: "General") }
    var favorite by remember { mutableStateOf(existingPayload?.favorite ?: false) }
    var note by remember { mutableStateOf(existingPayload?.note.orEmpty()) }
    var backupCodesText by remember {
        mutableStateOf(existingPayload?.backupCodes?.joinToString("\n") { it.code }.orEmpty())
    }
    var customFields by remember { mutableStateOf(existingPayload?.customFields.orEmpty()) }
    var newFieldLabel by remember { mutableStateOf("") }
    var newFieldValue by remember { mutableStateOf("") }

    Scaffold(
        containerColor = VaultWhite,
        topBar = {
            TopAppBar(
                title = { Text(if (existingPayload == null) "Add Password" else "Edit Password") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VaultWhite),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("website" to "Website", "app" to "App", "account" to "Account").forEachIndexed { idx, (key, label) ->
                    SegmentedButton(
                        selected = category == key,
                        onClick = { category = key },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    ) { Text(label) }
                }
            }
            OutlinedTextField(
                value = site,
                onValueChange = { site = it },
                label = { Text("Site or App Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Website URL (e.g. https://github.com)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = packageName,
                onValueChange = { packageName = it },
                label = { Text("Android Package Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username / Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { password = PasswordGenerator.generate(length = 18) },
                    modifier = Modifier.height(52.dp),
                ) {
                    Text("Generate")
                }
            }

            OutlinedTextField(
                value = totpSecret,
                onValueChange = { totpSecret = it },
                label = { Text("TOTP 2FA Secret (Base32)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = recoveryEmail,
                onValueChange = { recoveryEmail = it },
                label = { Text("Recovery Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = recoveryPhone,
                onValueChange = { recoveryPhone = it },
                label = { Text("Recovery Phone Number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = backupCodesText,
                onValueChange = { backupCodesText = it },
                label = { Text("Backup Codes (one per line)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = folder,
                onValueChange = { folder = it },
                label = { Text("Folder") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Favorite")
                Switch(checked = favorite, onCheckedChange = { favorite = it })
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // Custom fields
            customFields.forEachIndexed { idx, cf ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${cf.label}: ${cf.value}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { customFields = customFields.toMutableList().apply { removeAt(idx) } }) {
                        Text("Remove")
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newFieldLabel,
                    onValueChange = { newFieldLabel = it },
                    label = { Text("Field name") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = newFieldValue,
                    onValueChange = { newFieldValue = it },
                    label = { Text("Value") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                TextButton(
                    onClick = {
                        if (newFieldLabel.isNotBlank() && newFieldValue.isNotBlank()) {
                            customFields = customFields + CustomField(newFieldLabel.trim(), newFieldValue.trim())
                            newFieldLabel = ""
                            newFieldValue = ""
                        }
                    },
                ) { Text("Add") }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val existingMap = existingPayload?.backupCodes?.associateBy { it.code }.orEmpty()
                    val parsedCodes = backupCodesText.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .map { code -> BackupCode(code = code, used = existingMap[code]?.used ?: false) }

                    val history = existingPayload?.passwordHistory.orEmpty().toMutableList()
                    if (existingPayload != null && existingPayload.password.isNotBlank() && existingPayload.password != password) {
                        history.add(PasswordHistoryItem(existingPayload.password, System.currentTimeMillis()))
                    }

                    onSave(
                        LoginPayload(
                            site = site.trim(),
                            category = category,
                            url = url.trim(),
                            packageName = packageName.trim(),
                            username = username.trim(),
                            password = password,
                            recoveryEmail = recoveryEmail.trim(),
                            recoveryPhone = recoveryPhone.trim(),
                            backupCodes = parsedCodes,
                            totpSecret = totpSecret.trim(),
                            note = note,
                            customFields = customFields,
                            folder = folder.trim().ifBlank { "General" },
                            favorite = favorite,
                            passwordHistory = history,
                        ),
                    )
                },
                enabled = site.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Save Password")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
