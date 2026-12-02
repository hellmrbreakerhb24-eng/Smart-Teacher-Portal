package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.BuildConfig
import com.example.model.LiquidGlassConfig
import com.example.model.PortalModal
import com.example.model.UserRole
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidSlider
import com.example.ui.components.LiquidToggle
import com.example.ui.components.LocalMeshBackdrop
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseDarkBg
import com.example.ui.theme.RoseLightBg
import com.example.ui.theme.RoseSolid
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt

@Composable
fun MasterSyncModalHost(
    modalState: PortalModal?,
    initialClassName: String,
    assignedCode: String,
    schoolCode: String,
    activeRole: UserRole,
    displayName: String,
    userEmail: String?,
    glassConfig: LiquidGlassConfig,
    onDismiss: () -> Unit,
    onCreateClass: (String) -> Unit,
    onRenameClass: (String) -> Unit,
    onConfirmDeleteClass: () -> Unit,
    onConfirmDeleteStudent: () -> Unit,
    onUpdateGlassConfig: (LiquidGlassConfig) -> Unit,
    onResetGlassConfig: () -> Unit,
    onSignOut: () -> Unit
) {
    when (modalState) {
        PortalModal.CREATE_CLASS -> CreateClassDialog(
            onDismiss = onDismiss,
            onCreate = onCreateClass
        )
        PortalModal.RENAME_CLASS -> RenameClassDialog(
            initialName = initialClassName,
            onDismiss = onDismiss,
            onRename = onRenameClass
        )
        PortalModal.DELETE_CLASS -> ConfirmDeleteDialog(
            isClass = true,
            onDismiss = onDismiss,
            onConfirm = onConfirmDeleteClass
        )
        PortalModal.DELETE_STUDENT -> ConfirmDeleteDialog(
            isClass = false,
            onDismiss = onDismiss,
            onConfirm = onConfirmDeleteStudent
        )
        PortalModal.ACCOUNT_KEY -> AccountKeyDialog(
            assignedCode = assignedCode,
            schoolCode = schoolCode,
            activeRole = activeRole,
            displayName = displayName,
            userEmail = userEmail,
            onSignOut = onSignOut,
            onDismiss = onDismiss
        )
        PortalModal.LIQUID_SETTINGS -> LiquidGlassSettingsDialog(
            config = glassConfig,
            onUpdateConfig = onUpdateGlassConfig,
            onResetConfig = onResetGlassConfig,
            onDismiss = onDismiss
        )
        null -> Unit
    }
}

@Composable
private fun AccountKeyDialog(
    assignedCode: String,
    schoolCode: String,
    activeRole: UserRole,
    displayName: String,
    userEmail: String?,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogCard(title = "Verified End & ID 🗝️", onDismiss = onDismiss) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.inputBg,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.accentLight.copy(alpha = 0.35f))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${activeRole.emoji} ${activeRole.badgeTitle.uppercase()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.3.sp,
                        color = palette.accent
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = assignedCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 30.sp,
                        letterSpacing = 4.sp,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "School Code: $schoolCode · Synced with Web & Android",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "App v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modal_sign_out_button")
            ) {
                Text("Sign Out / Switch Gmail", fontWeight = FontWeight.Black, color = RoseSolid)
            }
        }
    }
}

