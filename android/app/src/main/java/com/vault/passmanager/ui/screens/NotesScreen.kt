package com.vault.passmanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.vault.passmanager.data.model.NotePayload
import com.vault.passmanager.ui.theme.VaultBorder
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultPrimary
import com.vault.passmanager.ui.theme.VaultSurface
import com.vault.passmanager.ui.theme.VaultWhite

@Composable
fun NotesScreen(
    notes: List<DecryptedVaultItem.Note>,
    onSaveNote: (id: String?, payload: NotePayload) -> Unit,
    onDeleteNote: (id: String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<DecryptedVaultItem.Note?>(null) }
    var isCreating by remember { mutableStateOf(false) }

    val filtered = remember(notes, query) {
        val q = query.trim().lowercase()
        notes.filter {
            q.isEmpty() || it.data.title.lowercase().contains(q) || it.data.body.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = VaultWhite,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    isCreating = true
                },
                containerColor = VaultPrimary,
                contentColor = VaultWhite,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add note")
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
            Text("Secure Notes", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search notes") },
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
            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingNote = note
                                isCreating = false
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = VaultWhite),
                        border = BorderStroke(1.dp, VaultBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    note.data.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    note.data.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete note", tint = VaultError)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isCreating || editingNote != null) {
        var title by remember(editingNote, isCreating) { mutableStateOf(editingNote?.data?.title.orEmpty()) }
        var body by remember(editingNote, isCreating) { mutableStateOf(editingNote?.data?.body.orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                isCreating = false
                editingNote = null
            },
            title = { Text(if (editingNote == null) "New Secure Note" else "Edit Secure Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Note") },
                        minLines = 5,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = title.isNotBlank(),
                    onClick = {
                        onSaveNote(
                            editingNote?.id,
                            NotePayload(title = title.trim(), body = body),
                        )
                        isCreating = false
                        editingNote = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        isCreating = false
                        editingNote = null
                    },
                ) { Text("Cancel") }
            },
        )
    }
}
