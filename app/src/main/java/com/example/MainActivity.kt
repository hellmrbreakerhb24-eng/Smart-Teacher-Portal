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
import com.example.data.OfflinePortalRepository
import com.example.data.PortalPreferences
import com.example.model.OfflineAccount
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PortalShellScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SmartTeacherTheme
import com.example.ui.viewmodel.PortalViewModel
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
    var activeOfflineAccount by remember {
        mutableStateOf<OfflineAccount?>(PortalPreferences.getCurrentOfflineSession(context))
    }

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            key(uid) {
                val cloudViewModel: PortalViewModel = viewModel(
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
                                isCloudMode = true,
                                initialGlassConfig = PortalPreferences.loadGlassConfig(app),
                                onPersistGlassConfig = { PortalPreferences.saveGlassConfig(app, it) }
                            )
                        }
                    }
                )
                PortalShellScreen(
                    viewModel = cloudViewModel,
                    themeMode = themeMode,
                    onThemeCycle = onThemeCycle,
                    onSwitchToCloudAuth = {},
                    onSignOut = {
                        PortalPreferences.clearOfflineSession(context)
                        activeOfflineAccount = null
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                )
            }
        }

        activeOfflineAccount != null -> {
            val offlineAcc = activeOfflineAccount!!
            key("offline_${offlineAcc.email}") {
                val offlineViewModel: PortalViewModel = viewModel(
                    key = "offline_${offlineAcc.email}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            PortalViewModel(
                                repository = OfflinePortalRepository(app, offlineAcc),
                                isCloudMode = false,
                                initialGlassConfig = PortalPreferences.loadGlassConfig(app),
                                onPersistGlassConfig = { PortalPreferences.saveGlassConfig(app, it) }
                            )
                        }
                    }
                )
                PortalShellScreen(
                    viewModel = offlineViewModel,
                    themeMode = themeMode,
                    onThemeCycle = onThemeCycle,
                    onSwitchToCloudAuth = {
                        PortalPreferences.clearOfflineSession(context)
                        activeOfflineAccount = null
                    },
                    onSignOut = {
                        PortalPreferences.clearOfflineSession(context)
                        activeOfflineAccount = null
                    }
                )
            }
        }

        else -> {
            AuthScreen(
                themeMode = themeMode,
                onThemeCycle = onThemeCycle,
                onAuthSuccess = {
                    PortalPreferences.clearOfflineSession(context)
                    activeOfflineAccount = null
                },
                onOfflineSignInSuccess = { acc ->
                    activeOfflineAccount = acc
                }
            )
        }
    }
}
