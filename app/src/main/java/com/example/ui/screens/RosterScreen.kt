package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccessGrant
import com.example.model.ClassRoom
import com.example.model.PortalConfig
import com.example.model.UserRole
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import com.example.model.todayIsoDate
import com.example.ui.components.GradeBadgeChip
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AmberDarkBg
import com.example.ui.theme.AmberLightBg
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import com.example.util.ShareSheetHelper

@Composable
fun RosterScreen(
    classRoom: ClassRoom,
    activeRole: UserRole,
    accessGrants: List<AccessGrant>,
    isAddingStudent: Boolean,
    onToggleAddStudent: () -> Unit,
    onAddStudent: (rollNo: String, name: String, studentEmail: String) -> Unit,
    onSelectStudent: (String) -> Unit,
    onGoToAttendance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val canEdit = activeRole == UserRole.TEACHER

    val todayStr = todayIsoDate()
    val todayMarked = classRoom.attendance[todayStr]?.size ?: 0
    val showAttendanceBanner = canEdit && classRoom.students.isNotEmpty() && todayMarked < classRoom.students.size

    var rollInput by rememberSaveable { mutableStateOf("") }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var emailInput by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val grantMap = remember(accessGrants) { accessGrants.associateBy { it.code } }

    val previewStudentCode = remember(emailInput) {
        val clean = PortalConfig.normalizeEmail(emailInput)
        if (clean.contains("@") && clean.contains(".")) PortalConfig.deterministicSixDigitCode(clean) else null
    }

    val filteredStudents = remember(classRoom.students, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) classRoom.students
        else classRoom.students.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.rollNo.contains(q, ignoreCase = true) ||
                it.email.contains(q, ignoreCase = true) ||
                it.studentCode.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (showAttendanceBanner) {
            item {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    borderColor = AmberSolid.copy(alpha = 0.45f),
                    tintColor = if (palette.isDark) AmberDarkBg else AmberLightBg.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFFFCD34D), AmberSolid)),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Action Needed! 🚨",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Black,
                                color = if (palette.isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                            )
                            Text(
                                text = "Attendance not finished! 📅",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isDark) Color(0xFFFCD34D) else Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onGoToAttendance,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberSolid,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("take_attendance_now_button")
                        ) {
                            Text("Take Now ✍️", fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "${classRoom.name} 🎒",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${classRoom.students.size} Students enrolled 🧑‍🎓" + if (!canEdit) " · Read-Only" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (classRoom.students.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.glassBg,
                            border = BorderStroke(1.dp, palette.glassBorder)
                        ) {
                            IconButton(
                                onClick = { ShareSheetHelper.shareClassSummary(context, classRoom) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("share_class_summary_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share Class Summary",
                                    tint = palette.accent
                                )
                            }
                        }
                    }

                    if (canEdit) {
                        LiquidButton(
                            onClick = onToggleAddStudent,
                            isAccent = !isAddingStudent,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("toggle_add_student_button")
                        ) {
                            Icon(
                                imageVector = if (isAddingStudent) Icons.Rounded.Close else Icons.Rounded.PersonAdd,
                                contentDescription = if (isAddingStudent) "Cancel" else "Add Student",
                                tint = if (isAddingStudent) palette.accent else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isAddingStudent) "Cancel" else "Add",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = if (isAddingStudent) palette.accent else Color.White
                            )
                        }
                    }
                }
            }
        }

        if (canEdit) {
            item {
                AnimatedVisibility(
                    visible = isAddingStudent,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    LiquidGlassCard(
                        cornerRadius = 26.dp,
                        borderColor = palette.accent.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val tfColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.inputBg,
                                unfocusedContainerColor = palette.inputBg,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.inputBorder,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            )
                            OutlinedTextField(
                                value = rollInput,
                                onValueChange = { rollInput = it },
                                placeholder = { Text("Roll No. 🔢", color = palette.textMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_student_roll_input")
                            )
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                placeholder = { Text("Full Name 📝", color = palette.textMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_student_name_input")
                            )
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = palette.accent) },
                                placeholder = { Text("Student Gmail (issues 6-digit ID) 📧", color = palette.textMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("new_student_email_input")
                            )
                            if (previewStudentCode != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.accentLight,
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Issued Student 6-Digit ID:",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = previewStudentCode,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Black,
                                            color = palette.accent,
                                            letterSpacing = 1.5.sp
                                        )
                                    }
                                }
                            }
                            LiquidButton(
                                onClick = {
                                    if (rollInput.isNotBlank() && nameInput.isNotBlank() && previewStudentCode != null) {
                                        onAddStudent(rollInput, nameInput, emailInput)
                                        rollInput = ""
                                        nameInput = ""
                                        emailInput = ""
                                    }
                                },
                                enabled = rollInput.isNotBlank() && nameInput.isNotBlank() && previewStudentCode != null,
                                isAccent = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_student_button")
                            ) {
                                Text("Save Student & Issue 6-Digit ID ✅", fontWeight = FontWeight.Black, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        if (classRoom.students.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    placeholder = { Text("Search name, roll no, Gmail, or ID...", color = palette.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.glassBg,
                        unfocusedContainerColor = palette.glassBg,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.glassBorder,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("roster_search_input")
                )
            }
        }

        if (filteredStudents.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.inputBg,
                            border = BorderStroke(1.dp, palette.glassBorder),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AmberSolid,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (classRoom.students.isEmpty()) "No students yet! 🌱" else "No matching students",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (classRoom.students.isEmpty() && canEdit) {
                                "Tap 'Add' to register a student with Gmail + 6-digit ID."
                            } else if (classRoom.students.isEmpty()) {
                                "Waiting for Teacher or Principal to add students."
                            } else {
                                "Try a different name or roll number."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    filteredStudents.forEachIndexed { idx, student ->
                        val avg = getStudentAverage(student)
                        val att = getStudentAttendanceStats(student.id, classRoom.attendance)
                        val grant = grantMap[student.studentCode]
                        val isRevoked = grant?.revoked == true

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectStudent(student.id) }
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("student_row_${student.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.accentLight,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = student.rollNo,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Black,
                                        color = palette.accent
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = student.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isRevoked) {
                                        Surface(shape = CircleShape, color = RoseSolid.copy(alpha = 0.16f)) {
                                            Text(
                                                text = "REVOKED",
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Black,
                                                color = RoseSolid,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${att.percentage}% att · ${student.marks.size} exams" +
                                        if (student.studentCode.isNotBlank()) " · ID ${student.studentCode}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (canEdit && student.studentCode.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        val shareGrant = grant ?: AccessGrant(
                                            code = student.studentCode,
                                            schoolCode = PortalConfig.SCHOOL_MASTER_CODE,
                                            email = student.email,
                                            displayName = student.name,
                                            role = UserRole.STUDENT,
                                            rollNo = student.rollNo,
                                            classId = classRoom.id,
                                            className = classRoom.name
                                        )
                                        ShareSheetHelper.shareCredentialId(context, shareGrant)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = "Share Student ID ${student.studentCode}",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (student.marks.isNotEmpty()) {
                                GradeBadgeChip(
                                    percent = avg,
                                    textOverride = "$avg%"
                                )
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "View ${student.name}",
                                tint = palette.textMuted
                            )
                        }
                        if (idx < filteredStudents.lastIndex) {
                            HorizontalDivider(color = palette.divider, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}
