package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ClassRoom
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.NoticeItem
import com.example.model.UserRole
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.PurpleGradientEnd
import com.example.ui.theme.RoseSolid

@Composable
fun ClassesScreen(
    classes: List<ClassRoom>,
    notices: List<NoticeItem>,
    complaints: List<ComplaintItem>,
    activeClassId: String?,
    activeRole: UserRole,
    displayName: String,
    isCloudMode: Boolean,
    userEmail: String?,
    onSelectClass: (String) -> Unit,
    onCreateClassClick: () -> Unit,
    onRenameClassClick: (String) -> Unit,
    onDeleteClassClick: (String) -> Unit,
    onOpenNotices: () -> Unit,
    onOpenComplaints: () -> Unit,
    onOpenRoleSwitcher: () -> Unit,
    onSwitchToCloudAuth: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val canManageClasses = activeRole == UserRole.PRINCIPAL || activeRole == UserRole.TEACHER

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 128.dp),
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
                            contentDescription = "Classes",
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when (activeRole) {
                        UserRole.PRINCIPAL -> "Principal Oversight 🏛️"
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
                        UserRole.PRINCIPAL -> "Welcome, $displayName · Classes, Notices & Complaints"
                        UserRole.TEACHER -> "Welcome, $displayName · Rosters, Marks, Attendance & Notices"
                        UserRole.STUDENT -> "Welcome, $displayName · View Results, Notices & Contact Principal"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textSecondary
                )
            }
        }

        // Quick School Summary Strip across all 3 ends
        item {
            val totalStudents = classes.sumOf { it.students.size }
            val pendingComplaints = complaints.count { it.status == ComplaintStatus.PENDING }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    value = if (activeRole == UserRole.PRINCIPAL) pendingComplaints.toString() else totalStudents.toString(),
                    label = if (activeRole == UserRole.PRINCIPAL) "Pending Desk" else "Students",
                    tint = if (activeRole == UserRole.PRINCIPAL && pendingComplaints > 0) RoseSolid else AmberSolid,
                    onClick = if (activeRole == UserRole.PRINCIPAL) onOpenComplaints else ({}),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        items(classes, key = { it.id }) { cls ->
            val isActive = cls.id == activeClassId
            LiquidGlassCard(
                cornerRadius = 26.dp,
                borderColor = if (isActive) palette.accent.copy(alpha = 0.6f) else palette.glassBorder,
                onClick = { onSelectClass(cls.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("class_card_${cls.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isActive) {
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
                            .padding(horizontal = 18.dp, vertical = 18.dp),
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
                                if (isActive) {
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
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${cls.students.size} Students 🧑‍🎓" + if (!canManageClasses) " · Tap to view" else "",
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
                                text = "${activeRole.emoji} ${activeRole.badgeTitle} · ${if (isCloudMode) "Online Sync" else "Offline Account"}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = userEmail ?: "Local session",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenRoleSwitcher,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("switch_role_button")
                        ) {
                            Text("Switch End", fontWeight = FontWeight.Bold, color = palette.accent)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!isCloudMode) {
                            Button(
                                onClick = onSwitchToCloudAuth,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("switch_cloud_button")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = "Online Sync", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Go Online", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.divider),
                            modifier = Modifier
                                .weight(1f)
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
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = tint
            )
            Text(
                text = label.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                color = palette.textMuted
            )
        }
    }
}