@Composable
private fun LiquidGlassSettingsDialog(
    config: LiquidGlassConfig,
    onUpdateConfig: (LiquidGlassConfig) -> Unit,
    onResetConfig: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val dialogBackdrop = rememberLayerBackdrop()

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .layerBackdrop(dialogBackdrop)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(palette.modalBg, palette.bgGrad1.copy(alpha = 0.45f), palette.modalBg)
                        )
                    )
            )
            CompositionLocalProvider(LocalMeshBackdrop provides dialogBackdrop) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = palette.modalBg.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Liquid Glass Studio ✨",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = palette.textPrimary
                            )
                            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Blur Intensity", fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text("${config.blurDp.roundToInt()} dp", fontWeight = FontWeight.Black, color = palette.accent)
                            }
                            LiquidSlider(
                                value = config.blurDp,
                                onValueChange = { onUpdateConfig(config.copy(blurDp = it)) },
                                valueRange = 4f..32f,
                                modifier = Modifier.testTag("liquid_blur_slider")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Lens Refraction", fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text("${config.refractionDp.roundToInt()} dp", fontWeight = FontWeight.Black, color = palette.accent)
                            }
                            LiquidSlider(
                                value = config.refractionDp,
                                onValueChange = { onUpdateConfig(config.copy(refractionDp = it)) },
                                valueRange = 4f..36f,
                                modifier = Modifier.testTag("liquid_refraction_slider")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Card Corner Radius", fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text("${config.cornerRadiusDp.roundToInt()} dp", fontWeight = FontWeight.Black, color = palette.accent)
                            }
                            LiquidSlider(
                                value = config.cornerRadiusDp,
                                onValueChange = { onUpdateConfig(config.copy(cornerRadiusDp = it)) },
                                valueRange = 14f..36f,
                                modifier = Modifier.testTag("liquid_radius_slider")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Compact Bottom Capsule", fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                Text("Icon-only floating LiquidBottomTabs", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                            }
                            LiquidToggle(
                                checked = config.compactBottomBar,
                                onCheckedChange = { onUpdateConfig(config.copy(compactBottomBar = it)) },
                                contentDescriptionText = "Compact Bottom Capsule",
                                modifier = Modifier.testTag("liquid_compact_bar_toggle")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidButton(
                                onClick = onResetConfig,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("liquid_reset_button")
                            ) {
                                Text("Reset", fontWeight = FontWeight.Black, color = palette.textPrimary)
                            }
                            LiquidButton(
                                onClick = onDismiss,
                                isAccent = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Done", fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateClassDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    val palette = LocalGlassPalette.current
    var nameInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogCard(title = "New Class ✨", onDismiss = onDismiss) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text("e.g. Period 1 - Math 📐", color = palette.textMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(18.dp),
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
                    .testTag("create_class_name_input")
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val trimmed = nameInput.trim()
                    if (trimmed.isNotEmpty()) onCreate(trimmed)
                },
                enabled = nameInput.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_create_class_button")
            ) {
                Text("Create Class 🚀", fontWeight = FontWeight.Black, color = Color.White)
            }
        }
    }
}

@Composable
private fun RenameClassDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    val palette = LocalGlassPalette.current
    var nameInput by remember(initialName) { mutableStateOf(initialName) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogCard(title = "Rename ✏️", onDismiss = onDismiss) {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text("Class Name", color = palette.textMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(18.dp),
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
                    .testTag("rename_class_name_input")
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val trimmed = nameInput.trim()
                    if (trimmed.isNotEmpty()) onRename(trimmed)
                },
                enabled = nameInput.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_rename_class_button")
            ) {
                Text("Save Name 💾", fontWeight = FontWeight.Black, color = Color.White)
            }
        }
    }
}

@Composable
private fun ConfirmDeleteDialog(
    isClass: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = palette.modalBg,
            border = BorderStroke(1.dp, palette.glassBorder),
            shadowElevation = 18.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (palette.isDark) RoseDarkBg else RoseLightBg,
                    border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.35f)),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = RoseSolid,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Are you sure? 🗑️",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Delete this ${if (isClass) "entire class and all students" else "student"}? This action cannot be undone! 😱",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, palette.divider),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_delete_button")
                    ) {
                        Text("Cancel ❌", fontWeight = FontWeight.Black, color = palette.textPrimary)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoseSolid),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_delete_button")
                    ) {
                        Text("Delete 🚨", fontWeight = FontWeight.Black, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassDialogCard(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalGlassPalette.current
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = palette.modalBg,
        border = BorderStroke(1.dp, palette.glassBorder),
        shadowElevation = 18.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = palette.textPrimary)
                Surface(shape = CircleShape, color = palette.inputBg) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}
