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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LibraryBooks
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
import com.example.model.PortalModal
import com.example.model.PortalTab
import com.example.model.SyncStatus
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.GlassMeshBackground
import com.example.ui.components.TopStatusBar
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.viewmodel.PortalViewModel
import com.example.ui.viewmodel.UiState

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

    val snackbarHostState = remember { SnackbarHostState() }
    var isNavCollapsed by remember { mutableStateOf(false) }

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

    GlassMeshBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = palette.glassBg,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Spacer(Modifier.height(16.dp))
                        val isCls = activeTab == PortalTab.CLASSES
                        val isDir = activeTab == PortalTab.DIRECTORY || activeTab == PortalTab.STUDENT_DETAIL
                        val isAtt = activeTab == PortalTab.ATTENDANCE || activeTab == PortalTab.MARK_ATTENDANCE

                        NavigationRailItem(
                            selected = isCls,
                            onClick = { viewModel.changeTab(PortalTab.CLASSES) },
                            icon = { Icon(Icons.Rounded.LibraryBooks, contentDescription = "Classes") },
                            label = { Text("Classes") },
                            modifier = Modifier.testTag("rail_classes")
                        )
                        NavigationRailItem(
                            selected = isDir,
                            onClick = { viewModel.changeTab(PortalTab.DIRECTORY) },
                            icon = { Icon(Icons.Rounded.Groups, contentDescription = "Roster") },
                            label = { Text("Roster") },
                            modifier = Modifier.testTag("rail_directory")
                        )
                        NavigationRailItem(
                            selected = isAtt,
                            onClick = { viewModel.changeTab(PortalTab.ATTENDANCE) },
                            icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = "Attend") },
                            label = { Text("Attend") },
                            modifier = Modifier.testTag("rail_attendance")
                        )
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
                        val snap = (portalState as? UiState.Success)?.data
                        TopStatusBar(
                            masterId = snap?.masterId ?: "------",
                            syncStatus = when (portalState) {
                                is UiState.Loading -> SyncStatus.CONNECTING
                                is UiState.Error -> SyncStatus.ERROR
                                is UiState.Success -> snap?.syncStatus ?: SyncStatus.OFFLINE
                            },
                            themeMode = themeMode,
                            onMasterKeyClick = { viewModel.openModal(PortalModal.JOIN_MASTER) },
                            onThemeCycle = onThemeCycle,
                            onAccountAction = {
                                if (viewModel.isCloudMode) {
                                    viewModel.openModal(PortalModal.JOIN_MASTER)
                                } else {
                                    onSwitchToCloudAuth()
                                }
                            },
                            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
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
                                            activeClassId = activeClassId,
                                            isCloudMode = snapshot.isCloudMode,
                                            userEmail = snapshot.userEmail,
                                            onSelectClass = viewModel::switchClass,
                                            onCreateClassClick = { viewModel.openModal(PortalModal.CREATE_CLASS) },
                                            onRenameClassClick = { clsId -> viewModel.openModal(PortalModal.RENAME_CLASS, clsId) },
                                            onDeleteClassClick = { clsId -> viewModel.openModal(PortalModal.DELETE_CLASS, clsId) },
                                            onSwitchToCloudAuth = onSwitchToCloudAuth,
                                            onSignOut = onSignOut
                                        )

                                        PortalTab.DIRECTORY -> {
                                            if (currentClass == null) {
                                                LaunchedEffect(Unit) { viewModel.changeTab(PortalTab.CLASSES) }
                                            } else {
                                                RosterScreen(
                                                    classRoom = currentClass,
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
                                                    selectedDate = selectedDate,
                                                    onBack = { viewModel.changeTab(PortalTab.ATTENDANCE) },
                                                    onMarkStudent = { studentId, status ->
                                                        viewModel.markAttendance(selectedDate, studentId, status)
                                                    },
                                                    onMarkAll = viewModel::markAllAttendance
                                                )
                                            }
                                        }
                                    }

                                    // Compute pairing / vault lock dialog state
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
                                        isWaitingForAuth = isWaitingForAuth,
                                        rejectedMessage = rejectedMessage,
                                        pendingApproverDeviceLabel = pendingApproverDeviceLabel,
                                        onDismiss = viewModel::closeModals,
                                        onCreateClass = viewModel::createClass,
                                        onRenameClass = viewModel::renameClass,
                                        onConfirmDeleteClass = viewModel::confirmDeleteClass,
                                        onConfirmDeleteStudent = viewModel::confirmDeleteStudent,
                                        onRequestJoinMaster = viewModel::requestJoinMaster,
                                        onRespondToPairing = viewModel::respondToPairingRequest
                                    )
                                }
                            }
                        }

                        if (!useNavRail) {
                            FloatingGlassBottomBar(
                                activeTab = activeTab,
                                isInlineCollapsed = isNavCollapsed,
                                onSelectTab = { tab ->
                                    isNavCollapsed = false
                                    viewModel.changeTab(tab)
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                    .padding(bottom = 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
