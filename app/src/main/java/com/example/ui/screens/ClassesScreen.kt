package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccessGrant
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.NoticeItem
import com.example.model.TeacherAttendanceRecord
import com.example.model.TeacherAttendanceStatus
import com.example.model.UserRole
import com.example.model.formatShortTimestamp
import com.example.model.getClassOverviewStats
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import com.example.model.todayIsoDate
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.PurpleGradientEnd
import com.example.ui.theme.RoseSolid

@Composable
fun ClassesScreen(
    classes: List<ClassRoom>,
    teacherAttendance: List<TeacherAttendanceRecord>,
    accessGrants: List<AccessGrant>,
    notices: List<NoticeItem>,
    complaints: List<ComplaintItem>,
    activeClassId: String?,
    activeRole: UserRole,
    currentUserId: String,
    displayName: String,
    assignedCode: String,
    userEmail: String?,
    onSelectClass: (String) -> Unit,
    onCreateClassClick: () -> Unit,
    onRenameClassClick: (String) -> Unit,
    onDeleteClassClick: (String) -> Unit,
    onSubmitTeacherAttendance: (TeacherAttendanceStatus, String) -> Unit,
    onOpenNotices: () -> Unit,
    onOpenComplaints: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val canManageClasses = activeRole == UserRole.TEACHER
    val isPrincipal = activeRole == UserRole.PRINCIPAL
    val todayIso = remember { todayIsoDate() }

    val teacherGrants = remember(accessGrants) {
        accessGrants.filter { it.role == UserRole.TEACHER }
    }
    val todayTeacherAttMap = remember(teacherAttendance, todayIso) {
        teacherAttendance.filter { it.isoDate == todayIso }.associateBy { it.teacherEmail.lowercase() }
    }
    val myTodayAttendance = remember(teacherAttendance, todayIso, currentUserId) {
        teacherAttendance.firstOrNull { it.isoDate == todayIso && it.teacherUid == currentUserId }
    }

    var expandedPrincipalClassId by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.glassBg,
                    border = BorderStroke(1.dp, palette.glassBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = "Overview",
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when (activeRole) {
                        UserRole.PRINCIPAL -> "Principal Overview 🏛️"
                        UserRole.TEACHER -> "My Classes 👩‍🏫"
                        UserRole.STUDENT -> "Student Portal 🎓"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (activeRole) {
                        UserRole.PRINCIPAL -> "All Class Teachers, Classes & Live Teacher Attendance"
                        UserRole.TEACHER -> "Welcome, $displayName · Self-Attendance, Classes & Rosters"
                        UserRole.STUDENT -> "Welcome, $displayName · Results, Notices & Principal Desk"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary
                )
            }
        }

        // School Summary Strip
        item {
            val totalStudents = classes.sumOf { it.students.size }
            val pendingComplaints = complaints.count { it.status == ComplaintStatus.PENDING }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isPrincipal) {
                    val activeTeacherCount = teacherGrants.count { !it.revoked }
                    OverviewMetricTile(
                        value = activeTeacherCount.toString(),
                        label = "Teachers",
                        tint = palette.accent,
                        onClick = onOpenAdmin,
                        modifier = Modifier.weight(1f)
                    )
                    OverviewMetricTile(
                        value = classes.size.toString(),
                        label = "Classes",
                        tint = EmeraldSolid,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                    OverviewMetricTile(
                        value = totalStudents.toString(),
                        label = "Students",
                        tint = AmberSolid,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                    OverviewMetricTile(
                        value = pendingComplaints.toString(),
                        label = "Inbox",
                        tint = if (pendingComplaints > 0) RoseSolid else palette.textSecondary,
                        onClick = onOpenComplaints,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    OverviewMetricTile(
                        value = classes.size.toString(),
                        label = "Classes",
                        tint = palette.accent,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                    OverviewMetricTile(
                        value = notices.size.toString(),
                        label = "Notices",
                        tint = EmeraldSolid,
                        onClick = onOpenNotices,
                        modifier = Modifier.weight(1f)
                    )
                    OverviewMetricTile(
                        value = totalStudents.toString(),
                        label = "Students",
                        tint = AmberSolid,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Teacher Self-Attendance Card (Teachers only -> sends directly to Principal)
        if (activeRole == UserRole.TEACHER) {
            item {
                TeacherSelfAttendanceCard(
                    todayRecord = myTodayAttendance,
                    onSubmitTeacherAttendance = onSubmitTeacherAttendance
                )
            }
        }

        // Principal Live Teacher Attendance Panel + Manage IDs shortcut
        if (isPrincipal) {
            item {
                LiquidButton(
                    onClick = onOpenAdmin,
                    isAccent = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_principal_admin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Principal Control · Add Teachers & Revoke IDs",
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Text(
                    text = "TEACHER ATTENDANCE TODAY ($todayIso)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    color = palette.textMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            item {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val activeTeachers = teacherGrants.filter { !it.revoked }
                        if (activeTeachers.isEmpty() && teacherAttendance.isEmpty()) {
                            Text(
                                text = "No active teachers registered yet. Add a teacher in IDs to receive their daily attendance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        } else {
                            activeTeachers.forEachIndexed { idx, tGrant ->
                                val record = todayTeacherAttMap[tGrant.email.lowercase()]
                                val statusColor = teacherStatusColor(record?.status)
                                val tClassCount = classes.count {
                                    it.teacherEmail.equals(tGrant.email, ignoreCase = true) ||
                                        (tGrant.boundUid.isNotBlank() && it.teacherUid == tGrant.boundUid)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp)
                                    ) {
                                        Text(
                                            text = "👩‍🏫 ${tGrant.displayName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Black,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tGrant.email} · $tClassCount class(es) · ID ${tGrant.code}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (record != null && record.note.isNotBlank()) {
                                            Text(
                                                text = "Note: \"${record.note}\"",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Surface(
                                            shape = CircleShape,
                                            color = statusColor.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = record?.status?.wireValue?.uppercase() ?: "PENDING",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (record != null) {
                                            Text(
                                                text = formatShortTimestamp(record.updatedAtMillis),
                                                fontSize = 9.sp,
                                                color = palette.textMuted,
                                                modifier = Modifier.padding(top = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (idx < activeTeachers.lastIndex) {
                                    HorizontalDivider(color = palette.divider, thickness = 1.dp)
                                }
                            }
                        }

                        val pastLogs = teacherAttendance.filter { it.isoDate != todayIso }.take(5)
                        if (pastLogs.isNotEmpty()) {
                            HorizontalDivider(color = palette.divider, thickness = 1.dp)
                            Text(
                                text = "RECENT TEACHER LOGS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = palette.textMuted
                            )
                            pastLogs.forEach { rec ->
                                val c = teacherStatusColor(rec.status)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${rec.isoDate} · ${rec.teacherName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rec.status.wireValue,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = c
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "ALL CLASS TEACHERS & CLASSES (${classes.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    color = palette.textMuted,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )
            }
        }

        if (classes.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isPrincipal) "No Classes Created by Teachers Yet" else "No Classes Yet 🌱",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (isPrincipal) {
                                "Once your Class Teachers add classes and mark rosters, all class and student stats appear here live."
                            } else if (canManageClasses) {
                                "Tap 'NEW CLASS ✨' below to create your first class."
                            } else {
                                "Waiting for your Class Teacher to publish a class."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                }
            }
        }

        items(classes, key = { it.id }) { cls ->
            val isActive = cls.id == activeClassId
            val isExpanded = isPrincipal && expandedPrincipalClassId == cls.id
            val stats = remember(cls, todayIso) { getClassOverviewStats(cls, todayIso) }
            val matchedTeacherGrant = remember(cls, teacherGrants) {
                teacherGrants.firstOrNull {
                    it.email.equals(cls.teacherEmail, ignoreCase = true) ||
                        (cls.teacherUid.isNotBlank() && it.boundUid == cls.teacherUid)
                }
            }
            val resolvedTeacherName = cls.teacherName.ifBlank {
                matchedTeacherGrant?.displayName ?: "Class Teacher"
            }
            val resolvedTeacherEmail = cls.teacherEmail.ifBlank {
                matchedTeacherGrant?.email.orEmpty()
            }

            LiquidGlassCard(
                cornerRadius = 26.dp,
                borderColor = if (isActive || isExpanded) palette.accent.copy(alpha = 0.6f) else palette.glassBorder,
                onClick = {
                    if (isPrincipal) {
                        expandedPrincipalClassId = if (isExpanded) null else cls.id
                    } else {
                        onSelectClass(cls.id)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("class_card_${cls.id}")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isActive && !isPrincipal) {
                            Box(
                                modifier = Modifier
                                    .width(7.dp)
                                    .fillMaxHeight()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(palette.accent, PurpleGradientEnd)
                                        )
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = cls.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isActive && !isPrincipal) {
                                        Surface(shape = CircleShape, color = palette.accentLight) {
                                            Text(
                                                text = "ACTIVE 🟢",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                letterSpacing = 0.8.sp,
                                                color = palette.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (resolvedTeacherEmail.isNotBlank() || cls.teacherName.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (resolvedTeacherEmail.isNotBlank()) {
                                                "$resolvedTeacherName ($resolvedTeacherEmail)"
                                            } else {
                                                resolvedTeacherName
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isPrincipal) {
                                        "${stats.studentCount} Students · Avg ${stats.averageExamPercent}% · Att ${stats.averageAttendancePercent}% · Today ${stats.todayMarkedCount}/${stats.studentCount}"
                                    } else {
                                        "${cls.students.size} Students 🧑‍🎓" + if (!canManageClasses) " · Tap to view" else ""
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textMuted
                                )
                            }

                            if (canManageClasses) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.inputBg,
                                        border = BorderStroke(1.dp, palette.glassBorder)
                                    ) {
                                        IconButton(
                                            onClick = { onRenameClassClick(cls.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("rename_class_${cls.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename ${cls.name}",
                                                tint = palette.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.inputBg,
                                        border = BorderStroke(1.dp, palette.glassBorder)
                                    ) {
                                        IconButton(
                                            onClick = { onDeleteClassClick(cls.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("delete_class_${cls.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Delete ${cls.name}",
                                                tint = RoseSolid,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else if (isPrincipal) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse class summary" else "Inspect class data",
                                    tint = palette.accent
                                )
                            }
                        }
                    }

                    // Principal Read-Only Class Data Inspection Drawer
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(color = palette.divider, thickness = 1.dp)
                            Text(
                                text = "READ-ONLY CLASS DATA · ${cls.students.size} STUDENTS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = palette.accent
                            )
                            if (cls.students.isEmpty()) {
                                Text(
                                    text = "No students enrolled in this class yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            } else {
                                val todayDayMap = cls.attendance[todayIso].orEmpty()
                                cls.students.forEach { st ->
                                    val stAvg = getStudentAverage(st)
                                    val stAtt = getStudentAttendanceStats(st.id, cls.attendance)
                                    val todaySt = AttendanceStatus.fromWire(todayDayMap[st.id])
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.inputBg,
                                        border = BorderStroke(1.dp, palette.glassBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = "Roll ${st.rollNo} · ${st.name}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Black,
                                                    color = palette.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${st.marks.size} exams (Avg $stAvg%) · Attendance ${stAtt.percentage}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textMuted
                                                )
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = when (todaySt) {
                                                    AttendanceStatus.PRESENT -> EmeraldSolid.copy(alpha = 0.16f)
                                                    AttendanceStatus.ABSENT -> RoseSolid.copy(alpha = 0.16f)
                                                    AttendanceStatus.LATE -> AmberSolid.copy(alpha = 0.16f)
                                                    null -> palette.glassBg
                                                }
                                            ) {
                                                Text(
                                                    text = todaySt?.wireValue ?: "Unmarked",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = when (todaySt) {
                                                        AttendanceStatus.PRESENT -> EmeraldSolid
                                                        AttendanceStatus.ABSENT -> RoseSolid
                                                        AttendanceStatus.LATE -> AmberSolid
                                                        null -> palette.textMuted
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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

        if (canManageClasses) {
            item {
                LiquidButton(
                    onClick = onCreateClassClick,
                    isAccent = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_class_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "NEW CLASS ✨",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                        color = Color.White
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = "${activeRole.emoji} ${activeRole.badgeTitle} · Verified Gmail",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = userEmail.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.accentLight,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "ID $assignedCode",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sign Out", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMetricTile(
    value: String,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    LiquidGlassCard(
        cornerRadius = 20.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = tint
            )
            Text(
                text = label.uppercase(),
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.7.sp,
                color = palette.textMuted,
                maxLines = 1
            )
        }
    }
}
