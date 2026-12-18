package com.vault.passmanager.autofill

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.service.autofill.Dataset
import android.view.WindowManager
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.vault.passmanager.crypto.CryptoManager
import com.vault.passmanager.data.local.PreferencesManager
import com.vault.passmanager.data.repository.VaultRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AutofillAuthActivity : FragmentActivity() {

    @Inject
    lateinit var repository: VaultRepository

    @Inject
    lateinit var prefs: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        val entryId = intent.getStringExtra(EXTRA_ENTRY_ID)
        val usernameId = intent.getParcelableExtra<AutofillId>(EXTRA_USERNAME_ID)
        val passwordId = intent.getParcelableExtra<AutofillId>(EXTRA_PASSWORD_ID)

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (!repository.hasEncryptionKey()) {
                        result.cryptoObject?.cipher?.let { cipher ->
                            repository.unlockWithBiometricCipher(cipher)
                        }
                    }
                    lifecycleScope.launch {
                        val login = if (entryId != null) {
                            repository.getDecryptedLogins().firstOrNull { it.id == entryId }
                        } else {
                            val webDomain = intent.getStringExtra(EXTRA_WEB_DOMAIN)
                            val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                            repository.getDecryptedLogins().firstOrNull {
                                AutofillParser.isStrictMatch(
                                    it.data.url.ifBlank { it.data.site },
                                    it.data.packageName,
                                    webDomain,
                                    pkg,
                                )
                            }
                        }
                        if (login == null) {
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                            return@launch
                        }

                        // Fill username and password without auto-submitting
                        val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                            setTextViewText(android.R.id.text1, login.data.site)
                        }
                        val datasetBuilder = Dataset.Builder(presentation)
                        usernameId?.let { datasetBuilder.setValue(it, AutofillValue.forText(login.data.username)) }
                        passwordId?.let { datasetBuilder.setValue(it, AutofillValue.forText(login.data.password)) }

                        val reply = Intent().apply {
                            putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, datasetBuilder.build())
                        }
                        setResult(Activity.RESULT_OK, reply)
                        finish()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            },
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Confirm autofill")
            .setSubtitle("Authenticate to fill credentials")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        val ivB64 = prefs.wrappedVaultKeyIvB64
        if (!repository.hasEncryptionKey() && prefs.biometricEnabled && !ivB64.isNullOrBlank()) {
            val cipher = CryptoManager.getBiometricDecryptCipher(ivB64)
            prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
        } else {
            prompt.authenticate(promptInfo)
        }
    }

    companion object {
        const val EXTRA_ENTRY_ID = "entry_id"
        const val EXTRA_USERNAME_ID = "username_id"
        const val EXTRA_PASSWORD_ID = "password_id"
        const val EXTRA_WEB_DOMAIN = "web_domain"
        const val EXTRA_PACKAGE_NAME = "package_name"
    }
}
