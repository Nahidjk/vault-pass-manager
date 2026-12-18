package com.vault.passmanager.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.vault.passmanager.data.local.PreferencesManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseClientProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PreferencesManager,
) {
    private fun ensureInitialized(): FirebaseApp {
        val existing = FirebaseApp.getApps(context).firstOrNull()
        if (existing != null) return existing

        val apiKey = prefs.firebaseApiKey.trim()
        val projectId = prefs.firebaseProjectId.trim()
        val appId = prefs.firebaseAppId.trim()
        require(apiKey.isNotBlank() && projectId.isNotBlank() && appId.isNotBlank()) {
            "Firebase is not configured yet. Open Firebase Setup and enter your API Key, Project ID, and App ID."
        }

        val options = FirebaseOptions.Builder()
            .setApiKey(apiKey)
            .setProjectId(projectId)
            .setApplicationId(appId)
            .build()
        return FirebaseApp.initializeApp(context, options)
    }

    fun reinitialize(apiKey: String, projectId: String, appId: String) {
        prefs.firebaseApiKey = apiKey.trim()
        prefs.firebaseProjectId = projectId.trim()
        prefs.firebaseAppId = appId.trim()

        FirebaseApp.getApps(context).forEach { it.delete() }
        if (prefs.isFirebaseConfigured) {
            ensureInitialized()
        }
    }

    fun auth(): FirebaseAuth = FirebaseAuth.getInstance(ensureInitialized())

    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance(ensureInitialized())
}
