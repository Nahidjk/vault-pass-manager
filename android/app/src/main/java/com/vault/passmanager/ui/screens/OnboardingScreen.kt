package com.vault.passmanager.ui.screens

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.passmanager.crypto.PasswordGenerator
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultSuccess
import com.vault.passmanager.ui.theme.VaultSurface
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWarning

@Composable
fun OnboardingScreen(
    initialApiKey: String,
    initialProjectId: String,
    initialAppId: String,
    isFirebaseConfigured: Boolean,
    busy: Boolean,
    onSaveFirebaseConfig: (apiKey: String, projectId: String, appId: String) -> Unit,
    onRegister: (email: String, password: String) -> Unit,
    onLogin: (email: String, password: String) -> Unit,
) {
    var isRegisterMode by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var masterPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showFirebaseDialog by remember { mutableStateOf(false) }

    var apiKey by remember { mutableStateOf(initialApiKey) }
    var projectId by remember { mutableStateOf(initialProjectId) }
    var appId by remember { mutableStateOf(initialAppId) }

    val (strengthProgress, strengthLabel) = remember(masterPassword) {
        PasswordGenerator.estimateStrength(masterPassword)
    }
    val strengthColor = when {
        strengthProgress >= 0.9f -> VaultSuccess
        strengthProgress >= 0.6f -> VaultPrimary
        strengthProgress >= 0.4f -> VaultWarning
        else -> VaultError
    }

    GlassBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("Vault Password Manager", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Zero-knowledge encrypted vault synced 24/7 with Firebase.",
                style = MaterialTheme.typography.bodyMedium,
            )

            VaultCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Firebase Cloud", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (isFirebaseConfigured) "Connected ($initialProjectId)" else "Not configured yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isFirebaseConfigured) VaultSuccess else VaultError,
                        )
                    }
                    OutlinedButton(onClick = { showFirebaseDialog = true }) {
                        Text(if (isFirebaseConfigured) "Edit" else "Setup")
                    }
                }
            }

            VaultCard {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = isRegisterMode,
                        onClick = { isRegisterMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text("Create Account") }
                    SegmentedButton(
                        selected = !isRegisterMode,
                        onClick = { isRegisterMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text("Sign In") }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = masterPassword,
                    onValueChange = { masterPassword = it },
                    label = { Text("Master Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isRegisterMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Password strength", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                strengthLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = strengthColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { strengthProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = strengthColor,
                            trackColor = VaultSurface,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm Master Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (isRegisterMode) {
                VaultCard {
                    Text(
                        text = "Important",
                        style = MaterialTheme.typography.titleMedium,
                        color = VaultError,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "If you forget the master password, your data cannot be recovered.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VaultTextSecondary,
                    )
                }
            }

            val canSubmit = !busy && isFirebaseConfigured && email.isNotBlank() &&
                masterPassword.length >= 8 && (!isRegisterMode || masterPassword == confirmPassword)

            Button(
                onClick = {
                    if (isRegisterMode) {
                        onRegister(email, masterPassword)
                    } else {
                        onLogin(email, masterPassword)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(if (busy) "Please wait..." else if (isRegisterMode) "Create Vault" else "Sign In")
            }
        }
    }

    if (showFirebaseDialog) {
        AlertDialog(
            onDismissRequest = { showFirebaseDialog = false },
            title = { Text("Firebase Project Setup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your Firebase Web/Android config from Firebase Console > Project Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (AIza...)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = projectId,
                        onValueChange = { projectId = it },
                        label = { Text("Project ID") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = appId,
                        onValueChange = { appId = it },
                        label = { Text("App ID (1:...:web:... or android:...)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = apiKey.isNotBlank() && projectId.isNotBlank() && appId.isNotBlank(),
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
}
