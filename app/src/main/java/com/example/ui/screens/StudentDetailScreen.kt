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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClassRoom
import com.example.model.Student
import com.example.model.UserRole
import com.example.model.getAiAnalysis
import com.example.model.getGradeLetter
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import com.example.ui.components.ExamScoreProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.GradeBadgeChip
import com.example.ui.components.LiquidButton
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import com.example.util.ShareSheetHelper
import java.util.Locale

@Composable
fun StudentDetailScreen(
    classRoom: ClassRoom,
    student: Student,
    activeRole: UserRole,
    onBack: () -> Unit,
    onDeleteStudentClick: () -> Unit,
    onAddMark: (subject: String, obtained: Double, max: Double) -> Unit,
    onDeleteMark: (markId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val canEdit = activeRole == UserRole.PRINCIPAL || activeRole == UserRole.TEACHER
    val palette = LocalGlassPalette.current
    val context = LocalContext.current

    val att = getStudentAttendanceStats(student.id, classRoom.attendance)
    val avg = getStudentAverage(student)
    val overallGrade = getGradeLetter(avg)
    val aiReport = getAiAnalysis(student, classRoom.attendance)

    var subjectInput by rememberSaveable { mutableStateOf("") }
    var scoreInput by rememberSaveable { mutableStateOf("") }
    var maxScoreInput by rememberSaveable { mutableStateOf("100") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back & Share Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    color = palette.glassBg,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("student_detail_back")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Back",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Back 🔙",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = palette.textSecondary
                        )
                    }
                }

                Surface(
                    onClick = { ShareSheetHelper.shareStudentReport(context, classRoom, student) },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.accentLight,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("share_student_report_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share Student Report",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Share Report",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.accent
                        )
                    }
                }
            }
        }

        // Hero Student Header Card
        item {
            GlassCard(
                cornerRadius = 30.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 52.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.inputBg,
                            border = BorderStroke(1.dp, palette.inputBorder)
                        ) {
                            Text(
                                text = "ROLL NO: ${student.rollNo} 🎓",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Average:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textSecondary
                            )
                            if (student.marks.isNotEmpty()) {
                                GradeBadgeChip(
                                    percent = avg,
                                    textOverride = "$avg% (${overallGrade.letter})"
                                )
                            } else {
                                Text(
                                    text = "N/A 🤷",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }

                    if (canEdit) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.inputBg,
                            border = BorderStroke(1.dp, palette.glassBorder),
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            IconButton(
                                onClick = onDeleteStudentClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_student_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Student",
                                    tint = RoseSolid
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3-Column Attendance Breakdown
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AttendanceStatTile(
                    count = att.present,
                    label = "Present",
                    valueColor = if (palette.isDark) EmeraldSolid else EmeraldDark,
                    modifier = Modifier.weight(1f)
                )
                AttendanceStatTile(
                    count = att.absent,
                    label = "Absent",
                    valueColor = RoseSolid,
                    modifier = Modifier.weight(1f)
                )
                AttendanceStatTile(
                    count = att.late,
                    label = "Late",
                    valueColor = AmberSolid,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // AI Performance Report Card
        item {
            GlassCard(
                cornerRadius = 30.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "AI PERFORMANCE REPORT 🤖📈",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                            color = palette.accent
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.inputBg,
                        border = BorderStroke(1.dp, palette.inputBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            if (!aiReport.hasData) {
                                Text(
                                    text = "Not enough data for AI analysis yet. Add some magic! ✨📊",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = palette.textMuted
                                )
                            } else {
                                val annotated = buildAnnotatedString {
                                    append("Based on recent data, ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Black, color = palette.textPrimary)) {
                                        append(student.name)
                                    }
                                    append(" is currently ")
                                    when (aiReport.attendanceTier) {
                                        2 -> withStyle(SpanStyle(fontWeight = FontWeight.Black, color = EmeraldSolid)) {
                                            append("attending very regularly 🌟")
                                        }
                                        1 -> withStyle(SpanStyle(fontWeight = FontWeight.Black, color = AmberSolid)) {
                                            append("maintaining acceptable attendance 📅")
                                        }
                                        0 -> withStyle(SpanStyle(fontWeight = FontWeight.Black, color = RoseSolid)) {
                                            append("missing a lot of classes 🚨")
                                        }
                                        else -> append("has no attendance records 📭")
                                    }
                                    append(". Academically, they are ")
                                    if (aiReport.bestSubjectName != null && aiReport.bestSubjectPercent != null) {
                                        append("excelling in ")
                                        withStyle(SpanStyle(fontWeight = FontWeight.Black, color = palette.textPrimary)) {
                                            append(aiReport.bestSubjectName)
                                        }
                                        append(" (${aiReport.bestSubjectPercent}%) ")
                                        if (aiReport.worstSubjectName != null && (aiReport.worstSubjectPercent ?: 100) < 60) {
                                            append("but struggling with ")
                                            withStyle(SpanStyle(fontWeight = FontWeight.Black, color = palette.textPrimary)) {
                                                append(aiReport.worstSubjectName)
                                            }
                                            append(" (${aiReport.worstSubjectPercent}%) 📉.")
                                        } else {
                                            append("and maintaining steady scores 📈.")
                                        }
                                    } else {
                                        append("hasn't received any exam scores yet 📝.")
                                    }
                                    if (aiReport.attendanceWarningSubject != null) {
                                        append(" Poor attendance is likely impacting ${aiReport.attendanceWarningSubject} ⚠️.")
                                    }
                                }
                                Text(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    lineHeight = 21.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (canEdit || student.marks.isEmpty()) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ACADEMIC ANALYSIS 📚",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        color = palette.textMuted,
                        modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
                    )
                    GlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (canEdit) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = palette.inputBg,
                                    border = BorderStroke(1.dp, palette.inputBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Add Exam Score ✍️",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                color = palette.textPrimary
                                            )
                                        }

                                        val tfColors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = palette.glassBg,
                                            unfocusedContainerColor = palette.glassBg,
                                            focusedBorderColor = palette.accent,
                                            unfocusedBorderColor = palette.glassBorder,
                                            focusedTextColor = palette.textPrimary,
                                            unfocusedTextColor = palette.textPrimary
                                        )

                                        OutlinedTextField(
                                            value = subjectInput,
                                            onValueChange = { subjectInput = it },
                                            placeholder = { Text("Subject Name (e.g., Math) 📏", color = palette.textMuted) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                            shape = RoundedCornerShape(16.dp),
                                            colors = tfColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("mark_subject_input")
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "SCORE 🎯",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = palette.textMuted,
                                                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                                )
                                                OutlinedTextField(
                                                    value = scoreInput,
                                                    onValueChange = { scoreInput = it },
                                                    placeholder = { Text("85", color = palette.textMuted) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = tfColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("mark_obtained_input")
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "OUT OF 💯",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = palette.textMuted,
                                                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                                )
                                                OutlinedTextField(
                                                    value = maxScoreInput,
                                                    onValueChange = { maxScoreInput = it },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    shape = RoundedCornerShape(16.dp),
                                                    colors = tfColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("mark_max_input")
                                                )
                                            }
                                        }

                                        val obtVal = scoreInput.toDoubleOrNull()
                                        val maxVal = maxScoreInput.toDoubleOrNull()
                                        val canSubmit = subjectInput.isNotBlank() &&
                                            obtVal != null && obtVal >= 0.0 &&
                                            maxVal != null && maxVal > 0.0

                                        LiquidButton(
                                            onClick = {
                                                if (obtVal != null && maxVal != null && subjectInput.isNotBlank() && obtVal >= 0.0 && maxVal > 0.0) {
                                                    onAddMark(subjectInput, obtVal, maxVal)
                                                    subjectInput = ""
                                                    scoreInput = ""
                                                    maxScoreInput = "100"
                                                }
                                            },
                                            enabled = canSubmit,
                                            isAccent = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("add_mark_button")
                                        ) {
                                            Text("Add Score ➕", fontWeight = FontWeight.Black, color = Color.White)
                                        }
                                    }
                                }
                            }

                            if (student.marks.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = palette.inputBg,
                                    border = BorderStroke(1.dp, palette.divider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No marks yet! 📝",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(vertical = 28.dp, horizontal = 16.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (student.marks.isNotEmpty()) {
            items(student.marks, key = { it.id }) { mark ->
                GlassCard(
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = mark.subject,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Black,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatMarkNum(mark.obtained)} out of ${formatMarkNum(mark.max)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textMuted
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${mark.percentage}%",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Black,
                                    color = palette.textPrimary
                                )
                                GradeBadgeChip(percent = mark.percentage)
                                if (canEdit) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.inputBg,
                                        border = BorderStroke(1.dp, palette.divider)
                                    ) {
                                        IconButton(
                                            onClick = { onDeleteMark(mark.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_mark_${mark.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Delete ${mark.subject} mark",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        ExamScoreProgressBar(percent = mark.percentage)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceStatTile(
    count: Int,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        cornerRadius = 20.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = valueColor
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp,
                color = palette.textMuted
            )
        }
    }
}

private fun formatMarkNum(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
}
