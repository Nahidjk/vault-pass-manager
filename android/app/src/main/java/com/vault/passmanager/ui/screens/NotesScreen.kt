package com.vault.passmanager.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.data.model.NotePayload
import com.vault.passmanager.ui.components.CategoryIconBadge
import com.vault.passmanager.ui.components.GlassBackground
import com.vault.passmanager.ui.components.VaultCard
import com.vault.passmanager.ui.theme.VaultBorder
import com.vault.passmanager.ui.theme.VaultError
import com.vault.passmanager.ui.theme.VaultPrimary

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

    GlassBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "My notes",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(12.dp))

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
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filtered, key = { it.id }) { note ->
                        VaultCard(
                            modifier = Modifier.clickable {
                                editingNote = note
                                isCreating = false
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryIconBadge(category = "note")
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        note.data.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        note.data.body.ifBlank { note.updatedAt.take(10) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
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

            Button(
                onClick = {
                    editingNote = null
                    isCreating = true
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VaultPrimary),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .height(48.dp),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Note", fontWeight = FontWeight.Medium)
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
