package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClassRoom
import com.example.model.TeacherAttendanceRecord
import com.example.model.TeacherAttendanceStatus
import com.example.model.UserRole
import com.example.model.daysInMonth
import com.example.model.todayIsoDate
import com.example.ui.components.GlassCard
import com.example.ui.theme.AmberDarkBg
import com.example.ui.theme.AmberLightBg
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldDarkBg
import com.example.ui.theme.EmeraldLightBg
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import java.util.Locale

private val SEASONAL_MONTHS = listOf(
    "January ❄️",
    "February 💝",
    "March 🌷",
    "April 🌧️",
    "May 🌺",
    "June ☀️",
    "July 🎆",
    "August 🌻",
    "September 🍂",
    "October 🎃",
    "November 🦃",
    "December ⛄"
)

@Composable
fun AttendanceCalendarScreen(
    classRoom: ClassRoom,
    activeRole: UserRole,
    currentUserId: String,
    teacherAttendance: List<TeacherAttendanceRecord>,
    currentMonth: Int,
    currentYear: Int,
    onChangeMonth: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onSubmitTeacherAttendance: (TeacherAttendanceStatus, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val canEdit = activeRole == UserRole.TEACHER
    val palette = LocalGlassPalette.current
    val totalDays = daysInMonth(currentYear, currentMonth)
    val todayStr = todayIsoDate()
    val days = (1..totalDays).toList()
    val myTodayTeacherAtt = teacherAttendance.firstOrNull {
        it.isoDate == todayStr && it.teacherUid == currentUserId
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Attendance 🗓️",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (activeRole == UserRole.TEACHER) {
            item {
                TeacherSelfAttendanceCard(
                    todayRecord = myTodayTeacherAtt,
                    onSubmitTeacherAttendance = onSubmitTeacherAttendance
                )
            }
        }

        item {
            GlassCard(
                cornerRadius = 28.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.inputBg
                    ) {
                        IconButton(
                            onClick = { onChangeMonth(-1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous Month",
                                tint = palette.textPrimary
                            )
                        }
                    }

                    Text(
                        text = "${SEASONAL_MONTHS.getOrElse(currentMonth) { "" }} $currentYear",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.inputBg
                    ) {
                        IconButton(
                            onClick = { onChangeMonth(1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Next Month",
                                tint = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (classRoom.students.isEmpty()) {
            item {
                GlassCard(
                    cornerRadius = 24.dp,
                    borderColor = AmberSolid.copy(alpha = 0.5f),
                    containerColor = if (palette.isDark) AmberDarkBg else AmberLightBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = AmberSolid,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (canEdit) "Add students to begin! 🏃‍♂️💨" else "No students enrolled yet.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = if (palette.isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                        )
                    }
                }
            }
        } else {
            item {
                GlassCard(
                    cornerRadius = 30.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    days.forEachIndexed { idx, day ->
                        val dateStr = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            currentYear,
                            currentMonth + 1,
                            day
                        )
                        val dayData = classRoom.attendance[dateStr].orEmpty()
                        val markedCount = dayData.size
                        val isComplete = markedCount >= classRoom.students.size && classRoom.students.isNotEmpty()
                        val isToday = dateStr == todayStr

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isToday) palette.accentLight.copy(alpha = 0.5f) else Color.Transparent)
                                .clickable { onSelectDate(dateStr) }
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                                .testTag("calendar_day_$dateStr"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isToday) palette.accent else palette.inputBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isToday) palette.accent else palette.glassBorder
                                    ),
                                    shadowElevation = if (isToday) 4.dp else 1.dp,
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = day.toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Black,
                                            color = if (isToday) Color.White else palette.textPrimary
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    if (isToday) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = palette.accentLight,
                                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "TODAY 📍",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 1.sp,
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "Day $day",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = palette.textPrimary
                                        )
                                    }
                                    Text(
                                        text = if (markedCount == 0) {
                                            "Not marked yet 😴"
                                        } else {
                                            "$markedCount/${classRoom.students.size} recorded 🎯"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (markedCount == 0) palette.textMuted else palette.accent
                                    )
                                }
                            }

                            if (isComplete) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (palette.isDark) EmeraldDarkBg else EmeraldLightBg,
                                    border = BorderStroke(1.dp, EmeraldSolid.copy(alpha = 0.4f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Complete",
                                            tint = if (palette.isDark) EmeraldSolid else EmeraldDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = if (canEdit) "Mark Attendance" else "View Attendance",
                                    tint = palette.textMuted
                                )
                            }
                        }
                        if (idx < days.lastIndex) {
                            HorizontalDivider(color = palette.divider, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}
