package com.vault.passmanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.ui.components.LetterAvatar
import com.vault.passmanager.ui.theme.VaultBorder
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultSurface
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWarning
import com.vault.passmanager.ui.theme.VaultWhite

@Composable
fun VaultScreen(
    logins: List<DecryptedVaultItem.Login>,
    onEntryClick: (String) -> Unit,
    onAddClick: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }

    val folders = remember(logins) {
        listOf("All") + logins.map { it.data.folder.ifBlank { "General" } }.distinct().sorted()
    }

    val filtered = remember(logins, query, selectedFolder) {
        logins.filter { item ->
            val matchesFolder = selectedFolder == "All" ||
                item.data.folder.ifBlank { "General" } == selectedFolder
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.data.site.lowercase().contains(q) ||
                item.data.username.lowercase().contains(q) ||
                item.data.url.lowercase().contains(q)
            matchesFolder && matchesQuery
        }.sortedWith(compareByDescending<DecryptedVaultItem.Login> { it.data.favorite }.thenBy { it.data.site.lowercase() })
    }

    val favorites = filtered.filter { it.data.favorite }
    val others = filtered.filter { !it.data.favorite }

    Scaffold(
        containerColor = VaultWhite,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = VaultPrimary,
                contentColor = VaultWhite,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add password")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("Passwords", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search passwords") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VaultSurface,
                    unfocusedContainerColor = VaultSurface,
                    focusedBorderColor = VaultPrimary,
                    unfocusedBorderColor = VaultSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                folders.forEach { folder ->
                    FilterChip(
                        selected = selectedFolder == folder,
                        onClick = { selectedFolder = folder },
                        label = { Text(folder) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (favorites.isNotEmpty()) {
                    item {
                        Text(
                            text = "Favorites",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(favorites, key = { "fav_${it.id}" }) { item ->
                        LoginListRow(item = item, onClick = { onEntryClick(item.id) })
                    }
                }

                if (others.isNotEmpty()) {
                    item {
                        Text(
                            text = if (favorites.isNotEmpty()) "All Passwords" else "Saved Passwords",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaultTextSecondary,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(others, key = { it.id }) { item ->
                        LoginListRow(item = item, onClick = { onEntryClick(item.id) })
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = "No passwords found. Tap + to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 32.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginListRow(
    item: DecryptedVaultItem.Login,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VaultWhite),
        border = BorderStroke(1.dp, VaultBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LetterAvatar(name = item.data.site)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.data.site,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.data.username.isNotBlank()) {
                    Text(
                        text = item.data.username,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (item.data.favorite) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = "Favorite",
                    tint = VaultWarning,
                )
            }
        }
    }
}
