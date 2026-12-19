package com.vault.passmanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultTextSecondary

@Composable
fun LockScreen(
    email: String,
    fingerprintAvailable: Boolean,
    faceAvailable: Boolean,
    busy: Boolean,
    onFingerprintClick: () -> Unit,
    onFaceClick: () -> Unit,
    onUnlockWithPassword: (String) -> Unit,
) {
    val anyBiometric = fingerprintAvailable || faceAvailable
    var showPasswordInput by remember { mutableStateOf(!anyBiometric) }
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
            Spacer(modifier = Modifier.height(28.dp))

            if (!showPasswordInput && anyBiometric) {
                VaultCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "Verify identity to unlock",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (fingerprintAvailable) {
                                OutlinedButton(
                                    onClick = onFingerprintClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(88.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Outlined.Fingerprint,
                                            contentDescription = "Fingerprint Verify",
                                            tint = VaultPrimary,
                                            modifier = Modifier.size(34.dp),
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Fingerprint")
                                    }
                                }
                            }
                            if (faceAvailable) {
                                OutlinedButton(
                                    onClick = onFaceClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(88.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = Icons.Outlined.Face,
                                            contentDescription = "Face Verify",
                                            tint = VaultPrimary,
                                            modifier = Modifier.size(34.dp),
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Face Verify")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                TextButton(
                    onClick = { showPasswordInput = true },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Use master password")
                }
            } else {
                VaultCard {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Master Password") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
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
                }
                if (anyBiometric) {
                    Spacer(modifier = Modifier.height(12.dp))
                    TextButton(
                        onClick = { showPasswordInput = false },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Use Fingerprint / Face Verify")
                    }
                }
            }
        }
    }
}
