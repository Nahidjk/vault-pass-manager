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

    var serverUrl: String
        get() = prefs.getString("server_url", "http://10.0.2.2:8000/") ?: "http://10.0.2.2:8000/"
        set(value) {
            val normalized = if (value.endsWith("/")) value else "$value/"
            prefs.edit().putString("server_url", normalized).apply()
        }

    var userEmail: String?
        get() = prefs.getString("user_email", null)
        set(value) = prefs.edit().putString("user_email", value).apply()

    var kdfSaltB64: String?
        get() = prefs.getString("kdf_salt", null)
        set(value) = prefs.edit().putString("kdf_salt", value).apply()

    var accessToken: String?
        get() = prefs.getString("access_token", null)
        set(value) = prefs.edit().putString("access_token", value).apply()

    var wrappedVaultKeyB64: String?
        get() = prefs.getString("wrapped_vault_key", null)
        set(value) = prefs.edit().putString("wrapped_vault_key", value).apply()

    var wrappedVaultKeyIvB64: String?
        get() = prefs.getString("wrapped_vault_key_iv", null)
        set(value) = prefs.edit().putString("wrapped_vault_key_iv", value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean("biometric_enabled", false)
        set(value) = prefs.edit().putBoolean("biometric_enabled", value).apply()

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
            .remove("access_token")
            .remove("wrapped_vault_key")
            .remove("wrapped_vault_key_iv")
            .remove("biometric_enabled")
            .remove("last_sync_iso")
            .apply()
    }
}
