package com.vault.passmanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vault.passmanager.data.local.PreferencesManager
import com.vault.passmanager.data.model.ActivityDto
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.data.model.NotePayload
import com.vault.passmanager.data.repository.VaultRepository
import com.vault.passmanager.util.ClipboardHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.crypto.Cipher
import javax.inject.Inject

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val repository: VaultRepository,
    val prefs: PreferencesManager,
    private val clipboardHelper: ClipboardHelper,
) : ViewModel() {

    val isUnlocked: StateFlow<Boolean> = repository.isUnlocked
    val entries: StateFlow<List<DecryptedVaultItem>> = repository.observeDecryptedEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _activities = MutableStateFlow<List<ActivityDto>>(emptyList())
    val activities: StateFlow<List<ActivityDto>> = _activities.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun copySensitive(label: String, value: String) {
        clipboardHelper.copySensitive(label, value)
        _message.value = "$label copied (auto-clears in ${prefs.clipboardClearSeconds}s)"
    }

    fun configureFirebase(apiKey: String, projectId: String, appId: String) {
        repository.configureFirebase(apiKey, projectId, appId)
        _message.value = "Firebase configuration saved"
    }

    fun register(email: String, masterPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.register(email, masterPassword)
                onSuccess()
            } catch (e: Exception) {
                _message.value = e.message ?: "Registration failed"
            } finally {
                _busy.value = false
            }
        }
    }

    fun login(email: String, masterPassword: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.login(email, masterPassword)
                onSuccess()
            } catch (e: Exception) {
                _message.value = e.message ?: "Login failed"
            } finally {
                _busy.value = false
            }
        }
    }

    fun unlockWithPassword(password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                if (repository.unlockWithMasterPassword(password)) {
                    onSuccess()
                } else {
                    _message.value = "Incorrect master password"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun enableBiometric(cipher: Cipher, isFace: Boolean = false) {
        repository.enableBiometricWithCipher(cipher)
        if (isFace) {
            prefs.faceEnabled = true
            _message.value = "Face verify enabled"
        } else {
            prefs.fingerprintEnabled = true
            _message.value = "Fingerprint verify enabled"
        }
    }

    fun unlockWithBiometric(cipher: Cipher, onSuccess: () -> Unit) {
        if (repository.unlockWithBiometricCipher(cipher)) {
            syncNow()
            onSuccess()
        } else {
            _message.value = "Biometric unlock failed"
        }
    }

    fun lock() {
        repository.lock()
    }

    fun syncNow() {
        viewModelScope.launch {
            runCatching { repository.sync() }
        }
    }

    fun saveLogin(id: String?, payload: LoginPayload, onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveLogin(id, payload)
                onDone()
            } catch (e: Exception) {
                _message.value = e.message ?: "Failed to save"
            } finally {
                _busy.value = false
            }
        }
    }

    fun saveNote(id: String?, payload: NotePayload, onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.saveNote(id, payload)
                onDone()
            } catch (e: Exception) {
                _message.value = e.message ?: "Failed to save note"
            } finally {
                _busy.value = false
            }
        }
    }

    fun softDelete(id: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.softDelete(id)
            _message.value = "Moved to Trash (auto-purged after 30 days)"
            onDone()
        }
    }

    fun restore(id: String) {
        viewModelScope.launch {
            repository.restore(id)
            _message.value = "Restored from Trash"
        }
    }

    fun loadActivity() {
        viewModelScope.launch {
            runCatching { repository.getLoginActivity() }
                .onSuccess { _activities.value = it }
                .onFailure { _message.value = "Unable to load login activity" }
        }
    }

    fun exportBackup(onJsonReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.exportEncryptedBackup() }
                .onSuccess(onJsonReady)
                .onFailure { _message.value = it.message ?: "Export failed" }
        }
    }

    fun importBackup(jsonText: String) {
        viewModelScope.launch {
            runCatching { repository.importEncryptedBackup(jsonText) }
                .onSuccess { count -> _message.value = "Imported $count entries" }
                .onFailure { _message.value = "Import failed: ${it.message}" }
        }
    }

    fun changeMasterPassword(oldPass: String, newPass: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                if (repository.changeMasterPassword(oldPass, newPass)) {
                    _message.value = "Master password updated"
                    onDone()
                } else {
                    _message.value = "Incorrect current password or Firebase error"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.logout()
            onDone()
        }
    }
}
