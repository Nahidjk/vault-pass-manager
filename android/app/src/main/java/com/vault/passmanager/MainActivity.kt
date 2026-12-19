package com.vault.passmanager

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Note
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vault.passmanager.crypto.CryptoManager
import com.vault.passmanager.data.model.DecryptedVaultItem
import com.vault.passmanager.ui.VaultViewModel
import com.vault.passmanager.ui.screens.AddEditLoginScreen
import com.vault.passmanager.ui.screens.AutofillGuideScreen
import com.vault.passmanager.ui.screens.EntryDetailScreen
import com.vault.passmanager.ui.screens.GeneratorScreen
import com.vault.passmanager.ui.screens.LockScreen
import com.vault.passmanager.ui.screens.NotesScreen
import com.vault.passmanager.ui.screens.OnboardingScreen
import com.vault.passmanager.ui.screens.SettingsScreen
import com.vault.passmanager.ui.screens.TrashScreen
import com.vault.passmanager.ui.screens.VaultScreen
import com.vault.passmanager.ui.theme.VaultSurface
import com.vault.passmanager.ui.theme.VaultTheme
import com.vault.passmanager.ui.theme.VaultWhite
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    private val viewModel: VaultViewModel by viewModels()
    private var backgroundedAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Prevent screenshots and recent-app previews
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )

        setContent {
            VaultTheme {
                VaultAppRoot(
                    viewModel = viewModel,
                    onPromptFingerprintUnlock = { showBiometricUnlockPrompt("Fingerprint Verification") },
                    onPromptFaceUnlock = { showBiometricUnlockPrompt("Face Verification") },
                    onPromptFingerprintEnable = { showBiometricEnablePrompt(isFace = false) },
                    onPromptFaceEnable = { showBiometricEnablePrompt(isFace = true) },
                    onShareBackup = { jsonText -> shareEncryptedBackup(jsonText) },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (backgroundedAtMs > 0L) {
            val elapsedSec = (System.currentTimeMillis() - backgroundedAtMs) / 1000L
            if (elapsedSec >= viewModel.prefs.autoLockSeconds) {
                viewModel.lock()
            }
            backgroundedAtMs = 0L
        }
        if (viewModel.isUnlocked.value) {
            viewModel.syncNow()
        }
    }

    private fun showBiometricEnablePrompt(isFace: Boolean) {
        val ivCipher = runCatching { CryptoManager.getBiometricEncryptCipher() }.getOrNull() ?: return
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    result.cryptoObject?.cipher?.let { viewModel.enableBiometric(it, isFace = isFace) }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (isFace) "Enable Face Verify" else "Enable Fingerprint Verify")
            .setSubtitle("Verify your ${if (isFace) "face" else "fingerprint"} to wrap your vault key")
            .setNegativeButtonText("Cancel")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(info, BiometricPrompt.CryptoObject(ivCipher))
    }

    private fun showBiometricUnlockPrompt(title: String) {
        val ivB64 = viewModel.prefs.wrappedVaultKeyIvB64 ?: return
        val cipher = runCatching { CryptoManager.getBiometricDecryptCipher(ivB64) }.getOrNull() ?: return
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    result.cryptoObject?.cipher?.let { c ->
                        viewModel.unlockWithBiometric(c) {}
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Authenticate to unlock your vault")
            .setNegativeButtonText("Use master password")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    private fun shareEncryptedBackup(jsonText: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Vault Encrypted Backup")
            putExtra(Intent.EXTRA_TEXT, jsonText)
        }
        startActivity(Intent.createChooser(sendIntent, "Export Encrypted Backup"))
    }
}

@Composable
private fun VaultAppRoot(
    viewModel: VaultViewModel,
    onPromptFingerprintUnlock: () -> Unit,
    onPromptFaceUnlock: () -> Unit,
    onPromptFingerprintEnable: () -> Unit,
    onPromptFaceEnable: () -> Unit,
    onShareBackup: (String) -> Unit,
) {
    val isUnlocked by viewModel.isUnlocked.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val message by viewModel.message.collectAsState()
    val activities by viewModel.activities.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var loggedIn by remember { mutableStateOf(viewModel.prefs.isLoggedIn) }

    if (!loggedIn) {
        Scaffold(
            containerColor = VaultWhite,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
                OnboardingScreen(
                    initialApiKey = viewModel.prefs.firebaseApiKey,
                    initialProjectId = viewModel.prefs.firebaseProjectId,
                    initialAppId = viewModel.prefs.firebaseAppId,
                    isFirebaseConfigured = viewModel.prefs.isFirebaseConfigured,
                    busy = busy,
                    onSaveFirebaseConfig = { apiKey, projectId, appId ->
                        viewModel.configureFirebase(apiKey, projectId, appId)
                    },
                    onRegister = { email, pass ->
                        viewModel.register(email, pass) { loggedIn = true }
                    },
                    onLogin = { email, pass ->
                        viewModel.login(email, pass) { loggedIn = true }
                    },
                )
            }
        }
        return
    }

    if (!isUnlocked) {
        val hasWrappedKey = !viewModel.prefs.wrappedVaultKeyIvB64.isNullOrBlank()
        val fpAvailable = viewModel.prefs.fingerprintEnabled && hasWrappedKey
        val faceAvailable = viewModel.prefs.faceEnabled && hasWrappedKey
        Scaffold(
            containerColor = VaultWhite,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
                LockScreen(
                    email = viewModel.prefs.userEmail.orEmpty(),
                    fingerprintAvailable = fpAvailable,
                    faceAvailable = faceAvailable,
                    busy = busy,
                    onFingerprintClick = onPromptFingerprintUnlock,
                    onFaceClick = onPromptFaceUnlock,
                    onUnlockWithPassword = { pass ->
                        viewModel.unlockWithPassword(pass) {}
                    },
                )
            }
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "vault"
    val showBottomBar = currentRoute in listOf("vault", "notes", "generator", "settings")

    val activeLogins = entries.filterIsInstance<DecryptedVaultItem.Login>().filter { !it.deleted }
    val activeNotes = entries.filterIsInstance<DecryptedVaultItem.Note>().filter { !it.deleted }
    val deletedItems = entries.filter { it.deleted }

    Scaffold(
        containerColor = VaultWhite,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = VaultSurface) {
                    NavigationBarItem(
                        selected = currentRoute == "vault",
                        onClick = { navController.navigate("vault") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Key, contentDescription = "Passwords") },
                        label = { Text("Passwords") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == "notes",
                        onClick = { navController.navigate("notes") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Note, contentDescription = "Notes") },
                        label = { Text("Notes") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == "generator",
                        onClick = { navController.navigate("generator") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Password, contentDescription = "Generator") },
                        label = { Text("Generator") },
                    )
                    NavigationBarItem(
                        selected = currentRoute == "settings",
                        onClick = { navController.navigate("settings") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "vault",
            modifier = Modifier.padding(padding),
        ) {
            composable("vault") {
                VaultScreen(
                    logins = activeLogins,
                    onEntryClick = { id -> navController.navigate("detail/$id") },
                    onAddClick = { navController.navigate("add_login") },
                    onOpenSettings = { navController.navigate("settings") { launchSingleTop = true } },
                    onCopyPassword = { item -> viewModel.copySensitive("Password", item.data.password) },
                    onDeleteEntry = { id -> viewModel.softDelete(id) },
                )
            }
            composable("notes") {
                NotesScreen(
                    notes = activeNotes,
                    onSaveNote = { id, payload -> viewModel.saveNote(id, payload) {} },
                    onDeleteNote = { id -> viewModel.softDelete(id) },
                )
            }
            composable("generator") {
                GeneratorScreen(onCopy = { label, value -> viewModel.copySensitive(label, value) })
            }
            composable("settings") {
                SettingsScreen(
                    prefs = viewModel.prefs,
                    activities = activities,
                    onLoadActivity = { viewModel.loadActivity() },
                    onSaveFirebaseConfig = { apiKey, projectId, appId ->
                        viewModel.configureFirebase(apiKey, projectId, appId)
                    },
                    onEnableFingerprintClick = onPromptFingerprintEnable,
                    onEnableFaceClick = onPromptFaceEnable,
                    onOpenTrash = { navController.navigate("trash") },
                    onOpenAutofillGuide = { navController.navigate("autofill_guide") },
                    onExportBackup = { viewModel.exportBackup(onShareBackup) },
                    onImportBackup = { jsonText -> viewModel.importBackup(jsonText) },
                    onChangeMasterPassword = { oldPass, newPass ->
                        viewModel.changeMasterPassword(oldPass, newPass) {}
                    },
                    onLockNow = { viewModel.lock() },
                    onLogout = {
                        viewModel.logout { loggedIn = false }
                    },
                )
            }
            composable("detail/{entryId}") { entry ->
                val id = entry.arguments?.getString("entryId")
                val login = activeLogins.firstOrNull { it.id == id }
                if (login != null) {
                    EntryDetailScreen(
                        entry = login,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("edit_login/${login.id}") },
                        onDelete = {
                            viewModel.softDelete(login.id) { navController.popBackStack() }
                        },
                        onCopy = { label, value -> viewModel.copySensitive(label, value) },
                        onUpdatePayload = { updated -> viewModel.saveLogin(login.id, updated) {} },
                    )
                }
            }
            composable("add_login") {
                AddEditLoginScreen(
                    existingPayload = null,
                    onBack = { navController.popBackStack() },
                    onSave = { payload ->
                        viewModel.saveLogin(null, payload) { navController.popBackStack() }
                    },
                )
            }
            composable("edit_login/{entryId}") { entry ->
                val id = entry.arguments?.getString("entryId")
                val existing = activeLogins.firstOrNull { it.id == id }
                AddEditLoginScreen(
                    existingPayload = existing?.data,
                    onBack = { navController.popBackStack() },
                    onSave = { payload ->
                        viewModel.saveLogin(id, payload) { navController.popBackStack() }
                    },
                )
            }
            composable("trash") {
                TrashScreen(
                    deletedItems = deletedItems,
                    onBack = { navController.popBackStack() },
                    onRestore = { id -> viewModel.restore(id) },
                )
            }
            composable("autofill_guide") {
                AutofillGuideScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
