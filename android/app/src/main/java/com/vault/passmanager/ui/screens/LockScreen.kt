package com.vault.passmanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultTextSecondary

@Composable
fun LockScreen(
    email: String,
    biometricAvailable: Boolean,
    busy: Boolean,
    onBiometricClick: () -> Unit,
    onUnlockWithPassword: (String) -> Unit,
) {
    var showPasswordInput by remember { mutableStateOf(!biometricAvailable) }
    var password by remember { mutableStateOf("") }

    GlassBackground {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Vault Locked", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text(email, style = MaterialTheme.typography.bodyMedium, color = VaultTextSecondary)
        Spacer(modifier = Modifier.height(36.dp))

        if (!showPasswordInput && biometricAvailable) {
            IconButton(
                onClick = onBiometricClick,
                modifier = Modifier.size(96.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = "Unlock with fingerprint",
                    tint = VaultPrimary,
                    modifier = Modifier.size(72.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("Tap fingerprint to unlock", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(24.dp))
            TextButton(
                onClick = { showPasswordInput = true },
                modifier = Modifier.height(48.dp),
            ) {
                Text("Use master password")
            }
        } else {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Master Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { onUnlockWithPassword(password) },
                enabled = !busy && password.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(if (busy) "Unlocking..." else "Unlock")
            }
            if (biometricAvailable) {
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = {
                        showPasswordInput = false
                        onBiometricClick()
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Use fingerprint instead")
                }
            }
        }
    }
    }
}
