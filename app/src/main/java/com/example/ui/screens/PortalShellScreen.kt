package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Dashboard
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ComplaintStatus
import com.example.model.PortalConfig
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
    val activeRole = snap?.activeRole ?: UserRole.STUDENT
    val pendingComplaintCount = snap?.complaints?.count { it.status == ComplaintStatus.PENDING } ?: 0

    val tabSpecs = remember(activeTab, activeRole, pendingComplaintCount) {
        buildList {
            if (activeRole == UserRole.PRINCIPAL) {
                add(
                    LiquidTabSpec(
                        tab = PortalTab.CLASSES,
                        label = "Overview",
                        icon = Icons.Rounded.Dashboard,
                        selected = activeTab == PortalTab.CLASSES,
                        testTag = "nav_classes"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.NOTICES,
                        label = "Notices",
                        icon = Icons.Rounded.Campaign,
                        selected = activeTab == PortalTab.NOTICES,
                        testTag = "nav_notices"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.COMPLAINTS,
                        label = "Inbox",
                        icon = Icons.Rounded.Feedback,
                        selected = activeTab == PortalTab.COMPLAINTS,
                        testTag = "nav_complaints",
                        badgeCount = pendingComplaintCount
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.ADMIN,
                        label = "IDs",
                        icon = Icons.Rounded.AdminPanelSettings,
                        selected = activeTab == PortalTab.ADMIN,
                        testTag = "nav_admin"
                    )
                )
            } else {
                add(
                    LiquidTabSpec(
                        tab = PortalTab.CLASSES,
                        label = "Classes",
                        icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                        selected = activeTab == PortalTab.CLASSES,
                        testTag = "nav_classes"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.DIRECTORY,
                        label = "Roster",
                        icon = Icons.Rounded.Groups,
                        selected = activeTab == PortalTab.DIRECTORY || activeTab == PortalTab.STUDENT_DETAIL,
                        testTag = "nav_directory"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.ATTENDANCE,
                        label = "Attend",
                        icon = Icons.Rounded.CalendarMonth,
                        selected = activeTab == PortalTab.ATTENDANCE || activeTab == PortalTab.MARK_ATTENDANCE,
                        testTag = "nav_attendance"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.NOTICES,
                        label = "Notices",
                        icon = Icons.Rounded.Campaign,
                        selected = activeTab == PortalTab.NOTICES,
                        testTag = "nav_notices"
                    )
                )
                add(
                    LiquidTabSpec(
                        tab = PortalTab.COMPLAINTS,
                        label = "Desk",
                        icon = Icons.Rounded.Feedback,
                        selected = activeTab == PortalTab.COMPLAINTS,
                        testTag = "nav_complaints"
                    )
                )
            }
        }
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
                                                text = "Syncing with Cloud Firestore...",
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
                                                teacherAttendance = snapshot.teacherAttendance,
                                                accessGrants = snapshot.accessGrants,
                                                notices = snapshot.notices,
                                                complaints = snapshot.complaints,
                                                activeClassId = activeClassId,
                                                activeRole = snapshot.activeRole,
                                                currentUserId = snapshot.currentUserId,
                                                displayName = snapshot.displayName,
                                                assignedCode = snapshot.assignedCode,
                                                userEmail = snapshot.userEmail,
                                                onSelectClass = viewModel::switchClass,
                                                onCreateClassClick = { viewModel.openModal(PortalModal.CREATE_CLASS) },
                                                onRenameClassClick = { clsId -> viewModel.openModal(PortalModal.RENAME_CLASS, clsId) },
                                                onDeleteClassClick = { clsId -> viewModel.openModal(PortalModal.DELETE_CLASS, clsId) },
                                                onSubmitTeacherAttendance = viewModel::submitTeacherAttendance,
                                                onOpenNotices = { viewModel.changeTab(PortalTab.NOTICES) },
                                                onOpenComplaints = { viewModel.changeTab(PortalTab.COMPLAINTS) },
                                                onOpenAdmin = { viewModel.changeTab(PortalTab.ADMIN) },
                                                onSignOut = onSignOut
                                            )

                                            PortalTab.DIRECTORY -> {
                                                if (snapshot.activeRole == UserRole.PRINCIPAL || currentClass == null) {
                                                    LaunchedEffect(snapshot.activeRole) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    RosterScreen(
                                                        classRoom = currentClass,
                                                        activeRole = snapshot.activeRole,
                                                        accessGrants = snapshot.accessGrants,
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
                                                if (snapshot.activeRole == UserRole.PRINCIPAL || currentClass == null || student == null) {
                                                    LaunchedEffect(snapshot.activeRole) { viewModel.changeTab(PortalTab.CLASSES) }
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
                                                if (snapshot.activeRole == UserRole.PRINCIPAL || currentClass == null) {
                                                    LaunchedEffect(snapshot.activeRole) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    AttendanceCalendarScreen(
                                                        classRoom = currentClass,
                                                        activeRole = snapshot.activeRole,
                                                        currentUserId = snapshot.currentUserId,
                                                        teacherAttendance = snapshot.teacherAttendance,
                                                        currentMonth = currentMonth,
                                                        currentYear = currentYear,
                                                        onChangeMonth = viewModel::changeMonth,
                                                        onSelectDate = viewModel::selectDate,
                                                        onSubmitTeacherAttendance = viewModel::submitTeacherAttendance
                                                    )
                                                }
                                            }

                                            PortalTab.MARK_ATTENDANCE -> {
                                                if (snapshot.activeRole == UserRole.PRINCIPAL || currentClass == null) {
                                                    LaunchedEffect(snapshot.activeRole) { viewModel.changeTab(PortalTab.CLASSES) }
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

                                            PortalTab.ADMIN -> {
                                                if (snapshot.activeRole != UserRole.PRINCIPAL) {
                                                    LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.CLASSES) }
                                                } else {
                                                    PrincipalAdminScreen(
                                                        principalEmail = snapshot.userEmail ?: PortalConfig.HARDCODED_PRINCIPAL_EMAIL,
                                                        schoolCode = snapshot.masterId,
                                                        accessGrants = snapshot.accessGrants,
                                                        classes = snapshot.classes,
                                                        teacherAttendance = snapshot.teacherAttendance,
                                                        onAddTeacher = viewModel::addTeacherGrant,
                                                        onSetRevoked = viewModel::setGrantRevoked,
                                                        onImportWebRtdb = viewModel::importFromWebRtdb,
                                                        onPushWebRtdb = viewModel::pushToWebRtdb
                                                    )
                                                }
                                            }
                                        }

                                        val initialRenameName = snapshot.classes
                                            .firstOrNull { it.id == modalTargetId }
                                            ?.name
                                            .orEmpty()

                                        MasterSyncModalHost(
                                            modalState = modalState,
                                            initialClassName = initialRenameName,
                                            assignedCode = snapshot.assignedCode,
                                            schoolCode = snapshot.masterId,
                                            activeRole = snapshot.activeRole,
                                            displayName = snapshot.displayName,
                                            userEmail = snapshot.userEmail,
                                            glassConfig = glassConfig,
                                            onDismiss = viewModel::closeModals,
                                            onCreateClass = viewModel::createClass,
                                            onRenameClass = viewModel::renameClass,
                                            onConfirmDeleteClass = viewModel::confirmDeleteClass,
                                            onConfirmDeleteStudent = viewModel::confirmDeleteStudent,
                                            onUpdateGlassConfig = viewModel::updateGlassConfig,
                                            onResetGlassConfig = viewModel::resetGlassConfig,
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
                assignedCode = snap?.assignedCode ?: "------",
                activeRole = activeRole,
                syncStatus = when (portalState) {
                    is UiState.Loading -> SyncStatus.CONNECTING
                    is UiState.Error -> SyncStatus.ERROR
                    is UiState.Success -> snap?.syncStatus ?: SyncStatus.CONNECTING
                },
                themeMode = themeMode,
                onAccountKeyClick = { viewModel.openModal(PortalModal.ACCOUNT_KEY) },
                onLiquidSettingsClick = { viewModel.openModal(PortalModal.LIQUID_SETTINGS) },
                onThemeCycle = onThemeCycle,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
            )

            // Foreground Kyant0 LiquidBottomTabs (outside contentBackdrop with subtle bottom fade scrim)
            if (!useNavRail) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    palette.bgBase.copy(alpha = 0.72f),
                                    palette.bgBase.copy(alpha = 0.94f)
                                )
                            )
                        )
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.widthIn(max = 520.dp)) {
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
}
