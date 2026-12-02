package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.data.PortalPreferences
import com.example.model.OfflineAccount
import com.example.model.UserRole
import com.example.ui.components.GlassMeshBackground
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LocalMeshBackdrop
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGlassPalette
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class AuthModeTab {
    ONLINE_EMAIL,
    OFFLINE_LOCAL
}

@Composable
fun AuthScreen(
    themeMode: AppThemeMode,
    onThemeCycle: () -> Unit,
    onAuthSuccess: () -> Unit,
    onOfflineSignInSuccess: (OfflineAccount) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val palette = LocalGlassPalette.current
    val meshBackdrop = rememberLayerBackdrop()

    var authTab by rememberSaveable { mutableStateOf(AuthModeTab.ONLINE_EMAIL) }
    var selectedRole by rememberSaveable { mutableStateOf(PortalPreferences.loadSelectedOnlineRole(context)) }
    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAutoSignIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Offline Sign-In fields
    var offlineName by rememberSaveable { mutableStateOf("") }
    var offlineEmail by rememberSaveable { mutableStateOf("") }
    var offlinePasscode by rememberSaveable { mutableStateOf("") }
    val savedOfflineAccounts = remember { PortalPreferences.getOfflineAccounts(context) }

    LaunchedEffect(Unit) {
        val activeOffline = PortalPreferences.getCurrentOfflineSession(context)
        if (activeOffline != null) {
            isCheckingAutoSignIn = false
            onOfflineSignInSuccess(activeOffline)
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAutoSignIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAutoSignIn = false
            },
            scope = scope
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(meshBackdrop)) {
            GlassMeshBackground()
        }

        CompositionLocalProvider(LocalMeshBackdrop provides meshBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accentLight,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = "PRINCIPAL · TEACHER · STUDENT",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.9.sp,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }

                        Surface(
                            onClick = onThemeCycle,
                            shape = CircleShape,
                            color = palette.glassBg,
                            border = BorderStroke(1.dp, palette.glassBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(themeMode.emoji)
                            }
                        }
                    }

                    // Hero Card
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accentLight,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                                modifier = Modifier.size(70.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = "Smart Teacher Portal",
                                        tint = palette.accent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Smart Teacher Portal",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Notices, Direct Principal Complaints, Rosters & Attendance",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Role Selector across all 3 ends
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "SELECT YOUR END",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp,
                                color = palette.textMuted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                UserRole.entries.forEach { role ->
                                    val selected = selectedRole == role
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (selected) palette.accent else palette.inputBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accent else palette.glassBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable {
                                                selectedRole = role
                                                PortalPreferences.saveSelectedOnlineRole(context, role, markPending = true)
                                            }
                                            .testTag("auth_role_${role.wireValue}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(role.emoji, fontSize = 20.sp)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = role.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Black,
                                                color = if (selected) Color.White else palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Mode Switcher: Online Email vs Offline Account
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ModeTabPill(
                                    label = "Online Email Sync",
                                    selected = authTab == AuthModeTab.ONLINE_EMAIL,
                                    onClick = {
                                        errorMessage = null
                                        authTab = AuthModeTab.ONLINE_EMAIL
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tab_online_sign_in")
                                )
                                ModeTabPill(
                                    label = "Offline Sign-In",
                                    selected = authTab == AuthModeTab.OFFLINE_LOCAL,
                                    onClick = {
                                        errorMessage = null
                                        authTab = AuthModeTab.OFFLINE_LOCAL
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tab_offline_sign_in")
                                )
                            }

                            if (errorMessage != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            if (authTab == AuthModeTab.ONLINE_EMAIL) {
                                Text(
                                    text = "Sign in with your Google Email account for live Firestore sync across Principal, Teacher, and Student devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )

                                LiquidButton(
                                    onClick = {
                                        errorMessage = null
                                        isLoading = true
                                        PortalPreferences.saveSelectedOnlineRole(context, selectedRole, markPending = true)
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = {
                                                isLoading = false
                                            }
                                        )
                                    },
                                    enabled = !isLoading && !isCheckingAutoSignIn,
                                    isAccent = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isLoading || isCheckingAutoSignIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = if (isCheckingAutoSignIn) "Checking email session..." else "Signing in...",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Continue with Google Email (${selectedRole.label})",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            } else {
                                val tfColors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = palette.inputBg,
                                    unfocusedContainerColor = palette.inputBg,
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.inputBorder,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary
                                )

                                Text(
                                    text = "Create or sign in to a local device account with your email, passcode & role — works 100% offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )

                                OutlinedTextField(
                                    value = offlineName,
                                    onValueChange = { offlineName = it },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent) },
                                    placeholder = { Text("Full Name (e.g., Dr. Sharma)", color = palette.textMuted) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = tfColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_name_input")
                                )

                                OutlinedTextField(
                                    value = offlineEmail,
                                    onValueChange = { offlineEmail = it },
                                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = palette.accent) },
                                    placeholder = { Text("Email or School ID", color = palette.textMuted) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = tfColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_email_input")
                                )

                                OutlinedTextField(
                                    value = offlinePasscode,
                                    onValueChange = { offlinePasscode = it },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent) },
                                    placeholder = { Text("Passcode (min 4 chars)", color = palette.textMuted) },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = tfColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_passcode_input")
                                )

                                LiquidButton(
                                    onClick = {
                                        errorMessage = null
                                        PortalPreferences.signInOffline(
                                            context = context,
                                            email = offlineEmail,
                                            displayName = offlineName,
                                            passcode = offlinePasscode,
                                            role = selectedRole
                                        ).onSuccess { acc ->
                                            onOfflineSignInSuccess(acc)
                                        }.onFailure { err ->
                                            errorMessage = err.localizedMessage ?: "Offline sign-in failed."
                                        }
                                    },
                                    isAccent = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_sign_in_submit")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OfflineBolt,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Sign In Offline as ${selectedRole.label}",
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                }

                                if (savedOfflineAccounts.isNotEmpty()) {
                                    Text(
                                        text = "SAVED OFFLINE ACCOUNTS",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.sp,
                                        color = palette.textMuted
                                    )
                                    savedOfflineAccounts.take(4).forEach { saved ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = palette.inputBg,
                                            border = BorderStroke(1.dp, palette.glassBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    val activated = PortalPreferences.activateSavedOfflineAccount(context, saved)
                                                    onOfflineSignInSuccess(activated)
                                                }
                                                .testTag("quick_offline_${saved.email}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${saved.role.emoji} ${saved.displayName}",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Black,
                                                        color = palette.textPrimary
                                                    )
                                                    Text(
                                                        text = "${saved.email} · ${saved.role.badgeTitle}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.textMuted
                                                    )
                                                }
                                                Text(
                                                    text = "Tap to enter",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = palette.accent
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accentLight else palette.inputBg,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.glassBorder),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = if (selected) palette.accent else palette.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        )
    }
}
