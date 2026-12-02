package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PortalPreferences
import com.example.model.AccessGrant
import com.example.model.ClassRoom
import com.example.model.PortalConfig
import com.example.model.TeacherAttendanceRecord
import com.example.model.UserRole
import com.example.model.todayIsoDate
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import com.example.util.ShareSheetHelper

/**
 * Extra Principal Pane (only accessible to hardcoded Principal Gmail).
 * Allows:
 * - Viewing Principal 1:1 6-Digit Master Code
 * - Adding Teachers (1 Gmail -> 1 deterministic 6-digit Teacher ID)
 * - Revoking / Reinstating any Teacher or Student ID immediately
 * - Syncing/migrating optional legacy RTDB web portal key
 */
@Composable
fun PrincipalAdminScreen(
    principalEmail: String,
    schoolCode: String,
    accessGrants: List<AccessGrant>,
    classes: List<ClassRoom>,
    teacherAttendance: List<TeacherAttendanceRecord>,
    onAddTeacher: (name: String, gmail: String) -> Unit,
    onSetRevoked: (code: String, revoked: Boolean) -> Unit,
    onImportWebRtdb: (rtdbKey: String) -> Unit,
    onPushWebRtdb: (rtdbKey: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val todayIso = remember { todayIsoDate() }

    var teacherName by rememberSaveable { mutableStateOf("") }
    var teacherGmail by rememberSaveable { mutableStateOf("") }
    var rtdbKeyInput by rememberSaveable { mutableStateOf(PortalPreferences.loadRtdbSyncKey(context)) }
    var copiedNotice by remember { mutableStateOf(false) }

    val teacherGrants = remember(accessGrants) {
        accessGrants.filter { it.role == UserRole.TEACHER }
    }
    val studentGrants = remember(accessGrants) {
        accessGrants.filter { it.role == UserRole.STUDENT }
    }
    val todayTeacherAttMap = remember(teacherAttendance, todayIso) {
        teacherAttendance.filter { it.isoDate == todayIso }.associateBy { it.teacherEmail.lowercase() }
    }

    val previewTeacherCode = remember(teacherGmail) {
        val clean = PortalConfig.normalizeEmail(teacherGmail)
        if (clean.contains("@") && clean.contains(".")) PortalConfig.deterministicSixDigitCode(clean) else null
    }

    val tfColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.inputBg,
        unfocusedContainerColor = palette.inputBg,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.inputBorder,
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.accentLight,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = "Principal Access Control",
                            tint = palette.accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Principal Control Pane 🏛️",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Manage Teacher IDs, revoke Student/Teacher access & link Web Portal",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Principal Master Code Summary Card
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                borderColor = palette.accent.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "PRINCIPAL MASTER CODE (1 EMAIL = 1 CODE)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = palette.accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = principalEmail,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = {
                                clipboard.setText(AnnotatedString(schoolCode))
                                copiedNotice = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.accentLight,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = if (copiedNotice) "Copied!" else schoolCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 18.sp,
                                    letterSpacing = 2.sp,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryChip("Teachers", teacherGrants.size.toString(), palette.accent, Modifier.weight(1f))
                        SummaryChip("Students", studentGrants.size.toString(), EmeraldSolid, Modifier.weight(1f))
                        SummaryChip(
                            "Revoked",
                            accessGrants.count { it.revoked }.toString(),
                            RoseSolid,
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Add Teacher Form (Principal -> Teacher ID)
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = palette.accent)
                        Text(
                            text = "Add Teacher & Issue 6-Digit ID",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                    }

                    OutlinedTextField(
                        value = teacherName,
                        onValueChange = { teacherName = it },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent) },
                        placeholder = { Text("Teacher Full Name (e.g., Prof. Verma)", color = palette.textMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(16.dp),
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_teacher_name_input")
                    )

                    OutlinedTextField(
                        value = teacherGmail,
                        onValueChange = { teacherGmail = it },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = palette.accent) },
                        placeholder = { Text("Teacher Gmail (e.g., verma@gmail.com)", color = palette.textMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(16.dp),
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_teacher_gmail_input")
                    )

                    if (previewTeacherCode != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.accentLight,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Deterministic 1:1 Teacher ID:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = previewTeacherCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    letterSpacing = 2.sp,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    LiquidButton(
                        onClick = {
                            if (teacherName.isNotBlank() && teacherGmail.isNotBlank()) {
                                onAddTeacher(teacherName, teacherGmail)
                                teacherName = ""
                                teacherGmail = ""
                            }
                        },
                        enabled = teacherName.isNotBlank() && previewTeacherCode != null,
                        isAccent = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_add_teacher_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Issue Teacher ID", fontWeight = FontWeight.Black, color = Color.White)
                    }
                }
            }
        }

        // Teachers Directory Header
        item {
            Text(
                text = "TEACHERS (${teacherGrants.size}) — REVOKE OR SHARE ID",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp,
                color = palette.textMuted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        if (teacherGrants.isEmpty()) {
            item {
                EmptyGrantCard("No teachers added yet. Issue a Teacher ID above.")
            }
        } else {
            items(teacherGrants, key = { "grant_${it.code}" }) { grant ->
                val tClasses = classes.filter {
                    it.teacherEmail.equals(grant.email, ignoreCase = true) ||
                        (grant.boundUid.isNotBlank() && it.teacherUid == grant.boundUid)
                }
                val todayAtt = todayTeacherAttMap[grant.email.lowercase()]
                val metaLine = buildString {
                    append("${tClasses.size} Class(es)")
                    if (tClasses.isNotEmpty()) {
                        append(": ${tClasses.joinToString { it.name }}")
                    }
                    append(" · Today: ")
                    append(todayAtt?.status?.wireValue ?: "Not marked")
                }
                AccessGrantCard(
                    grant = grant,
                    subtitleMeta = metaLine,
                    onShare = { ShareSheetHelper.shareCredentialId(context, grant) },
                    onToggleRevoke = { onSetRevoked(grant.code, !grant.revoked) }
                )
            }
        }

        // Students Directory Header
        item {
            Text(
                text = "STUDENTS (${studentGrants.size}) — REVOKE OR REINSTATE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.1.sp,
                color = palette.textMuted,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        if (studentGrants.isEmpty()) {
            item {
                EmptyGrantCard("No students added yet. Teachers can add students inside Class Roster.")
            }
        } else {
            items(studentGrants, key = { "grant_${it.code}" }) { grant ->
                AccessGrantCard(
                    grant = grant,
                    onShare = { ShareSheetHelper.shareCredentialId(context, grant) },
                    onToggleRevoke = { onSetRevoked(grant.code, !grant.revoked) }
                )
            }
        }

        // Live Web App Link & Optional Legacy RTDB Sync Card
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = EmeraldSolid)
                        Text(
                            text = "Web App Live Link & RTDB Bridge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = "Your Web Portal and this Android app now share the same live Firestore project & 6-digit IDs automatically. Optional: Pull or push legacy attendance-a95ee RTDB data below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = rtdbKeyInput,
                        onValueChange = { rtdbKeyInput = it },
                        placeholder = { Text("Legacy Web RTDB Key (optional)", color = palette.textMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = tfColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_rtdb_key_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (rtdbKeyInput.isNotBlank()) onImportWebRtdb(rtdbKeyInput) },
                            enabled = rtdbKeyInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(Modifier.width(6.dp))
                            Text("Pull Web", fontWeight = FontWeight.Bold, color = palette.accent)
                        }
                        OutlinedButton(
                            onClick = { if (rtdbKeyInput.isNotBlank()) onPushWebRtdb(rtdbKeyInput) },
                            enabled = rtdbKeyInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, EmeraldSolid.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldSolid)
                            Spacer(Modifier.width(6.dp))
                            Text("Push Web", fontWeight = FontWeight.Bold, color = EmeraldSolid)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = color)
            Text(label.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Black, color = palette.textMuted)
        }
    }
}

