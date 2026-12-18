package com.vault.passmanager.autofill

import android.app.assist.AssistStructure
import android.view.View
import android.view.autofill.AutofillId

data class ParsedAutofillFields(
    val usernameId: AutofillId? = null,
    val usernameValue: String? = null,
    val passwordId: AutofillId? = null,
    val passwordValue: String? = null,
    val webDomain: String? = null,
    val packageName: String? = null,
)

object AutofillParser {
    fun parse(structure: AssistStructure): ParsedAutofillFields {
        var usernameId: AutofillId? = null
        var usernameValue: String? = null
        var passwordId: AutofillId? = null
        var passwordValue: String? = null
        var webDomain: String? = null
        val packageName = structure.activityComponent?.packageName

        for (i in 0 until structure.windowNodeCount) {
            val root = structure.getWindowNodeAt(i).rootViewNode ?: continue
            traverseNode(root) { node ->
                if (webDomain == null && !node.webDomain.isNullOrBlank()) {
                    webDomain = node.webDomain?.lowercase()
                }
                val hints = node.autofillHints?.map { it.lowercase() }.orEmpty()
                val idEntry = node.idEntry?.lowercase().orEmpty()
                val hintText = node.hint?.lowercase().orEmpty()
                val inputType = node.inputType
                val textVal = node.text?.toString()

                val isPassword = hints.any { it.contains(View.AUTOFILL_HINT_PASSWORD) || it.contains("password") } ||
                    (inputType and 0xFFF) == 0x81 || // TYPE_TEXT_VARIATION_PASSWORD
                    (inputType and 0xFFF) == 0x91 || // TYPE_TEXT_VARIATION_WEB_PASSWORD
                    idEntry.contains("password") || hintText.contains("password")

                val isUsername = !isPassword && (
                    hints.any {
                        it.contains(View.AUTOFILL_HINT_USERNAME) ||
                            it.contains(View.AUTOFILL_HINT_EMAIL_ADDRESS) ||
                            it.contains("username") ||
                            it.contains("email")
                    } ||
                        idEntry.contains("email") || idEntry.contains("user") ||
                        hintText.contains("email") || hintText.contains("username")
                    )

                if (isPassword && passwordId == null && node.autofillId != null) {
                    passwordId = node.autofillId
                    passwordValue = textVal
                } else if (isUsername && usernameId == null && node.autofillId != null) {
                    usernameId = node.autofillId
                    usernameValue = textVal
                }
            }
        }

        return ParsedAutofillFields(
            usernameId = usernameId,
            usernameValue = usernameValue,
            passwordId = passwordId,
            passwordValue = passwordValue,
            webDomain = webDomain,
            packageName = packageName,
        )
    }

    private fun traverseNode(node: AssistStructure.ViewNode, visitor: (AssistStructure.ViewNode) -> Unit) {
        visitor(node)
        for (i in 0 until node.childCount) {
            node.getChildAt(i)?.let { traverseNode(it, visitor) }
        }
    }

    /**
     * Strict domain/package matching to prevent credential phishing on look-alike domains.
     */
    fun isStrictMatch(
        entrySiteOrUrl: String,
        entryPackage: String,
        targetWebDomain: String?,
        targetPackage: String?,
    ): Boolean {
        if (!targetWebDomain.isNullOrBlank()) {
            val cleanTarget = targetWebDomain.lowercase().removePrefix("www.")
            val entryHost = extractHost(entrySiteOrUrl)?.removePrefix("www.")
            if (entryHost != null && (entryHost == cleanTarget || cleanTarget.endsWith(".$entryHost"))) {
                return true
            }
        }
        if (!targetPackage.isNullOrBlank() && entryPackage.isNotBlank()) {
            return entryPackage.equals(targetPackage, ignoreCase = false)
        }
        return false
    }

    private fun extractHost(siteOrUrl: String): String? {
        val trimmed = siteOrUrl.trim().lowercase()
        if (trimmed.isEmpty()) return null
        val withoutScheme = trimmed.substringAfter("://", trimmed)
        val hostPort = withoutScheme.substringBefore("/").substringBefore("?")
        return hostPort.substringBefore(":").takeIf { it.contains(".") }
    }
}
