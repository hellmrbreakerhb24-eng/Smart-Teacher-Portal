package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.PortalModal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseDarkBg
import com.example.ui.theme.RoseLightBg
import com.example.ui.theme.RoseSolid

@Composable
fun MasterSyncModalHost(
    modalState: PortalModal?,
    initialClassName: String,
    masterId: String,
    isWaitingForAuth: Boolean,
    rejectedMessage: String?,
    pendingApproverDeviceLabel: String?,
    onDismiss: () -> Unit,
    onCreateClass: (String) -> Unit,
    onRenameClass: (String) -> Unit,
    onConfirmDeleteClass: () -> Unit,
    onConfirmDeleteStudent: () -> Unit,
    onRequestJoinMaster: (String) -> Unit,
    onRespondToPairing: (Boolean) -> Unit
) {
    when {
        isWaitingForAuth -> VaultLockedDialog()
        rejectedMessage != null -> AccessDeniedDialog(message = rejectedMessage)
        pendingApproverDeviceLabel != null -> SecurityApprovalDialog(
            deviceLabel = pendingApproverDeviceLabel,
            onReject = { onRespondToPairing(false) },
            onApprove = { onRespondToPairing(true) }
        )
        modalState == PortalModal.CREATE_CLASS -> CreateClassDialog(
            onDismiss = onDismiss,
            onCreate = onCreateClass
        )
        modalState == PortalModal.RENAME_CLASS -> RenameClassDialog(
            initialName = initialClassName,
            onDismiss = onDismiss,
            onRename = onRenameClass
        )
        modalState == PortalModal.DELETE_CLASS -> ConfirmDeleteDialog(
            isClass = true,
            onDismiss = onDismiss,
            onConfirm = onConfirmDeleteClass
        )
        modalState == PortalModal.DELETE_STUDENT -> ConfirmDeleteDialog(
            isClass = false,
            onDismiss = onDismiss,
            onConfirm = onConfirmDeleteStudent
        )
        modalState == PortalModal.JOIN_MASTER -> JoinMasterKeyDialog(
            currentMasterId = masterId,
            onDismiss = onDismiss,
            onRequestAccess = onRequestJoinMaster
        )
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
private fun JoinMasterKeyDialog(
    currentMasterId: String,
    onDismiss: () -> Unit,
    onRequestAccess: (String) -> Unit
) {
    val palette = LocalGlassPalette.current
    var keyInput by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogCard(title = "Link Account 📱💻", onDismiss = onDismiss) {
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
                        text = "YOUR MASTER KEY 🗝️",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        color = palette.accent
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentMasterId,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 30.sp,
                        letterSpacing = 4.sp,
                        color = palette.textPrimary
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "ENTER KEY TO SYNC DEVICES 📲",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            OutlinedTextField(
                value = keyInput,
                onValueChange = { raw ->
                    val filtered = raw.uppercase().filter { it.isLetterOrDigit() }.take(6)
                    keyInput = filtered
                },
                placeholder = {
                    Text(
                        text = "e.g. A8B2X9",
                        color = palette.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    letterSpacing = 4.sp,
                    textAlign = TextAlign.Center,
                    color = palette.textPrimary
                ),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.inputBg,
                    unfocusedContainerColor = palette.inputBg,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.inputBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("join_master_key_input")
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (keyInput.length == 6) onRequestAccess(keyInput)
                },
                enabled = keyInput.length == 6,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("request_master_access_button")
            ) {
                Text("Request Access 🚀", fontWeight = FontWeight.Black, color = Color.White)
            }
        }
    }
}

@Composable
private fun VaultLockedDialog() {
    val palette = LocalGlassPalette.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = palette.modalBg,
            border = BorderStroke(1.dp, palette.glassBorder),
            shadowElevation = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentLight,
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Vault Locked",
                            tint = palette.accent,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Vault Locked 🔒",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Waiting for the original device to approve your request! ⏳✨",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.inputBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "KEEP THIS SCREEN OPEN...",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        color = palette.accent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessDeniedDialog(message: String) {
    val palette = LocalGlassPalette.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = palette.modalBg,
            border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.45f)),
            shadowElevation = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (palette.isDark) RoseDarkBg else RoseLightBg,
                    modifier = Modifier.size(76.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = "Access Denied",
                            tint = RoseSolid,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Access Denied! 🛑",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SecurityApprovalDialog(
    deviceLabel: String,
    onReject: () -> Unit,
    onApprove: () -> Unit
) {
    val palette = LocalGlassPalette.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = palette.modalBg,
            border = BorderStroke(2.dp, palette.accent.copy(alpha = 0.55f)),
            shadowElevation = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentLight,
                    modifier = Modifier.size(74.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = "Device Request",
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Security Alert! 🚨📲",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Device $deviceLabel wants full access to your Master Account! Approve? 🤔",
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
                        onClick = onReject,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reject_device_button")
                    ) {
                        Text("Reject ❌", fontWeight = FontWeight.Black, color = RoseSolid)
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("approve_device_button")
                    ) {
                        Text("Approve ✅", fontWeight = FontWeight.Black, color = Color.White)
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Surface(
                    shape = CircleShape,
                    color = palette.inputBg
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = palette.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}
