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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.model.AuthSessionStatus
import com.example.model.PortalConfig
import com.example.model.PortalSnapshot
import com.example.model.UserRole
import com.example.ui.components.GlassMeshBackground
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LocalMeshBackdrop
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import com.example.ui.viewmodel.UiState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * Gmail-Only Two-Stage Authentication & Hardcoded 3-End Code Gate:
 * - Stage 1 (signedInEmail == null): Continue with Google (Gmail Sign-In only; zero offline sign-in).
 * - Stage 2 (signedInEmail != null): Verify matching End + 6-digit numeric ID issued by Principal/Teacher.
 */
@Composable
fun AuthScreen(
    themeMode: AppThemeMode,
    onThemeCycle: () -> Unit,
    signedInEmail: String?,
    signedInName: String?,
    portalState: UiState<PortalSnapshot>?,
    isVerifying: Boolean,
    verificationError: String?,
    onClearError: () -> Unit,
    onVerifyEnd: (role: UserRole, sixDigitCode: String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val palette = LocalGlassPalette.current
    val meshBackdrop = rememberLayerBackdrop()

    var isSigningInGoogle by remember { mutableStateOf(false) }
    var isCheckingAutoSignIn by remember { mutableStateOf(signedInEmail == null) }
    var googleError by remember { mutableStateOf<String?>(null) }

    val normalizedGmail = remember(signedInEmail) { PortalConfig.normalizeEmail(signedInEmail) }
    val isPrincipalGmail = remember(normalizedGmail) { PortalConfig.isHardcodedPrincipal(normalizedGmail) }

    var selectedRole by rememberSaveable(normalizedGmail) {
        mutableStateOf(if (isPrincipalGmail) UserRole.PRINCIPAL else UserRole.TEACHER)
    }
    var sixDigitCodeInput by rememberSaveable(normalizedGmail) { mutableStateOf("") }

    LaunchedEffect(signedInEmail) {
        if (signedInEmail == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { isCheckingAutoSignIn = false },
                onUnauthenticated = { isCheckingAutoSignIn = false },
                scope = scope
            )
        } else {
            isCheckingAutoSignIn = false
        }
    }

    val snap = (portalState as? UiState.Success)?.data
    val isRevoked = snap?.sessionStatus == AuthSessionStatus.REVOKED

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
                                text = "GMAIL + 6-DIGIT ID · 3 ENDS",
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
                                text = "Unified Web & Android Portal · Gmail + 6-Digit Master ID",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (signedInEmail == null) {
                        // STAGE 1: Google / Gmail Sign-In Only
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "STEP 1 · GOOGLE GMAIL SIGN-IN",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.1.sp,
                                    color = palette.accent
                                )
                                Text(
                                    text = "Sign in with your Gmail account first. One Gmail has one permanent 6-digit ID shared across Web and Android.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )

                                if (googleError != null) {
                                    ErrorBanner(googleError!!)
                                }

                                LiquidButton(
                                    onClick = {
                                        googleError = null
                                        isSigningInGoogle = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = { isSigningInGoogle = false },
                                            onAuthError = { msg ->
                                                isSigningInGoogle = false
                                                googleError = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = { isSigningInGoogle = false }
                                        )
                                    },
                                    enabled = !isSigningInGoogle && !isCheckingAutoSignIn,
                                    isAccent = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isSigningInGoogle || isCheckingAutoSignIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = if (isCheckingAutoSignIn) "Checking Gmail session..." else "Signing in...",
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
                                            text = "Continue with Google (Gmail)",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    } else if (portalState is UiState.Loading) {
                        LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                                Text(
                                    text = "Verifying $normalizedGmail with Firestore...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // STAGE 2: Signed-in Gmail + Mandatory 6-Digit Master ID Verification
                        LiquidGlassCard(
                            cornerRadius = 26.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "SIGNED-IN GMAIL",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 1.sp,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = normalizedGmail,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!signedInName.isNullOrBlank()) {
                                            Text(
                                                text = signedInName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, palette.glassBorder),
                                        modifier = Modifier.testTag("switch_gmail_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Switch Gmail", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Switch", fontWeight = FontWeight.Bold)
                                    }
                                }

                                if (isRevoked) {
                                    Surface(
                                        color = RoseSolid.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.45f)),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Block, contentDescription = null, tint = RoseSolid)
                                            Column {
                                                Text(
                                                    text = "Access Revoked by Principal",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Black,
                                                    color = RoseSolid
                                                )
                                                Text(
                                                    text = "Your 6-digit ID (${snap?.assignedCode.orEmpty()}) was revoked. Ask the Principal to reinstate your ID.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = "SELECT YOUR PORTAL END",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.1.sp,
                                    color = palette.textMuted
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UserRole.entries.forEach { role ->
                                        val allowedRole = role != UserRole.PRINCIPAL || isPrincipalGmail
                                        val selected = selectedRole == role
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = when {
                                                !allowedRole -> palette.inputBg.copy(alpha = 0.45f)
                                                selected -> palette.accent
                                                else -> palette.inputBg
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) palette.accent else palette.glassBorder
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable(enabled = allowedRole) {
                                                    selectedRole = role
                                                    onClearError()
                                                }
                                                .testTag("auth_role_${role.wireValue}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(if (allowedRole) role.emoji else "🔒", fontSize = 20.sp)
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = role.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Black,
                                                    color = when {
                                                        !allowedRole -> palette.textMuted
                                                        selected -> Color.White
                                                        else -> palette.textPrimary
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isPrincipalGmail && selectedRole == UserRole.PRINCIPAL) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.accentLight,
                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { sixDigitCodeInput = PortalConfig.SCHOOL_MASTER_CODE }
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Principal Master Code (tap to fill)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Black,
                                                    color = palette.accent
                                                )
                                                Text(
                                                    text = "Verified hardcoded Principal Gmail",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            Text(
                                                text = PortalConfig.SCHOOL_MASTER_CODE,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 18.sp,
                                                letterSpacing = 2.sp,
                                                color = palette.accent
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = when (selectedRole) {
                                            UserRole.TEACHER -> "Enter the 6-digit Teacher ID issued for $normalizedGmail by the Principal."
                                            UserRole.STUDENT -> "Enter the 6-digit Student ID issued for $normalizedGmail by your Teacher/Principal."
                                            UserRole.PRINCIPAL -> "Enter your 6-digit Principal Master Code."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }

                                OutlinedTextField(
                                    value = sixDigitCodeInput,
                                    onValueChange = { raw ->
                                        sixDigitCodeInput = raw.filter { it.isDigit() }.take(6)
                                        onClearError()
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = palette.accent) },
                                    placeholder = {
                                        Text(
                                            text = "6-Digit Access ID (e.g. 482913)",
                                            color = palette.textMuted
                                        )
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        letterSpacing = 4.sp,
                                        color = palette.textPrimary
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = palette.inputBg,
                                        unfocusedContainerColor = palette.inputBg,
                                        focusedBorderColor = palette.accent,
                                        unfocusedBorderColor = palette.inputBorder,
                                        focusedTextColor = palette.textPrimary,
                                        unfocusedTextColor = palette.textPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("six_digit_code_input")
                                )

                                val displayError = verificationError
                                    ?: (portalState as? UiState.Error)?.message
                                if (displayError != null) {
                                    ErrorBanner(displayError)
                                }

                                LiquidButton(
                                    onClick = { onVerifyEnd(selectedRole, sixDigitCodeInput) },
                                    enabled = !isVerifying && sixDigitCodeInput.length == 6,
                                    isAccent = true,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("verify_code_enter_button")
                                ) {
                                    if (isVerifying) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Verifying Gmail + ID...", fontWeight = FontWeight.Black, color = Color.White)
                                    } else {
                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Verify & Enter ${selectedRole.label} End",
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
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

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}
