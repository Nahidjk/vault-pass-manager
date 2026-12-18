package com.vault.passmanager.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "entries")
data class EntryEntity(
    @PrimaryKey val id: String,
    val type: String, // "login" | "note"
    val ciphertext: String,
    val nonce: String,
    val updatedAt: String,
    val deleted: Boolean = false,
    val deletedAt: String? = null,
    val pendingSync: Boolean = false,
    val pendingAction: String? = null, // "CREATE" | "UPDATE" | "DELETE" | "RESTORE" | null
)
