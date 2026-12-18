package com.vault.passmanager.data.repository

import android.os.Build
import android.util.Base64
import com.vault.passmanager.crypto.CryptoManager
import com.vault.passmanager.data.local.EntryDao
import com.vault.passmanager.data.local.EntryEntity
import com.vault.passmanager.data.local.PreferencesManager
import com.vault.passmanager.data.model.ActivityDto
import com.vault.passmanager.data.model.ChangePasswordRequest
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.data.model.EncryptedBackupEntry
import com.vault.passmanager.data.model.EncryptedBackupFile
import com.vault.passmanager.data.model.EntryCreateRequest
import com.vault.passmanager.data.model.EntryUpdateRequest
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.data.model.LoginRequest
import com.vault.passmanager.data.model.NotePayload
import com.vault.passmanager.data.model.RegisterRequest
import com.vault.passmanager.data.remote.VaultApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultRepository @Inject constructor(
    private val api: VaultApi,
    private val entryDao: EntryDao,
    private val prefs: PreferencesManager,
    private val json: Json,
) {
    private var encryptionKey: ByteArray? = null

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    fun hasEncryptionKey(): Boolean = encryptionKey != null

    fun lock() {
        encryptionKey?.fill(0)
        encryptionKey = null
        _isUnlocked.value = false
    }

    fun observeDecryptedEntries(): Flow<List<DecryptedVaultItem>> {
        return entryDao.observeAll().map { list ->
            val key = encryptionKey ?: return@map emptyList()
            list.mapNotNull { entity -> decryptEntity(key, entity) }
        }
    }

    suspend fun getDecryptedLogins(): List<DecryptedVaultItem.Login> = withContext(Dispatchers.IO) {
        val key = encryptionKey ?: return@withContext emptyList()
        entryDao.getAll()
            .filter { !it.deleted && it.type == "login" }
            .mapNotNull { decryptEntity(key, it) as? DecryptedVaultItem.Login }
    }

    private fun decryptEntity(key: ByteArray, entity: EntryEntity): DecryptedVaultItem? {
        return try {
            val plaintext = CryptoManager.decrypt(key, entity.ciphertext, entity.nonce)
            if (entity.type == "login") {
                DecryptedVaultItem.Login(
                    id = entity.id,
                    data = json.decodeFromString<LoginPayload>(plaintext),
                    updatedAt = entity.updatedAt,
                    deleted = entity.deleted,
                    deletedAt = entity.deletedAt,
                    pendingSync = entity.pendingSync,
                )
            } else {
                DecryptedVaultItem.Note(
                    id = entity.id,
                    data = json.decodeFromString<NotePayload>(plaintext),
                    updatedAt = entity.updatedAt,
                    deleted = entity.deleted,
                    deletedAt = entity.deletedAt,
                    pendingSync = entity.pendingSync,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun register(email: String, masterPassword: String, serverUrl: String) = withContext(Dispatchers.IO) {
        prefs.serverUrl = serverUrl
        val salt = CryptoManager.generateSalt()
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)
        val authKeyB64 = Base64.encodeToString(keys.authKey, Base64.NO_WRAP)

        val token = api.register(
            RegisterRequest(email = email.trim().lowercase(), kdfSalt = saltB64, authKey = authKeyB64),
        )
        prefs.userEmail = email.trim().lowercase()
        prefs.kdfSaltB64 = saltB64
        prefs.accessToken = token.accessToken

        encryptionKey = keys.encryptionKey
        _isUnlocked.value = true
    }

    suspend fun login(email: String, masterPassword: String, serverUrl: String) = withContext(Dispatchers.IO) {
        prefs.serverUrl = serverUrl
        val cleanEmail = email.trim().lowercase()
        val saltResp = api.getSalt(cleanEmail)
        val salt = Base64.decode(saltResp.kdfSalt, Base64.DEFAULT)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)
        val authKeyB64 = Base64.encodeToString(keys.authKey, Base64.NO_WRAP)

        val token = api.login(
            LoginRequest(
                email = cleanEmail,
                authKey = authKeyB64,
                client = "app",
                device = "${Build.MANUFACTURER} ${Build.MODEL}",
            ),
        )
        prefs.userEmail = cleanEmail
        prefs.kdfSaltB64 = saltResp.kdfSalt
        prefs.accessToken = token.accessToken

        encryptionKey = keys.encryptionKey
        _isUnlocked.value = true
        runCatching { sync() }
    }

    suspend fun unlockWithMasterPassword(masterPassword: String): Boolean = withContext(Dispatchers.IO) {
        val saltB64 = prefs.kdfSaltB64 ?: return@withContext false
        val salt = Base64.decode(saltB64, Base64.DEFAULT)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)

        // Verify against local cached entry if present, or online login
        val cached = entryDao.getAll().firstOrNull()
        if (cached != null) {
            try {
                CryptoManager.decrypt(keys.encryptionKey, cached.ciphertext, cached.nonce)
                encryptionKey = keys.encryptionKey
                _isUnlocked.value = true
                runCatching { sync() }
                return@withContext true
            } catch (_: Exception) {
                return@withContext false
            }
        } else {
            val email = prefs.userEmail ?: return@withContext false
            val authKeyB64 = Base64.encodeToString(keys.authKey, Base64.NO_WRAP)
            return@withContext try {
                val token = api.login(
                    LoginRequest(
                        email = email,
                        authKey = authKeyB64,
                        client = "app",
                        device = "${Build.MANUFACTURER} ${Build.MODEL}",
                    ),
                )
                prefs.accessToken = token.accessToken
                encryptionKey = keys.encryptionKey
                _isUnlocked.value = true
                runCatching { sync() }
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun enableBiometricWithCipher(cipher: Cipher) {
        val key = encryptionKey ?: return
        val (wrapped, iv) = CryptoManager.wrapKeyWithBiometricCipher(cipher, key)
        prefs.wrappedVaultKeyB64 = wrapped
        prefs.wrappedVaultKeyIvB64 = iv
        prefs.biometricEnabled = true
    }

    fun unlockWithBiometricCipher(cipher: Cipher): Boolean {
        val wrapped = prefs.wrappedVaultKeyB64 ?: return false
        return try {
            encryptionKey = CryptoManager.unwrapKeyWithBiometricCipher(cipher, wrapped)
            _isUnlocked.value = true
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun saveLogin(id: String?, payload: LoginPayload): String = withContext(Dispatchers.IO) {
        val key = encryptionKey ?: error("Vault is locked")
        val entryId = id ?: UUID.randomUUID().toString()
        val nowIso = Instant.now().toString()
        val encrypted = CryptoManager.encrypt(key, json.encodeToString(payload))

        val action = if (id == null) "CREATE" else "UPDATE"
        entryDao.upsert(
            EntryEntity(
                id = entryId,
                type = "login",
                ciphertext = encrypted.ciphertextB64,
                nonce = encrypted.nonceB64,
                updatedAt = nowIso,
                deleted = false,
                deletedAt = null,
                pendingSync = true,
                pendingAction = action,
            ),
        )
        runCatching { sync() }
        entryId
    }

    suspend fun saveNote(id: String?, payload: NotePayload): String = withContext(Dispatchers.IO) {
        val key = encryptionKey ?: error("Vault is locked")
        val entryId = id ?: UUID.randomUUID().toString()
        val nowIso = Instant.now().toString()
        val encrypted = CryptoManager.encrypt(key, json.encodeToString(payload))

        val action = if (id == null) "CREATE" else "UPDATE"
        entryDao.upsert(
            EntryEntity(
                id = entryId,
                type = "note",
                ciphertext = encrypted.ciphertextB64,
                nonce = encrypted.nonceB64,
                updatedAt = nowIso,
                deleted = false,
                deletedAt = null,
                pendingSync = true,
                pendingAction = action,
            ),
        )
        runCatching { sync() }
        entryId
    }

    suspend fun softDelete(id: String) = withContext(Dispatchers.IO) {
        val existing = entryDao.getById(id) ?: return@withContext
        val nowIso = Instant.now().toString()
        entryDao.upsert(
            existing.copy(
                deleted = true,
                deletedAt = nowIso,
                updatedAt = nowIso,
                pendingSync = true,
                pendingAction = "DELETE",
            ),
        )
        runCatching { sync() }
    }

    suspend fun restore(id: String) = withContext(Dispatchers.IO) {
        val existing = entryDao.getById(id) ?: return@withContext
        val nowIso = Instant.now().toString()
        entryDao.upsert(
            existing.copy(
                deleted = false,
                deletedAt = null,
                updatedAt = nowIso,
                pendingSync = true,
                pendingAction = "RESTORE",
            ),
        )
        runCatching { sync() }
    }

    suspend fun sync() = withContext(Dispatchers.IO) {
        if (prefs.accessToken.isNullOrBlank()) return@withContext

        // 1. Auto-purge expired trash (>30 days) locally
        val cutoff = Instant.now().minus(30, ChronoUnit.DAYS).toString()
        entryDao.purgeExpiredTrash(cutoff)

        // 2. Push pending local changes
        val pending = entryDao.getPendingSync()
        for (item in pending) {
            try {
                val remoteDto = when (item.pendingAction) {
                    "CREATE" -> api.createEntry(
                        EntryCreateRequest(
                            id = item.id,
                            type = item.type,
                            ciphertext = item.ciphertext,
                            nonce = item.nonce,
                            updatedAt = item.updatedAt,
                        ),
                    )
                    "UPDATE" -> api.updateEntry(
                        item.id,
                        EntryUpdateRequest(
                            type = item.type,
                            ciphertext = item.ciphertext,
                            nonce = item.nonce,
                            updatedAt = item.updatedAt,
                        ),
                    )
                    "DELETE" -> api.deleteEntry(item.id)
                    "RESTORE" -> api.restoreEntry(item.id)
                    else -> null
                }
                if (remoteDto != null) {
                    entryDao.upsert(
                        EntryEntity(
                            id = remoteDto.id,
                            type = remoteDto.type,
                            ciphertext = remoteDto.ciphertext,
                            nonce = remoteDto.nonce,
                            updatedAt = remoteDto.updatedAt,
                            deleted = remoteDto.deleted,
                            deletedAt = remoteDto.deletedAt,
                            pendingSync = false,
                            pendingAction = null,
                        ),
                    )
                }
            } catch (_: Exception) {
                // Keep pendingSync = true for next retry
            }
        }

        // 3. Pull remote entries (last-modified wins)
        val remoteEntries = api.getEntries(prefs.lastSyncIso)
        for (remote in remoteEntries) {
            val local = entryDao.getById(remote.id)
            if (local == null || !local.pendingSync || remote.updatedAt >= local.updatedAt) {
                entryDao.upsert(
                    EntryEntity(
                        id = remote.id,
                        type = remote.type,
                        ciphertext = remote.ciphertext,
                        nonce = remote.nonce,
                        updatedAt = remote.updatedAt,
                        deleted = remote.deleted,
                        deletedAt = remote.deletedAt,
                        pendingSync = false,
                        pendingAction = null,
                    ),
                )
            }
        }
        prefs.lastSyncIso = Instant.now().toString()
    }

    suspend fun getLoginActivity(): List<ActivityDto> = withContext(Dispatchers.IO) {
        api.getActivity()
    }

    suspend fun exportEncryptedBackup(): String = withContext(Dispatchers.IO) {
        val salt = prefs.kdfSaltB64 ?: error("Missing KDF salt")
        val all = entryDao.getAll().map {
            EncryptedBackupEntry(
                id = it.id,
                type = it.type,
                ciphertext = it.ciphertext,
                nonce = it.nonce,
                updatedAt = it.updatedAt,
                deleted = it.deleted,
                deletedAt = it.deletedAt,
            )
        }
        val backup = EncryptedBackupFile(
            version = 1,
            kdfSalt = salt,
            exportedAt = Instant.now().toString(),
            entries = all,
        )
        json.encodeToString(backup)
    }

    suspend fun importEncryptedBackup(backupJson: String, masterPasswordForBackup: String? = null): Int =
        withContext(Dispatchers.IO) {
            val backup = json.decodeFromString<EncryptedBackupFile>(backupJson)
            val currentKey = encryptionKey ?: error("Vault is locked")

            val backupKey = if (masterPasswordForBackup != null) {
                val salt = Base64.decode(backup.kdfSalt, Base64.DEFAULT)
                CryptoManager.deriveKeys(masterPasswordForBackup, salt).encryptionKey
            } else {
                currentKey
            }

            var imported = 0
            for (item in backup.entries) {
                val plaintext = CryptoManager.decrypt(backupKey, item.ciphertext, item.nonce)
                val reEncrypted = CryptoManager.encrypt(currentKey, plaintext)
                entryDao.upsert(
                    EntryEntity(
                        id = item.id,
                        type = item.type,
                        ciphertext = reEncrypted.ciphertextB64,
                        nonce = reEncrypted.nonceB64,
                        updatedAt = item.updatedAt,
                        deleted = item.deleted,
                        deletedAt = item.deletedAt,
                        pendingSync = true,
                        pendingAction = "CREATE",
                    ),
                )
                imported++
            }
            runCatching { sync() }
            imported
        }

    suspend fun changeMasterPassword(oldPassword: String, newPassword: String): Boolean =
        withContext(Dispatchers.IO) {
            val oldSaltB64 = prefs.kdfSaltB64 ?: return@withContext false
            val oldKeys = CryptoManager.deriveKeys(oldPassword, Base64.decode(oldSaltB64, Base64.DEFAULT))
            val currentKey = encryptionKey ?: return@withContext false
            if (!oldKeys.encryptionKey.contentEquals(currentKey)) return@withContext false

            val newSalt = CryptoManager.generateSalt()
            val newSaltB64 = Base64.encodeToString(newSalt, Base64.NO_WRAP)
            val newKeys = CryptoManager.deriveKeys(newPassword, newSalt)
            val newAuthB64 = Base64.encodeToString(newKeys.authKey, Base64.NO_WRAP)

            val resp = api.changePassword(ChangePasswordRequest(newSaltB64, newAuthB64))
            if (!resp.isSuccessful) return@withContext false

            val allEntries = entryDao.getAll()
            val nowIso = Instant.now().toString()
            for (entry in allEntries) {
                val plaintext = CryptoManager.decrypt(currentKey, entry.ciphertext, entry.nonce)
                val reEnc = CryptoManager.encrypt(newKeys.encryptionKey, plaintext)
                entryDao.upsert(
                    entry.copy(
                        ciphertext = reEnc.ciphertextB64,
                        nonce = reEnc.nonceB64,
                        updatedAt = nowIso,
                        pendingSync = true,
                        pendingAction = "UPDATE",
                    ),
                )
            }

            prefs.kdfSaltB64 = newSaltB64
            prefs.biometricEnabled = false
            prefs.wrappedVaultKeyB64 = null
            prefs.wrappedVaultKeyIvB64 = null
            encryptionKey = newKeys.encryptionKey
            runCatching { sync() }
            true
        }

    suspend fun logout() = withContext(Dispatchers.IO) {
        lock()
        entryDao.clearAll()
        prefs.clearSession()
    }
}