@Composable
private fun EmptyGrantCard(message: String) {
    val palette = LocalGlassPalette.current
    LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun AccessGrantCard(
    grant: AccessGrant,
    subtitleMeta: String? = null,
    onShare: () -> Unit,
    onToggleRevoke: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val statusColor = if (grant.revoked) RoseSolid else EmeraldSolid

    LiquidGlassCard(
        cornerRadius = 22.dp,
        borderColor = statusColor.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grant_card_${grant.code}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${grant.role.emoji} ${grant.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = CircleShape,
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (grant.revoked) "REVOKED" else "ACTIVE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = grant.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitleMeta.isNullOrBlank()) {
                        Text(
                            text = subtitleMeta,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (grant.role == UserRole.STUDENT && grant.className.isNotBlank()) {
                        Text(
                            text = "${grant.className} · Roll ${grant.rollNo} · Issued by ${grant.issuedByEmail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.inputBg,
                    border = BorderStroke(1.dp, palette.glassBorder)
                ) {
                    Text(
                        text = grant.code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        letterSpacing = 1.5.sp,
                        color = palette.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.glassBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share ID", tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share ID", fontWeight = FontWeight.Bold, color = palette.accent)
                }

                OutlinedButton(
                    onClick = onToggleRevoke,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (grant.revoked) EmeraldSolid.copy(alpha = 0.12f) else RoseSolid.copy(alpha = 0.10f)
                    ),
                    border = BorderStroke(1.dp, if (grant.revoked) EmeraldSolid else RoseSolid),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("revoke_toggle_${grant.code}")
                ) {
                    Icon(
                        imageVector = if (grant.revoked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                        contentDescription = if (grant.revoked) "Reinstate ID" else "Revoke ID",
                        tint = if (grant.revoked) EmeraldSolid else RoseSolid,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (grant.revoked) "Reinstate" else "Revoke ID",
                        fontWeight = FontWeight.Black,
                        color = if (grant.revoked) EmeraldSolid else RoseSolid
                    )
                }
            }
        }
    }
}
