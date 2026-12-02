package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ComplaintCategory
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.UserRole
import com.example.model.formatShortTimestamp
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSlider
import com.example.ui.components.LiquidToggle
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.BlueSolid
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import kotlin.math.roundToInt

private enum class ComplaintInboxFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    IN_REVIEW("In Review"),
    RESOLVED("Resolved"),
    TEACHERS("Teachers"),
    STUDENTS("Students")
}

@Composable
fun ComplaintsScreen(
    complaints: List<ComplaintItem>,
    activeRole: UserRole,
    currentUserId: String,
    onSubmitComplaint: (ComplaintCategory, String, String, Int, Boolean) -> Unit,
    onUpdateComplaintReply: (complaintId: String, status: ComplaintStatus, reply: String) -> Unit,
    onDeleteComplaint: (complaintId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val isPrincipal = activeRole == UserRole.PRINCIPAL

    var isComposerOpen by rememberSaveable { mutableStateOf(!isPrincipal) }
    var selectedCategory by rememberSaveable { mutableStateOf(ComplaintCategory.ACADEMIC) }
    var subjectInput by rememberSaveable { mutableStateOf("") }
    var descInput by rememberSaveable { mutableStateOf("") }
    var urgencySlider by rememberSaveable { mutableFloatStateOf(3f) }
    var anonymousInput by rememberSaveable { mutableStateOf(false) }

    var inboxFilter by rememberSaveable { mutableStateOf(ComplaintInboxFilter.ALL) }

    val visibleComplaints = remember(complaints, activeRole, currentUserId, inboxFilter) {
        if (isPrincipal) {
            when (inboxFilter) {
                ComplaintInboxFilter.ALL -> complaints
                ComplaintInboxFilter.PENDING -> complaints.filter { it.status == ComplaintStatus.PENDING }
                ComplaintInboxFilter.IN_REVIEW -> complaints.filter { it.status == ComplaintStatus.IN_REVIEW }
                ComplaintInboxFilter.RESOLVED -> complaints.filter { it.status == ComplaintStatus.RESOLVED }
                ComplaintInboxFilter.TEACHERS -> complaints.filter { it.senderRole == UserRole.TEACHER }
                ComplaintInboxFilter.STUDENTS -> complaints.filter { it.senderRole == UserRole.STUDENT }
            }
        } else {
            complaints.filter { it.senderUid == currentUserId }
        }
    }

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = if (isPrincipal) "Principal Inbox 🏛️" else "Principal Desk 📮",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isPrincipal) {
                            "Direct complaints & escalations from Teachers and Students"
                        } else {
                            "Send feedback or complaints directly to the Principal"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                }

                if (!isPrincipal) {
                    LiquidButton(
                        onClick = { isComposerOpen = !isComposerOpen },
                        isAccent = !isComposerOpen,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("toggle_complaint_composer")
                    ) {
                        Icon(
                            imageVector = if (isComposerOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                            contentDescription = if (isComposerOpen) "Close Form" else "New Complaint",
                            tint = if (isComposerOpen) palette.textPrimary else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isComposerOpen) "Hide" else "New",
                            fontWeight = FontWeight.Black,
                            color = if (isComposerOpen) palette.textPrimary else Color.White
                        )
                    }
                }
            }
        }

        if (isPrincipal) {
            item {
                val pendingCount = complaints.count { it.status == ComplaintStatus.PENDING }
                val reviewCount = complaints.count { it.status == ComplaintStatus.IN_REVIEW }
                val resolvedCount = complaints.count { it.status == ComplaintStatus.RESOLVED }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatPill("Pending", pendingCount, RoseSolid, Modifier.weight(1f))
                    SummaryStatPill("In Review", reviewCount, AmberSolid, Modifier.weight(1f))
                    SummaryStatPill("Resolved", resolvedCount, EmeraldSolid, Modifier.weight(1f))
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComplaintInboxFilter.entries.forEach { f ->
                        FilterPill(
                            label = f.label,
                            selected = inboxFilter == f,
                            onClick = { inboxFilter = f }
                        )
                    }
                }
            }
        } else {
            item {
                AnimatedVisibility(
                    visible = isComposerOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    LiquidGlassCard(
                        borderColor = palette.accent.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Direct Message to Principal (${activeRole.emoji} ${activeRole.label})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = palette.textPrimary
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ComplaintCategory.entries.forEach { cat ->
                                    val selected = selectedCategory == cat
                                    Surface(
                                        onClick = { selectedCategory = cat },
                                        shape = CircleShape,
                                        color = if (selected) palette.accent else palette.inputBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accent else palette.glassBorder
                                        )
                                    ) {
                                        Text(
                                            text = "${cat.emoji} ${cat.wireValue}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = if (selected) Color.White else palette.textSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            val tfColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.inputBg,
                                unfocusedContainerColor = palette.inputBg,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.inputBorder,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            )

                            OutlinedTextField(
                                value = subjectInput,
                                onValueChange = { subjectInput = it },
                                placeholder = { Text("Subject (e.g., Lab Equipment Issue)", color = palette.textMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("complaint_subject_input")
                            )

                            OutlinedTextField(
                                value = descInput,
                                onValueChange = { descInput = it },
                                placeholder = { Text("Describe the issue clearly for the Principal...", color = palette.textMuted) },
                                minLines = 3,
                                maxLines = 6,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("complaint_desc_input")
                            )

                            val urgencyInt = urgencySlider.roundToInt().coerceIn(1, 5)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Urgency Level",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = urgencyColor(urgencyInt).copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Level $urgencyInt / 5",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = urgencyColor(urgencyInt),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                LiquidSlider(
                                    value = urgencySlider,
                                    onValueChange = { urgencySlider = it },
                                    valueRange = 1f..5f,
                                    steps = 3,
                                    modifier = Modifier.testTag("complaint_urgency_slider")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Submit Anonymously 🔒",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Hide your name from the Principal's Inbox",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                LiquidToggle(
                                    checked = anonymousInput,
                                    onCheckedChange = { anonymousInput = it },
                                    contentDescriptionText = "Submit Anonymously",
                                    modifier = Modifier.testTag("complaint_anonymous_toggle")
                                )
                            }

                            LiquidButton(
                                onClick = {
                                    if (subjectInput.isNotBlank() && descInput.isNotBlank()) {
                                        onSubmitComplaint(
                                            selectedCategory,
                                            subjectInput,
                                            descInput,
                                            urgencySlider.roundToInt().coerceIn(1, 5),
                                            anonymousInput
                                        )
                                        subjectInput = ""
                                        descInput = ""
                                        urgencySlider = 3f
                                        anonymousInput = false
                                    }
                                },
                                enabled = subjectInput.isNotBlank() && descInput.isNotBlank(),
                                isAccent = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("submit_complaint_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Send,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Send to Principal 📨",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (visibleComplaints.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accentLight,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Feedback,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (isPrincipal) "Inbox is clear" else "No complaints submitted yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isPrincipal) {
                                "Teacher and Student complaints appear here in real time."
                            } else {
                                "Use the form above to escalate an issue directly to the Principal."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            items(visibleComplaints, key = { it.id }) { complaint ->
                ComplaintCard(
                    complaint = complaint,
                    isPrincipal = isPrincipal,
                    onUpdateReply = { status, reply -> onUpdateComplaintReply(complaint.id, status, reply) },
                    onDelete = { onDeleteComplaint(complaint.id) }
                )
            }
        }
    }
}

@Composable
private fun ComplaintCard(
    complaint: ComplaintItem,
    isPrincipal: Boolean,
    onUpdateReply: (ComplaintStatus, String) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var expandedReply by rememberSaveable(complaint.id) { mutableStateOf(false) }
    var draftStatus by remember(complaint.id, complaint.status) { mutableStateOf(complaint.status) }
    var draftReply by remember(complaint.id, complaint.principalReply) { mutableStateOf(complaint.principalReply) }

    val statusColor = when (complaint.status) {
        ComplaintStatus.PENDING -> RoseSolid
        ComplaintStatus.IN_REVIEW -> AmberSolid
        ComplaintStatus.RESOLVED -> EmeraldSolid
    }
    val urgColor = urgencyColor(complaint.urgency)

    LiquidGlassCard(
        borderColor = statusColor.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("complaint_card_${complaint.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${complaint.status.emoji} ${complaint.status.wireValue.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = urgColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Urgency ${complaint.urgency}/5",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = urgColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_complaint_${complaint.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete Complaint",
                        tint = RoseSolid,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = "${complaint.category.emoji} ${complaint.category.wireValue} · ${complaint.subject}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = palette.textPrimary
            )

            Text(
                text = complaint.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                lineHeight = 20.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val senderLabel = if (complaint.anonymous) {
                    "🔒 Anonymous (${complaint.senderRole.label})"
                } else {
                    "${complaint.senderRole.emoji} ${complaint.senderName} · ${complaint.senderRole.label}"
                }
                Text(
                    text = senderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = formatShortTimestamp(complaint.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }

            if (complaint.principalReply.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldSolid.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EmeraldSolid.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "🏛️ PRINCIPAL RESPONSE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            color = EmeraldSolid
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = complaint.principalReply,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            if (isPrincipal) {
                LiquidButton(
                    onClick = { expandedReply = !expandedReply },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_reply_${complaint.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (expandedReply) "Close Response" else "Respond & Update Status",
                        fontWeight = FontWeight.Black,
                        color = palette.accent
                    )
                }

                AnimatedVisibility(visible = expandedReply) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ComplaintStatus.entries.forEach { st ->
                                val selected = draftStatus == st
                                Surface(
                                    onClick = { draftStatus = st },
                                    shape = CircleShape,
                                    color = if (selected) palette.accent else palette.inputBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) palette.accent else palette.glassBorder
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${st.emoji} ${st.wireValue}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (selected) Color.White else palette.textSecondary,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draftReply,
                            onValueChange = { draftReply = it },
                            placeholder = { Text("Write official reply from Principal...", color = palette.textMuted) },
                            minLines = 2,
                            maxLines = 4,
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
                                .testTag("principal_reply_input_${complaint.id}")
                        )

                        LiquidButton(
                            onClick = {
                                onUpdateReply(draftStatus, draftReply)
                                expandedReply = false
                            },
                            isAccent = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("principal_save_reply_${complaint.id}")
                        ) {
                            Text(
                                text = "Save Response ✅",
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    LiquidGlassCard(
        cornerRadius = 20.dp,
        borderColor = color.copy(alpha = 0.35f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = color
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

private fun urgencyColor(urgency: Int): Color = when {
    urgency >= 5 -> RoseSolid
    urgency >= 4 -> Color(0xFFF97316)
    urgency >= 3 -> AmberSolid
    urgency == 2 -> BlueSolid
    else -> EmeraldSolid
}
