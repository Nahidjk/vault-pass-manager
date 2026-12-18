package com.vault.passmanager.autofill

import android.app.PendingIntent
import android.content.Intent
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import com.vault.passmanager.R
import com.vault.passmanager.data.model.LoginPayload
import com.vault.passmanager.data.repository.VaultRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class VaultAutofillService : AutofillService() {

    @Inject
    lateinit var repository: VaultRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        val context = request.fillContexts.lastOrNull() ?: run {
            callback.onSuccess(null)
            return
        }
        val parsed = AutofillParser.parse(context.structure)
        val targetId = parsed.passwordId ?: parsed.usernameId ?: run {
            callback.onSuccess(null)
            return
        }

        val responseBuilder = FillResponse.Builder()

        // Always attach SaveInfo so the system shows "Save to Vault?" on login submission
        val saveIds = listOfNotNull(parsed.usernameId, parsed.passwordId).toTypedArray()
        if (saveIds.isNotEmpty() && parsed.passwordId != null) {
            val saveType = SaveInfo.SAVE_DATA_TYPE_PASSWORD or
                (if (parsed.usernameId != null) SaveInfo.SAVE_DATA_TYPE_USERNAME else 0)
            responseBuilder.setSaveInfo(SaveInfo.Builder(saveType, saveIds).build())
        }

        serviceScope.launch {
            if (!repository.hasEncryptionKey()) {
                // Prompt user to unlock via Biometric / Master Password first
                val authIntent = Intent(this@VaultAutofillService, AutofillAuthActivity::class.java).apply {
                    putExtra(AutofillAuthActivity.EXTRA_USERNAME_ID, parsed.usernameId)
                    putExtra(AutofillAuthActivity.EXTRA_PASSWORD_ID, parsed.passwordId)
                    putExtra(AutofillAuthActivity.EXTRA_WEB_DOMAIN, parsed.webDomain)
                    putExtra(AutofillAuthActivity.EXTRA_PACKAGE_NAME, parsed.packageName)
                }
                val pi = PendingIntent.getActivity(
                    this@VaultAutofillService,
                    1001,
                    authIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_1).apply {
                    setTextViewText(android.R.id.text1, "Unlock Vault to autofill")
                }
                val allIds = listOfNotNull(parsed.usernameId, parsed.passwordId).toTypedArray()
                responseBuilder.setAuthentication(allIds, pi.intentSender, presentation)
                callback.onSuccess(responseBuilder.build())
                return@launch
            }

            val logins = repository.getDecryptedLogins().filter { login ->
                AutofillParser.isStrictMatch(
                    entrySiteOrUrl = login.data.url.ifBlank { login.data.site },
                    entryPackage = login.data.packageName,
                    targetWebDomain = parsed.webDomain,
                    targetPackage = parsed.packageName,
                )
            }

            if (logins.isEmpty()) {
                callback.onSuccess(responseBuilder.build())
                return@launch
            }

            logins.forEachIndexed { index, login ->
                val presentation = RemoteViews(packageName, android.R.layout.simple_list_item_2).apply {
                    setTextViewText(android.R.id.text1, login.data.site)
                    setTextViewText(android.R.id.text2, login.data.username)
                }
                // Require biometric confirmation before filling credentials
                val authIntent = Intent(this@VaultAutofillService, AutofillAuthActivity::class.java).apply {
                    putExtra(AutofillAuthActivity.EXTRA_ENTRY_ID, login.id)
                    putExtra(AutofillAuthActivity.EXTRA_USERNAME_ID, parsed.usernameId)
                    putExtra(AutofillAuthActivity.EXTRA_PASSWORD_ID, parsed.passwordId)
                }
                val pi = PendingIntent.getActivity(
                    this@VaultAutofillService,
                    2000 + index,
                    authIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                val datasetBuilder = Dataset.Builder(presentation)
                    .setAuthentication(pi.intentSender)
                parsed.usernameId?.let {
                    datasetBuilder.setValue(it, AutofillValue.forText(login.data.username))
                }
                parsed.passwordId?.let {
                    datasetBuilder.setValue(it, AutofillValue.forText(login.data.password))
                }
                responseBuilder.addDataset(datasetBuilder.build())
            }
            callback.onSuccess(responseBuilder.build())
        }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val context = request.fillContexts.lastOrNull() ?: run {
            callback.onFailure("No fill context")
            return
        }
        val parsed = AutofillParser.parse(context.structure)
        val username = parsed.usernameValue.orEmpty()
        val password = parsed.passwordValue.orEmpty()
        if (password.isBlank()) {
            callback.onFailure("No password to save")
            return
        }

        val site = parsed.webDomain ?: parsed.packageName ?: "Saved Login"
        serviceScope.launch {
            if (!repository.hasEncryptionKey()) {
                callback.onFailure("Unlock Vault first to save")
                return@launch
            }
            repository.saveLogin(
                id = null,
                payload = LoginPayload(
                    site = site,
                    url = parsed.webDomain?.let { "https://$it" } ?: "",
                    packageName = parsed.packageName.orEmpty(),
                    username = username,
                    password = password,
                ),
            )
            callback.onSuccess()
        }
    }
}
