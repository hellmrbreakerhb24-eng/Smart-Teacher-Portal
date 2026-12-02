package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TeacherAttendanceRecord
import com.example.model.TeacherAttendanceStatus
import com.example.model.formatIsoDateLong
import com.example.model.formatShortTimestamp
import com.example.model.todayIsoDate
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid

fun teacherStatusColor(status: TeacherAttendanceStatus?): Color = when (status) {
    TeacherAttendanceStatus.PRESENT -> EmeraldSolid
    TeacherAttendanceStatus.LATE -> AmberSolid
    TeacherAttendanceStatus.ABSENT -> RoseSolid
    TeacherAttendanceStatus.ON_LEAVE -> Color(0xFF06B6D4)
    null -> Color(0xFF94A3B8)
}

/**
 * Interactive card allowing Class Teachers to submit & update their own daily attendance,
 * synced in real time to the Principal Dashboard.
 */
@Composable
fun TeacherSelfAttendanceCard(
    todayRecord: TeacherAttendanceRecord?,
    onSubmitTeacherAttendance: (TeacherAttendanceStatus, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val todayIso = remember { todayIsoDate() }

    var selectedStatus by rememberSaveable(todayRecord?.status) {
        mutableStateOf(todayRecord?.status ?: TeacherAttendanceStatus.PRESENT)
    }
    var noteInput by rememberSaveable(todayRecord?.note) {
        mutableStateOf(todayRecord?.note.orEmpty())
    }

    val statusTint = teacherStatusColor(todayRecord?.status)

    LiquidGlassCard(
        cornerRadius = 26.dp,
        borderColor = (todayRecord?.let { statusTint } ?: palette.accent).copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("teacher_self_attendance_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "My Attendance → Principal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatIsoDateLong(todayIso),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textMuted
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = statusTint.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusTint.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (todayRecord != null) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusTint,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = todayRecord?.status?.wireValue?.uppercase() ?: "NOT SENT",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                            color = statusTint
                        )
                    }
                }
            }

            if (todayRecord != null) {
                Text(
                    text = "Submitted to Principal (${formatShortTimestamp(todayRecord.updatedAtMillis)})" +
                        if (todayRecord.note.isNotBlank()) " · \"${todayRecord.note}\"" else "",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeacherAttendanceStatus.entries.forEach { st ->
                    val isSel = selectedStatus == st
                    val chipColor = teacherStatusColor(st)
                    Surface(
                        onClick = { selectedStatus = st },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) chipColor else palette.inputBg,
                        border = BorderStroke(
                            1.dp,
                            if (isSel) chipColor else palette.glassBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("teacher_att_chip_${st.shortLabel.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = st.wireValue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isSel) Color.White else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                placeholder = { Text("Optional note for Principal (e.g., Campus 8:15 AM)...", color = palette.textMuted) },
                singleLine = true,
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
                    .testTag("teacher_self_att_note_input")
            )

            LiquidButton(
                onClick = { onSubmitTeacherAttendance(selectedStatus, noteInput) },
                isAccent = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_teacher_attendance_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Send,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (todayRecord == null) {
                        "Submit Attendance to Principal"
                    } else {
                        "Update My Attendance (${selectedStatus.wireValue})"
                    },
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
