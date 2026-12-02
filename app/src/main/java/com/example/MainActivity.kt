package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.FirestorePortalRepository
import com.example.data.PortalPreferences
import com.example.model.AuthSessionStatus
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PortalShellScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SmartTeacherTheme
import com.example.ui.viewmodel.PortalViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            var themeMode by remember { mutableStateOf(PortalPreferences.loadThemeMode(context)) }
            val onThemeCycle = {
                val next = themeMode.next()
                themeMode = next
                PortalPreferences.saveThemeMode(context, next)
            }

            SmartTeacherTheme(themeMode = themeMode) {
                AppNavigation(
                    themeMode = themeMode,
                    onThemeCycle = onThemeCycle
                )
            }
        }
    }
}

@Composable
fun AppNavigation(
    themeMode: AppThemeMode,
    onThemeCycle: () -> Unit
) {
    val context = LocalContext.current
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            themeMode = themeMode,
            onThemeCycle = onThemeCycle,
            signedInEmail = null,
            signedInName = null,
            portalState = null,
            isVerifying = false,
            verificationError = null,
            onClearError = {},
            onVerifyEnd = { _, _ -> },
            onSignOut = {}
        )
    } else {
        val uid = user.uid
        key(uid) {
            val portalViewModel: PortalViewModel = viewModel(
                key = "cloud_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val repo = FirestorePortalRepository(
                            context = app,
                            currentUserId = uid,
                            userEmail = user.email,
                            userDisplayName = user.displayName.orEmpty()
                        )
                        PortalViewModel(
                            repository = repo,
                            initialGlassConfig = PortalPreferences.loadGlassConfig(app),
                            onPersistGlassConfig = { PortalPreferences.saveGlassConfig(app, it) }
                        )
                    }
                }
            )

            val portalState by portalViewModel.portalState.collectAsStateWithLifecycle()
            val isVerifying by portalViewModel.isVerifyingEnd.collectAsStateWithLifecycle()
            val verificationError by portalViewModel.verificationError.collectAsStateWithLifecycle()

            val handleSignOut: () -> Unit = {
                PortalPreferences.clearVerifiedCode(context, user.email)
                signOut(credentialManager = credentialManager, scope = scope)
            }

            val successSnap = (portalState as? UiState.Success)?.data
            if (successSnap != null && successSnap.sessionStatus == AuthSessionStatus.ACTIVE) {
                PortalShellScreen(
                    viewModel = portalViewModel,
                    themeMode = themeMode,
                    onThemeCycle = onThemeCycle,
                    onSignOut = handleSignOut
                )
            } else {
                AuthScreen(
                    themeMode = themeMode,
                    onThemeCycle = onThemeCycle,
                    signedInEmail = user.email,
                    signedInName = user.displayName,
                    portalState = portalState,
                    isVerifying = isVerifying,
                    verificationError = verificationError,
                    onClearError = portalViewModel::clearVerificationError,
                    onVerifyEnd = portalViewModel::verifyAndEnterEnd,
                    onSignOut = handleSignOut
                )
            }
        }
    }
}
