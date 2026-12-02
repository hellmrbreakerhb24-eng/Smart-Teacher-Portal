package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.UserRole
import com.example.model.formatShortTimestamp
import com.example.ui.components.LiquidButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidToggle
import com.example.ui.theme.AmberSolid
import com.example.ui.theme.EmeraldSolid
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.RoseSolid
import com.example.util.ShareSheetHelper

@Composable
fun NoticesScreen(
    notices: List<NoticeItem>,
    activeRole: UserRole,
    currentUserId: String,
    onCreateNotice: (title: String, body: String, category: NoticeCategory, pinned: Boolean) -> Unit,
    onTogglePin: (noticeId: String, pinned: Boolean) -> Unit,
    onDeleteNotice: (noticeId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val canIssue = activeRole == UserRole.PRINCIPAL || activeRole == UserRole.TEACHER

    var isComposerOpen by rememberSaveable { mutableStateOf(false) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var bodyInput by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(NoticeCategory.GENERAL) }
    var pinnedInput by rememberSaveable { mutableStateOf(false) }
    var activeFilter by rememberSaveable { mutableStateOf<NoticeCategory?>(null) }

    val filteredNotices = remember(notices, activeFilter) {
        if (activeFilter == null) notices else notices.filter { it.category == activeFilter }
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
                        text = "Notice Board 📢",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (canIssue) {
                            "Visible live to Principal, Teachers & Students"
                        } else {
                            "Official updates from Principal & Teachers"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary
                    )
                }

                if (canIssue) {
                    LiquidButton(
                        onClick = { isComposerOpen = !isComposerOpen },
                        isAccent = !isComposerOpen,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("toggle_notice_composer_button")
                    ) {
                        Icon(
                            imageVector = if (isComposerOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                            contentDescription = if (isComposerOpen) "Close Composer" else "Issue Notice",
                            tint = if (isComposerOpen) palette.textPrimary else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isComposerOpen) "Cancel" else "Issue",
                            fontWeight = FontWeight.Black,
                            color = if (isComposerOpen) palette.textPrimary else Color.White
                        )
                    }
                }
            }
        }

        if (canIssue) {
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
                                text = "New Notice (${activeRole.emoji} ${activeRole.label})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = palette.textPrimary
                            )

                            val tfColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.inputBg,
                                unfocusedContainerColor = palette.inputBg,
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.inputBorder,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            )

                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                placeholder = { Text("Notice Headline (e.g., Unit Test Schedule)", color = palette.textMuted) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notice_title_input")
                            )

                            OutlinedTextField(
                                value = bodyInput,
                                onValueChange = { bodyInput = it },
                                placeholder = { Text("Write clear details for teachers & students...", color = palette.textMuted) },
                                minLines = 3,
                                maxLines = 6,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                shape = RoundedCornerShape(16.dp),
                                colors = tfColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notice_body_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NoticeCategory.entries.forEach { cat ->
                                    val selected = selectedCategory == cat
                                    Surface(
                                        onClick = { selectedCategory = cat },
                                        shape = CircleShape,
                                        color = if (selected) palette.accent else palette.inputBg,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accent else palette.glassBorder
                                        ),
                                        modifier = Modifier.testTag("notice_cat_${cat.wireValue}")
                                    ) {
                                        Text(
                                            text = "${cat.emoji} ${cat.wireValue}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Black,
                                            color = if (selected) Color.White else palette.textSecondary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Pin Notice to Top 📌",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Highlight at top for all 3 ends",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                LiquidToggle(
                                    checked = pinnedInput,
                                    onCheckedChange = { pinnedInput = it },
                                    contentDescriptionText = "Pin Notice to Top",
                                    modifier = Modifier.testTag("notice_pin_toggle")
                                )
                            }

                            LiquidButton(
                                onClick = {
                                    if (titleInput.isNotBlank() && bodyInput.isNotBlank()) {
                                        onCreateNotice(titleInput, bodyInput, selectedCategory, pinnedInput)
                                        titleInput = ""
                                        bodyInput = ""
                                        selectedCategory = NoticeCategory.GENERAL
                                        pinnedInput = false
                                        isComposerOpen = false
                                    }
                                },
                                enabled = titleInput.isNotBlank() && bodyInput.isNotBlank(),
                                isAccent = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("publish_notice_button")
                            ) {
                                Text(
                                    text = "Publish Notice 🚀",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill(
                    label = "All (${notices.size})",
                    selected = activeFilter == null,
                    onClick = { activeFilter = null }
                )
                NoticeCategory.entries.forEach { cat ->
                    val count = notices.count { it.category == cat }
                    FilterPill(
                        label = "${cat.emoji} ${cat.wireValue} ($count)",
                        selected = activeFilter == cat,
                        onClick = { activeFilter = if (activeFilter == cat) null else cat }
                    )
                }
            }
        }

        if (filteredNotices.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.accentLight,
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "No notices published yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (canIssue) {
                                "Tap 'Issue' above to broadcast an announcement to everyone."
                            } else {
                                "Announcements from Principal and Teachers will appear here live."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredNotices, key = { it.id }) { notice ->
                val catColor = when (notice.category) {
                    NoticeCategory.URGENT -> RoseSolid
                    NoticeCategory.EXAM -> AmberSolid
                    NoticeCategory.HOLIDAY -> EmeraldSolid
                    NoticeCategory.GENERAL -> palette.accent
                }
                val canManage = activeRole == UserRole.PRINCIPAL ||
                    (activeRole == UserRole.TEACHER && notice.authorUid == currentUserId)

                LiquidGlassCard(
                    borderColor = if (notice.pinned) catColor.copy(alpha = 0.55f) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notice_card_${notice.id}")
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = catColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, catColor.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "${notice.category.emoji} ${notice.category.wireValue.uppercase()}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.8.sp,
                                        color = catColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                if (notice.pinned) {
                                    Surface(
                                        shape = CircleShape,
                                        color = AmberSolid.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "📌 PINNED",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = AmberSolid,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { ShareSheetHelper.shareNotice(context, notice) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share Notice",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (canManage) {
                                    IconButton(
                                        onClick = { onTogglePin(notice.id, !notice.pinned) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = if (notice.pinned) "Unpin Notice" else "Pin Notice",
                                            tint = if (notice.pinned) AmberSolid else palette.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNotice(notice.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("delete_notice_${notice.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete Notice",
                                            tint = RoseSolid,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = notice.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = palette.textPrimary
                        )

                        Text(
                            text = notice.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            lineHeight = 20.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.inputBg,
                                border = BorderStroke(1.dp, palette.glassBorder)
                            ) {
                                Text(
                                    text = "${notice.authorRole.emoji} ${notice.authorName} · ${notice.authorRole.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = formatShortTimestamp(notice.createdAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Surface(
        shape = CircleShape,
        color = if (selected) palette.accent else palette.glassBg,
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.glassBorder),
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = if (selected) Color.White else palette.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
