package com.vault.passmanager.data.repository

import android.os.Build
import android.util.Base64
import com.google.firebase.firestore.Query
import com.vault.passmanager.crypto.CryptoManager
import com.vault.passmanager.data.local.EntryDao
import com.vault.passmanager.data.local.EntryEntity
import com.vault.passmanager.data.local.PreferencesManager
import com.vault.passmanager.data.model.ActivityDto
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.data.model.EncryptedBackupEntry
import com.vault.passmanager.data.model.EncryptedBackupFile
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.data.model.NotePayload
import com.vault.passmanager.data.remote.FirebaseClientProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultRepository @Inject constructor(
    private val firebase: FirebaseClientProvider,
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

    fun configureFirebase(apiKey: String, projectId: String, appId: String) {
        firebase.reinitialize(apiKey, projectId, appId)
    }

    private fun emailHash(email: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(email.trim().lowercase().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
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

    suspend fun register(email: String, masterPassword: String) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val salt = CryptoManager.generateSalt()
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)
        val authKeyB64 = Base64.encodeToString(keys.authKey, Base64.NO_WRAP)

        val auth = firebase.auth()
        val db = firebase.firestore()

        val result = auth.createUserWithEmailAndPassword(cleanEmail, authKeyB64).await()
        val uid = result.user?.uid ?: error("Firebase registration failed")
        val nowIso = Instant.now().toString()

        db.collection("salts").document(emailHash(cleanEmail))
            .set(mapOf("kdf_salt" to saltB64))
            .await()

        db.collection("users").document(uid)
            .set(mapOf("email" to cleanEmail, "kdf_salt" to saltB64, "created_at" to nowIso))
            .await()

        recordActivity(uid, "Registration")

        prefs.userEmail = cleanEmail
        prefs.kdfSaltB64 = saltB64
        encryptionKey = keys.encryptionKey
        _isUnlocked.value = true
    }

    suspend fun login(email: String, masterPassword: String) = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val auth = firebase.auth()
        val db = firebase.firestore()

        val saltDoc = db.collection("salts").document(emailHash(cleanEmail)).get().await()
        val saltB64 = saltDoc.getString("kdf_salt")
            ?: error("Account not found. Please create an account first.")

        val salt = Base64.decode(saltB64, Base64.DEFAULT)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)
        val authKeyB64 = Base64.encodeToString(keys.authKey, Base64.NO_WRAP)

        val result = auth.signInWithEmailAndPassword(cleanEmail, authKeyB64).await()
        val uid = result.user?.uid ?: error("Firebase login failed")

        recordActivity(uid, "${Build.MANUFACTURER} ${Build.MODEL}")

        prefs.userEmail = cleanEmail
        prefs.kdfSaltB64 = saltB64
        encryptionKey = keys.encryptionKey
        _isUnlocked.value = true
        runCatching { sync() }
    }

    private suspend fun recordActivity(uid: String, device: String) {
        runCatching {
            val db = firebase.firestore()
            val id = UUID.randomUUID().toString()
            db.collection("users").document(uid)
                .collection("activity").document(id)
                .set(
                    mapOf(
                        "id" to id,
                        "client" to "app",
                        "device" to device.take(120),
                        "time" to Instant.now().toString(),
                    ),
                )
                .await()
        }
    }

    suspend fun unlockWithMasterPassword(masterPassword: String): Boolean = withContext(Dispatchers.IO) {
        val saltB64 = prefs.kdfSaltB64 ?: return@withContext false
        val salt = Base64.decode(saltB64, Base64.DEFAULT)
        val keys = CryptoManager.deriveKeys(masterPassword, salt)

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
                firebase.auth().signInWithEmailAndPassword(email, authKeyB64).await()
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
                pendingAction = if (id == null) "CREATE" else "UPDATE",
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
                pendingAction = if (id == null) "CREATE" else "UPDATE",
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
        if (!prefs.isFirebaseConfigured) return@withContext
        val uid = firebase.auth().currentUser?.uid ?: return@withContext
        val db = firebase.firestore()
        val entriesRef = db.collection("users").document(uid).collection("entries")

        // 1. Auto-purge expired trash (>30 days) locally
        val cutoff = Instant.now().minus(30, ChronoUnit.DAYS).toString()
        entryDao.purgeExpiredTrash(cutoff)

        // 2. Push pending local changes to Firestore
        val pending = entryDao.getPendingSync()
        for (item in pending) {
            try {
                val docData = hashMapOf<String, Any?>(
                    "id" to item.id,
                    "type" to item.type,
                    "ciphertext" to item.ciphertext,
                    "nonce" to item.nonce,
                    "updated_at" to item.updatedAt,
                    "deleted" to item.deleted,
                    "deleted_at" to item.deletedAt,
                )
                entriesRef.document(item.id).set(docData).await()
                entryDao.upsert(item.copy(pendingSync = false, pendingAction = null))
            } catch (_: Exception) {
                // Retry on next sync
            }
        }

        // 3. Pull remote entries from Firestore (last-modified wins)
        val snapshot = entriesRef.get().await()
        for (doc in snapshot.documents) {
            val id = doc.id
            val type = doc.getString("type") ?: continue
            val ciphertext = doc.getString("ciphertext") ?: continue
            val nonce = doc.getString("nonce") ?: continue
            val updatedAt = doc.getString("updated_at") ?: continue
            val deleted = doc.getBoolean("deleted") ?: false
            val deletedAt = doc.getString("deleted_at")

            // Auto-purge expired remote trash >30 days
            if (deleted && deletedAt != null && deletedAt < cutoff) {
                runCatching { entriesRef.document(id).delete().await() }
                entryDao.deleteById(id)
                continue
            }

            val local = entryDao.getById(id)
            if (local == null || !local.pendingSync || updatedAt >= local.updatedAt) {
                entryDao.upsert(
                    EntryEntity(
                        id = id,
                        type = type,
                        ciphertext = ciphertext,
                        nonce = nonce,
                        updatedAt = updatedAt,
                        deleted = deleted,
                        deletedAt = deletedAt,
                        pendingSync = false,
                        pendingAction = null,
                    ),
                )
            }
        }
        prefs.lastSyncIso = Instant.now().toString()
    }

    suspend fun getLoginActivity(): List<ActivityDto> = withContext(Dispatchers.IO) {
        val uid = firebase.auth().currentUser?.uid ?: return@withContext emptyList()
        val snap = firebase.firestore()
            .collection("users").document(uid)
            .collection("activity")
            .orderBy("time", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .await()

        snap.documents.mapNotNull { doc ->
            ActivityDto(
                id = doc.id,
                client = doc.getString("client") ?: "app",
                device = doc.getString("device") ?: "Unknown",
                time = doc.getString("time") ?: "",
            )
        }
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

            val user = firebase.auth().currentUser ?: return@withContext false
            val email = prefs.userEmail ?: return@withContext false

            val newSalt = CryptoManager.generateSalt()
            val newSaltB64 = Base64.encodeToString(newSalt, Base64.NO_WRAP)
            val newKeys = CryptoManager.deriveKeys(newPassword, newSalt)
            val newAuthB64 = Base64.encodeToString(newKeys.authKey, Base64.NO_WRAP)

            user.updatePassword(newAuthB64).await()

            val db = firebase.firestore()
            db.collection("salts").document(emailHash(email))
                .set(mapOf("kdf_salt" to newSaltB64))
                .await()
            db.collection("users").document(user.uid)
                .update("kdf_salt", newSaltB64)
                .await()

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
        runCatching { firebase.auth().signOut() }
        entryDao.clearAll()
        prefs.clearSession()
    }
}
