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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.passmanager.crypto.PasswordGenerator
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultSuccess
import com.vault.passmanager.ui.theme.VaultSurface
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWarning
import com.vault.passmanager.ui.theme.VaultWhite

@Composable
fun OnboardingScreen(
    initialServerUrl: String,
    busy: Boolean,
    onRegister: (email: String, password: String, serverUrl: String) -> Unit,
    onLogin: (email: String, password: String, serverUrl: String) -> Unit,
) {
    var isRegisterMode by remember { mutableStateOf(true) }
    var serverUrl by remember { mutableStateOf(initialServerUrl) }
    var email by remember { mutableStateOf("") }
    var masterPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    val (strengthProgress, strengthLabel) = remember(masterPassword) {
        PasswordGenerator.estimateStrength(masterPassword)
    }
    val strengthColor = when {
        strengthProgress >= 0.9f -> VaultSuccess
        strengthProgress >= 0.6f -> VaultPrimary
        strengthProgress >= 0.4f -> VaultWarning
        else -> VaultError
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VaultWhite)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text("Vault Password Manager", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Self-hosted, zero-knowledge encryption on your own server.",
            style = MaterialTheme.typography.bodyMedium,
        )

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

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("Server URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = masterPassword,
            onValueChange = { masterPassword = it },
            label = { Text("Master Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )

        if (isRegisterMode) {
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

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm Master Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )

            VaultCard(containerColor = VaultSurface) {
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

        val canSubmit = !busy && email.isNotBlank() && masterPassword.length >= 8 &&
            serverUrl.isNotBlank() && (!isRegisterMode || masterPassword == confirmPassword)

        Button(
            onClick = {
                if (isRegisterMode) {
                    onRegister(email, masterPassword, serverUrl)
                } else {
                    onLogin(email, masterPassword, serverUrl)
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
