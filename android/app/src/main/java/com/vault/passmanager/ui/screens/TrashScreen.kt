package com.vault.passmanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    deletedItems: List<DecryptedVaultItem>,
    onBack: () -> Unit,
    onRestore: (String) -> Unit,
) {
    Scaffold(
        containerColor = VaultWhite,
        topBar = {
            TopAppBar(
                title = { Text("Trash") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Deleted items are kept for 30 days and then automatically purged.",
                style = MaterialTheme.typography.bodyMedium,
                color = VaultTextSecondary,
            )

            if (deletedItems.isEmpty()) {
                Text("Trash is empty.", style = MaterialTheme.typography.bodyLarge)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(deletedItems, key = { it.id }) { item ->
                        val title = when (item) {
                            is DecryptedVaultItem.Login -> item.data.site
                            is DecryptedVaultItem.Note -> item.data.title
                        }
                        val subtitle = when (item) {
                            is DecryptedVaultItem.Login -> item.data.username
                            is DecryptedVaultItem.Note -> "Secure Note"
                        }
                        VaultCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium)
                                    Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                                }
                                TextButton(onClick = { onRestore(item.id) }) {
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
