package com.vault.passmanager.data.local

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)

    var firebaseApiKey: String
        get() = prefs.getString("firebase_api_key", "AIzaSyCpRfEPMFjQ8aCCG3ZC7x4ZaNfKKz7Slcc")
            ?: "AIzaSyCpRfEPMFjQ8aCCG3ZC7x4ZaNfKKz7Slcc"
        set(value) = prefs.edit().putString("firebase_api_key", value.trim()).apply()

    var firebaseProjectId: String
        get() = prefs.getString("firebase_project_id", "password-my") ?: "password-my"
        set(value) = prefs.edit().putString("firebase_project_id", value.trim()).apply()

    var firebaseAppId: String
        get() = prefs.getString("firebase_app_id", "1:29339556474:web:7e736eccb815b7a425b9c3")
            ?: "1:29339556474:web:7e736eccb815b7a425b9c3"
        set(value) = prefs.edit().putString("firebase_app_id", value.trim()).apply()

    val isFirebaseConfigured: Boolean
        get() = firebaseApiKey.isNotBlank() && firebaseProjectId.isNotBlank() && firebaseAppId.isNotBlank()

    var userEmail: String?
        get() = prefs.getString("user_email", null)
        set(value) = prefs.edit().putString("user_email", value).apply()

    var kdfSaltB64: String?
        get() = prefs.getString("kdf_salt", null)
        set(value) = prefs.edit().putString("kdf_salt", value).apply()

    var wrappedVaultKeyB64: String?
        get() = prefs.getString("wrapped_vault_key", null)
        set(value) = prefs.edit().putString("wrapped_vault_key", value).apply()

    var wrappedVaultKeyIvB64: String?
        get() = prefs.getString("wrapped_vault_key_iv", null)
        set(value) = prefs.edit().putString("wrapped_vault_key_iv", value).apply()

    var fingerprintEnabled: Boolean
        get() = prefs.getBoolean("fingerprint_enabled", prefs.getBoolean("biometric_enabled", false))
        set(value) {
            prefs.edit().putBoolean("fingerprint_enabled", value).apply()
            prefs.edit().putBoolean("biometric_enabled", value || faceEnabled).apply()
        }

    var faceEnabled: Boolean
        get() = prefs.getBoolean("face_enabled", false)
        set(value) {
            prefs.edit().putBoolean("face_enabled", value).apply()
            prefs.edit().putBoolean("biometric_enabled", fingerprintEnabled || value).apply()
        }

    var biometricEnabled: Boolean
        get() = fingerprintEnabled || faceEnabled
        set(value) {
            prefs.edit()
                .putBoolean("biometric_enabled", value)
                .putBoolean("fingerprint_enabled", value)
                .putBoolean("face_enabled", value)
                .apply()
        }

    var autoLockSeconds: Int
        get() = prefs.getInt("auto_lock_seconds", 60)
        set(value) = prefs.edit().putInt("auto_lock_seconds", value).apply()

    var clipboardClearSeconds: Int
        get() = prefs.getInt("clipboard_clear_seconds", 30)
        set(value) = prefs.edit().putInt("clipboard_clear_seconds", value).apply()

    var lastSyncIso: String?
        get() = prefs.getString("last_sync_iso", null)
        set(value) = prefs.edit().putString("last_sync_iso", value).apply()

    val isLoggedIn: Boolean
        get() = !userEmail.isNullOrBlank() && !kdfSaltB64.isNullOrBlank()

    fun clearSession() {
        prefs.edit()
            .remove("user_email")
            .remove("kdf_salt")
            .remove("wrapped_vault_key")
            .remove("wrapped_vault_key_iv")
            .remove("biometric_enabled")
            .remove("last_sync_iso")
            .apply()
    }
}
