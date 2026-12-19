package com.vault.passmanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.ui.components.CategoryIconBadge
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultBorder
import com.vault.passmanager.ui.theme.VaultChipBlueBg
import com.vault.passmanager.ui.theme.VaultChipDark
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultTextSecondary
import com.vault.passmanager.ui.theme.VaultWarning
import com.vault.passmanager.ui.theme.VaultWhite

@Composable
fun VaultScreen(
    logins: List<DecryptedVaultItem.Login>,
    onEntryClick: (String) -> Unit,
    onAddClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onCopyPassword: (DecryptedVaultItem.Login) -> Unit,
    onDeleteEntry: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var favoritesOnly by remember { mutableStateOf(false) }

    val categories = listOf("All", "Website", "App", "Account")

    val filtered = remember(logins, query, selectedCategory, favoritesOnly) {
        logins.filter { item ->
            val catMatch = selectedCategory == "All" ||
                item.data.resolvedCategory().equals(selectedCategory, ignoreCase = true)
            val favMatch = !favoritesOnly || item.data.favorite
            val q = query.trim().lowercase()
            val queryMatch = q.isEmpty() ||
                item.data.site.lowercase().contains(q) ||
                item.data.username.lowercase().contains(q) ||
                item.data.url.lowercase().contains(q)
            catMatch && favMatch && queryMatch
        }.sortedWith(
            compareByDescending<DecryptedVaultItem.Login> { it.data.favorite }
                .thenByDescending { it.updatedAt },
        )
    }

    GlassBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "My Vault",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = VaultPrimary,
                        ) {
                            Text(
                                text = "${logins.size} Saved",
                                color = VaultWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Search + Filter square button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.9f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.9f),
                            focusedBorderColor = VaultPrimary,
                            unfocusedBorderColor = VaultBorder,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = { favoritesOnly = !favoritesOnly },
                        shape = RoundedCornerShape(14.dp),
                        color = if (favoritesOnly) VaultChipBlueBg else Color.White.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, if (favoritesOnly) VaultPrimary else VaultBorder),
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.FilterList,
                                contentDescription = "Filter favorites",
                                tint = if (favoritesOnly) VaultPrimary else VaultTextSecondary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Category chips (All, Website, App, Account)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val selected = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) VaultChipDark else VaultChipBlueBg,
                        ) {
                            Text(
                                text = if (cat == "All") "All tags" else cat,
                                color = if (selected) VaultWhite else VaultPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(filtered, key = { _, item -> item.id }) { index, item ->
                        LoginListRow(
                            item = item,
                            isNew = index == 0,
                            onClick = { onEntryClick(item.id) },
                            onCopyPassword = { onCopyPassword(item) },
                            onDelete = { onDeleteEntry(item.id) },
                        )
                    }

                    if (filtered.isEmpty()) {
                        item {
                            VaultCard {
                                Text(
                                    text = "No passwords found. Tap + Add Password below.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            // Centered pill CTA button at the bottom
            Button(
                onClick = onAddClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .height(48.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Password", fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun LoginListRow(
    item: DecryptedVaultItem.Login,
    isNew: Boolean,
    onClick: () -> Unit,
    onCopyPassword: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cat = item.data.resolvedCategory()

    Box(modifier = Modifier.fillMaxWidth()) {
        VaultCard(
            modifier = Modifier.clickable(onClick = onClick),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIconBadge(category = cat)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.data.site,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (item.data.favorite) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Outlined.Star,
                                contentDescription = "Favorite",
                                tint = VaultWarning,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val sub = buildString {
                        if (item.data.username.isNotBlank()) append(item.data.username)
                        else append(cat.replaceFirstChar { it.uppercase() })
                        append(" • ")
                        append(item.updatedAt.take(10))
                    }
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Options", tint = VaultTextSecondary)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("View details") },
                            onClick = {
                                menuExpanded = false
                                onClick()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Copy password") },
                            onClick = {
                                menuExpanded = false
                                onCopyPassword()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Move to Trash") },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }

        if (isNew) {
            Text(
                text = "NEW",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = VaultPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFDCE7FF))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}
