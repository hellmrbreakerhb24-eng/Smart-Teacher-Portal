package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ComplaintStatus
import com.example.model.PortalModal
import com.example.model.PortalTab
import com.example.model.SyncStatus
import com.example.model.UserRole
import com.example.ui.components.GlassMeshBackground
import com.example.ui.components.LiquidBottomTabs
import com.example.ui.components.LiquidTabSpec
import com.example.ui.components.LocalContentBackdrop
import com.example.ui.components.LocalGlassConfig
import com.example.ui.components.LocalMeshBackdrop
import com.example.ui.components.TopStatusBar
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.PortalViewModel
import com.example.ui.viewmodel.UiState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

@Composable
fun PortalShellScreen(
    viewModel: PortalViewModel,
    themeMode: AppThemeMode,
    onThemeCycle: () -> Unit,
    onSwitchToCloudAuth: () -> Unit,
    onSignOut: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val portalState by viewModel.portalState.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activeClassId by viewModel.activeClassId.collectAsStateWithLifecycle()
    val selectedStudentId by viewModel.selectedStudentId.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val currentMonth by viewModel.currentMonth.collectAsStateWithLifecycle()
    val currentYear by viewModel.currentYear.collectAsStateWithLifecycle()
    val isAddingStudent by viewModel.isAddingStudent.collectAsStateWithLifecycle()
    val modalState by viewModel.modalState.collectAsStateWithLifecycle()
    val modalTargetId by viewModel.modalTargetId.collectAsStateWithLifecycle()
    val rejectedMessage by viewModel.rejectedMessage.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val glassConfig by viewModel.glassConfig.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var isNavCollapsed by remember { mutableStateOf(false) }

    val meshBackdrop = rememberLayerBackdrop()
    val contentBackdrop = rememberLayerBackdrop()

    val scrollCollapseConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -12f) isNavCollapsed = true
                else if (available.y > 12f) isNavCollapsed = false
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BackHandler(enabled = activeTab != PortalTab.CLASSES || modalState != null) {
        viewModel.handleBack()
    }

    val snap = (portalState as? UiState.Success)?.data
    val activeRole = snap?.activeRole ?: UserRole.TEACHER
    val pendingComplaintCount = snap?.complaints?.count { it.status == ComplaintStatus.PENDING } ?: 0

    val tabSpecs = remember(activeTab, activeRole, pendingComplaintCount) {
        listOf(
            LiquidTabSpec(
                tab = PortalTab.CLASSES,
                label = "Classes",
                icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                selected = activeTab == PortalTab.CLASSES,
                testTag = "nav_classes"
            ),
            LiquidTabSpec(
                tab = PortalTab.DIRECTORY,
                label = "Roster",
                icon = Icons.Rounded.Groups,
                selected = activeTab == PortalTab.DIRECTORY || activeTab == PortalTab.STUDENT_DETAIL,
                testTag = "nav_directory"
            ),
            LiquidTabSpec(
                tab = PortalTab.ATTENDANCE,
                label = "Attend",
                icon = Icons.Rounded.CalendarMonth,
                selected = activeTab == PortalTab.ATTENDANCE || activeTab == PortalTab.MARK_ATTENDANCE,
                testTag = "nav_attendance"
            ),
            LiquidTabSpec(
                tab = PortalTab.NOTICES,
                label = "Notices",
                icon = Icons.Rounded.Campaign,
                selected = activeTab == PortalTab.NOTICES,
                testTag = "nav_notices"
            ),
            LiquidTabSpec(
                tab = PortalTab.COMPLAINTS,
                label = if (activeRole == UserRole.PRINCIPAL) "Inbox" else "Desk",
                icon = Icons.Rounded.Feedback,
                selected = activeTab == PortalTab.COMPLAINTS,
                testTag = "nav_complaints",
                badgeCount = if (activeRole == UserRole.PRINCIPAL) pendingComplaintCount else 0
            )
        )
    }

    CompositionLocalProvider(
        LocalMeshBackdrop provides meshBackdrop,
        LocalContentBackdrop provides contentBackdrop,
        LocalGlassConfig provides glassConfig
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            // Content Layer captured into contentBackdrop for TopStatusBar & LiquidBottomTabs refraction
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop)
            ) {
                // Mesh Layer captured into meshBackdrop for in-scroll LiquidGlassCard/Button/Slider/Toggle
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(meshBackdrop)
                ) {
                    GlassMeshBackground()
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = palette.glassBg,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            Spacer(Modifier.height(68.dp))
                            tabSpecs.forEach { spec ->
                                NavigationRailItem(
                                    selected = spec.selected,
                                    onClick = { viewModel.changeTab(spec.tab) },
                                    icon = { Icon(spec.icon, contentDescription = spec.label) },
                                    label = { Text(spec.label) },
                                    modifier = Modifier.testTag("rail_${spec.tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier
                            .weight(1f)
                            .nestedScroll(scrollCollapseConnection),
                        containerColor = Color.Transparent,
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.padding(bottom = if (useNavRail) 16.dp else 96.dp)
                            )
                        },
                        topBar = {
                            Spacer(
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .height(60.dp)
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxSize()
                            ) {
                                when (val state = portalState) {
                                    is UiState.Loading -> {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CircularProgressIndicator(color = palette.accent)
                                            Spacer(Modifier.height(14.dp))
                                            Text(
                                                text = if (viewModel.isCloudMode) "Syncing with Cloud Firestore..." else "Loading Local Classes...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }

                                    is UiState.Error -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Sync Interrupted 🛑",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = state.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }

                                    is UiState.Success -> {
                                        val snapshot = state.data
                                        val currentClass = snapshot.classes.firstOrNull { it.id == activeClassId }

                                        when (activeTab) {
                                            PortalTab.CLASSES -> ClassesScreen(
                                                classes = snapshot.classes,
                                                notices = snapshot.notices,
                                                complaints = snapshot.complaints,
                                                activeClassId = activeClassId,
                                                activeRole = snapshot.activeRole,
                                                displayName = snapshot.displayName,
                                                isCloudMode = snapshot.isCloudMode,
                                                userEmail = snapshot.userEmail,
                                                onSelectClass = viewModel::switchClass,
                                                onCreateClassClick = { viewModel.openModal(PortalModal.CREATE_CLASS) },
                                                onRenameClassClick = { clsId -> viewModel.openModal(PortalModal.RENAME_CLASS, clsId) },
                                                onDeleteClassClick = { clsId -> viewModel.openModal(PortalModal.DELETE_CLASS, clsId) },
                                                onOpenNotices = { viewModel.changeTab(PortalTab.NOTICES) },
                                                onOpenComplaints = { viewModel.changeTab(PortalTab.COMPLAINTS) },
                                                onOpenRoleSwitcher = { viewModel.openModal(PortalModal.ROLE_SWITCHER) },
                                                onSwitchToCloudAuth = onSwitchToCloudAuth,
                                                onSignOut = onSignOut
                                            )

                                            PortalTab.DIRECTORY -> {
                                                if (currentClass == null) {
                                                    LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    RosterScreen(
                                                        classRoom = currentClass,
                                                        activeRole = snapshot.activeRole,
                                                        isAddingStudent = isAddingStudent,
                                                        onToggleAddStudent = viewModel::toggleAddStudent,
                                                        onAddStudent = viewModel::addStudent,
                                                        onSelectStudent = viewModel::selectStudent,
                                                        onGoToAttendance = { viewModel.changeTab(PortalTab.ATTENDANCE) }
                                                    )
                                                }
                                            }

                                            PortalTab.STUDENT_DETAIL -> {
                                                val student = currentClass?.students?.firstOrNull { it.id == selectedStudentId }
                                                if (currentClass == null || student == null) {
                                                    LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.DIRECTORY) }
                                                } else {
                                                    StudentDetailScreen(
                                                        classRoom = currentClass,
                                                        student = student,
                                                        activeRole = snapshot.activeRole,
                                                        onBack = { viewModel.changeTab(PortalTab.DIRECTORY) },
                                                        onDeleteStudentClick = {
                                                            viewModel.openModal(PortalModal.DELETE_STUDENT, student.id)
                                                        },
                                                        onAddMark = { subj, obt, max ->
                                                            viewModel.addExamMark(student.id, subj, obt, max)
                                                        },
                                                        onDeleteMark = { markId ->
                                                            viewModel.deleteExamMark(student.id, markId)
                                                        }
                                                    )
                                                }
                                            }

                                            PortalTab.ATTENDANCE -> {
                                                if (currentClass == null) {
                                                    LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    AttendanceCalendarScreen(
                                                        classRoom = currentClass,
                                                        activeRole = snapshot.activeRole,
                                                        currentMonth = currentMonth,
                                                        currentYear = currentYear,
                                                        onChangeMonth = viewModel::changeMonth,
                                                        onSelectDate = viewModel::selectDate
                                                    )
                                                }
                                            }

                                            PortalTab.MARK_ATTENDANCE -> {
                                                if (currentClass == null) {
                                                    LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    MarkAttendanceScreen(
                                                        classRoom = currentClass,
                                                        activeRole = snapshot.activeRole,
                                                        selectedDate = selectedDate,
                                                        onBack = { viewModel.changeTab(PortalTab.ATTENDANCE) },
                                                        onMarkStudent = { studentId, status ->
                                                            viewModel.markAttendance(selectedDate, studentId, status)
                                                        },
                                                        onMarkAll = viewModel::markAllAttendance
                                                    )
                                                }
                                            }

                                            PortalTab.NOTICES -> NoticesScreen(
                                                notices = snapshot.notices,
                                                activeRole = snapshot.activeRole,
                                                currentUserId = snapshot.currentUserId,
                                                onCreateNotice = viewModel::createNotice,
                                                onTogglePin = viewModel::toggleNoticePin,
                                                onDeleteNotice = viewModel::deleteNotice
                                            )

                                            PortalTab.COMPLAINTS -> ComplaintsScreen(
                                                complaints = snapshot.complaints,
                                                activeRole = snapshot.activeRole,
                                                currentUserId = snapshot.currentUserId,
                                                onSubmitComplaint = viewModel::submitComplaint,
                                                onUpdateComplaintReply = viewModel::updateComplaintReply,
                                                onDeleteComplaint = viewModel::deleteComplaint
                                            )
                                        }

                                        val meta = snapshot.meta
                                        val isWaitingForAuth = meta != null &&
                                            meta.pendingStatus == "pending" &&
                                            meta.pendingRequesterUid == snapshot.currentUserId &&
                                            snapshot.currentUserId !in meta.approvedUids
                                        val pendingApproverDeviceLabel = if (meta != null &&
                                            snapshot.currentUserId in meta.approvedUids &&
                                            meta.pendingStatus == "pending" &&
                                            meta.pendingRequesterUid != null &&
                                            meta.pendingRequesterUid != snapshot.currentUserId
                                        ) {
                                            meta.pendingDeviceLabel ?: "New Device"
                                        } else {
                                            null
                                        }
                                        val initialRenameName = snapshot.classes
                                            .firstOrNull { it.id == modalTargetId }
                                            ?.name
                                            .orEmpty()

                                        MasterSyncModalHost(
                                            modalState = modalState,
                                            initialClassName = initialRenameName,
                                            masterId = snapshot.masterId,
                                            activeRole = snapshot.activeRole,
                                            displayName = snapshot.displayName,
                                            userEmail = snapshot.userEmail,
                                            glassConfig = glassConfig,
                                            isWaitingForAuth = isWaitingForAuth,
                                            rejectedMessage = rejectedMessage,
                                            pendingApproverDeviceLabel = pendingApproverDeviceLabel,
                                            onDismiss = viewModel::closeModals,
                                            onCreateClass = viewModel::createClass,
                                            onRenameClass = viewModel::renameClass,
                                            onConfirmDeleteClass = viewModel::confirmDeleteClass,
                                            onConfirmDeleteStudent = viewModel::confirmDeleteStudent,
                                            onRequestJoinMaster = viewModel::requestJoinMaster,
                                            onRespondToPairing = viewModel::respondToPairingRequest,
                                            onUpdateGlassConfig = viewModel::updateGlassConfig,
                                            onResetGlassConfig = viewModel::resetGlassConfig,
                                            onSwitchRole = viewModel::switchRole,
                                            onSignOut = onSignOut
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Foreground Liquid Glass Top Bar (outside contentBackdrop so scrolling content refracts under pills)
            TopStatusBar(
                masterId = snap?.masterId ?: "------",
                activeRole = activeRole,
                syncStatus = when (portalState) {
                    is UiState.Loading -> SyncStatus.CONNECTING
                    is UiState.Error -> SyncStatus.ERROR
                    is UiState.Success -> snap?.syncStatus ?: SyncStatus.OFFLINE
                },
                themeMode = themeMode,
                onMasterKeyClick = { viewModel.openModal(PortalModal.JOIN_MASTER) },
                onRoleClick = { viewModel.openModal(PortalModal.ROLE_SWITCHER) },
                onLiquidSettingsClick = { viewModel.openModal(PortalModal.LIQUID_SETTINGS) },
                onThemeCycle = onThemeCycle,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
            )

            // Foreground Kyant0 LiquidBottomTabs (outside contentBackdrop so scrolling content refracts under capsule)
            if (!useNavRail) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .widthIn(max = 520.dp)
                ) {
                    LiquidBottomTabs(
                        tabs = tabSpecs,
                        isInlineCollapsed = isNavCollapsed || glassConfig.compactBottomBar,
                        onSelectTab = { tab ->
                            isNavCollapsed = false
                            viewModel.changeTab(tab)
                        }
                    )
                }
            }
        }
    }
}
