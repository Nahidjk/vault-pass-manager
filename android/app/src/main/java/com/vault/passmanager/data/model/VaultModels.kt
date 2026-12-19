package com.vault.passmanager.data.model

import kotlinx.serialization.Serializable

@Serializable
data class BackupCode(
    val code: String,
    val used: Boolean = false,
)

@Serializable
data class CustomField(
    val label: String,
    val value: String,
)

@Serializable
data class PasswordHistoryItem(
    val password: String,
    val changedAt: Long,
)

@Serializable
data class LoginPayload(
    val site: String,
    val category: String = "", // "website" | "app" | "account"
    val url: String = "",
    val packageName: String = "",
    val username: String = "",
    val password: String = "",
    val recoveryEmail: String = "",
    val recoveryPhone: String = "",
    val backupCodes: List<BackupCode> = emptyList(),
    val totpSecret: String = "",
    val note: String = "",
    val customFields: List<CustomField> = emptyList(),
    val folder: String = "General",
    val favorite: Boolean = false,
    val passwordHistory: List<PasswordHistoryItem> = emptyList(),
) {
    fun resolvedCategory(): String {
        if (category.isNotBlank()) return category.lowercase()
        if (packageName.isNotBlank()) return "app"
        if (url.isNotBlank()) return "website"
        return "account"
    }
}

@Serializable
data class NotePayload(
    val title: String,
    val body: String,
    val folder: String = "General",
    val favorite: Boolean = false,
)

@Serializable
data class EncryptedBackupEntry(
    val id: String,
    val type: String,
    val ciphertext: String,
    val nonce: String,
    val updatedAt: String,
    val deleted: Boolean = false,
    val deletedAt: String? = null,
)

@Serializable
data class EncryptedBackupFile(
    val version: Int = 1,
    val kdfSalt: String,
    val exportedAt: String,
    val entries: List<EncryptedBackupEntry>,
)

data class ActivityDto(
    val id: String,
    val client: String,
    val device: String,
    val time: String,
)

sealed class DecryptedVaultItem {
    abstract val id: String
    abstract val updatedAt: String
    abstract val deleted: Boolean
    abstract val deletedAt: String?
    abstract val pendingSync: Boolean

    data class Login(
        override val id: String,
        val data: LoginPayload,
        override val updatedAt: String,
        override val deleted: Boolean,
        override val deletedAt: String?,
        override val pendingSync: Boolean,
    ) : DecryptedVaultItem()

    data class Note(
        override val id: String,
        val data: NotePayload,
        override val updatedAt: String,
        override val deleted: Boolean,
        override val deletedAt: String?,
        override val pendingSync: Boolean,
    ) : DecryptedVaultItem()
}
