package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.UserRole
import com.example.model.formatIsoDateLong
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldDarkBg
import com.example.ui.theme.EmeraldLightBg
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseDark
import com.example.ui.theme.RoseDarkBg
import com.example.ui.theme.RoseLightBg
import com.example.ui.theme.RoseSolid
import com.example.util.ShareSheetHelper

@Composable
fun MarkAttendanceScreen(
    classRoom: ClassRoom,
    activeRole: UserRole,
    selectedDate: String,
    onBack: () -> Unit,
    onMarkStudent: (studentId: String, status: AttendanceStatus) -> Unit,
    onMarkAll: (status: AttendanceStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val canEdit = activeRole == UserRole.PRINCIPAL || activeRole == UserRole.TEACHER
    val dailyData = classRoom.attendance[selectedDate].orEmpty()
    val displayDate = formatIsoDateLong(selectedDate)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                    modifier = Modifier.testTag("mark_attendance_back")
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

                if (classRoom.students.isNotEmpty()) {
                    Surface(
                        onClick = { ShareSheetHelper.shareDailyAttendance(context, classRoom, selectedDate) },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.accentLight,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("share_daily_attendance_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Daily Attendance",
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Share Sheet",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (canEdit) "Mark Attendance ✍️" else "Daily Attendance 📅",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (canEdit) "$displayDate 📅" else "$displayDate · View Only",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = palette.accent
                )
            }
        }

        if (canEdit && classRoom.students.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onMarkAll(AttendanceStatus.PRESENT) },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (palette.isDark) EmeraldDarkBg else EmeraldLightBg,
                            contentColor = if (palette.isDark) EmeraldSolid else EmeraldDark
                        ),
                        border = BorderStroke(1.dp, EmeraldSolid.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_all_present_button")
                    ) {
                        Text("All Present 🙋‍♂️", fontWeight = FontWeight.Black)
                    }

                    Button(
                        onClick = { onMarkAll(AttendanceStatus.ABSENT) },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (palette.isDark) RoseDarkBg else RoseLightBg,
                            contentColor = if (palette.isDark) Color(0xFFFDA4AF) else RoseDark
                        ),
                        border = BorderStroke(1.dp, RoseSolid.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mark_all_absent_button")
                    ) {
                        Text("All Absent 🙅‍♂️", fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        items(classRoom.students, key = { it.id }) { student ->
            val currentStatus = AttendanceStatus.fromWire(dailyData[student.id])
            GlassCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accentLight,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = student.rollNo,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.inputBg,
                        border = BorderStroke(1.dp, palette.glassBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AttendanceTogglePill(
                                label = "P",
                                selected = currentStatus == AttendanceStatus.PRESENT,
                                activeColor = EmeraldSolid,
                                enabled = canEdit,
                                onClick = { onMarkStudent(student.id, AttendanceStatus.PRESENT) },
                                modifier = Modifier.testTag("att_p_${student.id}")
                            )
                            AttendanceTogglePill(
                                label = "A",
                                selected = currentStatus == AttendanceStatus.ABSENT,
                                activeColor = RoseSolid,
                                enabled = canEdit,
                                onClick = { onMarkStudent(student.id, AttendanceStatus.ABSENT) },
                                modifier = Modifier.testTag("att_a_${student.id}")
                            )
                            AttendanceTogglePill(
                                label = "L",
                                selected = currentStatus == AttendanceStatus.LATE,
                                activeColor = AmberSolid,
                                enabled = canEdit,
                                onClick = { onMarkStudent(student.id, AttendanceStatus.LATE) },
                                modifier = Modifier.testTag("att_l_${student.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceTogglePill(
    label: String,
    selected: Boolean,
    activeColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = shape,
        color = if (selected) activeColor else palette.glassBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) activeColor else palette.glassBorder
        ),
        shadowElevation = if (selected) 4.dp else 1.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                color = if (selected) Color.White else palette.textSecondary
            )
        }
    }
}
