package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JoinMasterResult
import com.example.data.PortalRepository
import com.example.model.AttendanceStatus
import com.example.model.PortalModal
import com.example.model.PortalSnapshot
import com.example.model.PortalTab
import com.example.model.todayIsoDate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class PortalViewModel(
    private val repository: PortalRepository,
    val isCloudMode: Boolean
) : ViewModel() {

    private val _activeTab = MutableStateFlow(PortalTab.CLASSES)
    val activeTab: StateFlow<PortalTab> = _activeTab.asStateFlow()

    private val _activeClassId = MutableStateFlow<String?>(null)
    val activeClassId: StateFlow<String?> = _activeClassId.asStateFlow()

    private val _selectedStudentId = MutableStateFlow<String?>(null)
    val selectedStudentId: StateFlow<String?> = _selectedStudentId.asStateFlow()

    private val _selectedDate = MutableStateFlow<String>(todayIsoDate())
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val nowCal = Calendar.getInstance()
    private val _currentMonth = MutableStateFlow(nowCal.get(Calendar.MONTH))
    val currentMonth: StateFlow<Int> = _currentMonth.asStateFlow()

    private val _currentYear = MutableStateFlow(nowCal.get(Calendar.YEAR))
    val currentYear: StateFlow<Int> = _currentYear.asStateFlow()

    private val _isAddingStudent = MutableStateFlow(false)
    val isAddingStudent: StateFlow<Boolean> = _isAddingStudent.asStateFlow()

    private val _modalState = MutableStateFlow<PortalModal?>(null)
    val modalState: StateFlow<PortalModal?> = _modalState.asStateFlow()

    private val _modalTargetId = MutableStateFlow<String?>(null)
    val modalTargetId: StateFlow<String?> = _modalTargetId.asStateFlow()

    private val _rejectedMessage = MutableStateFlow<String?>(null)
    val rejectedMessage: StateFlow<String?> = _rejectedMessage.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var handlingRejection = false

    val portalState: StateFlow<UiState<PortalSnapshot>> = flow {
        repository.ensureInitialized().getOrThrow()
        emitAll(repository.observePortalSnapshot())
    }
        .map<PortalSnapshot, UiState<PortalSnapshot>> { snapshot ->
            val meta = snapshot.meta
            if (meta != null &&
                meta.pendingStatus == "rejected" &&
                meta.pendingRequesterUid == snapshot.currentUserId &&
                snapshot.currentUserId !in meta.approvedUids &&
                !handlingRejection
            ) {
                handlingRejection = true
                _rejectedMessage.value = "Access Denied by the owner! 😭🚫"
                viewModelScope.launch {
                    delay(3000L)
                    repository.rotateMasterKeyAfterRejection()
                    _activeClassId.value = null
                    _activeTab.value = PortalTab.CLASSES
                    _rejectedMessage.value = null
                    handlingRejection = false
                }
            }
            UiState.Success(snapshot)
        }
        .catch { e ->
            if (e is CancellationException) throw e
            val msg = when {
                e is FirebaseFirestoreException -> when (e.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Cloud sync permission denied. Please verify your Master Key or sign in again."
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "Network unavailable. Switch to Local Mobile Mode or reconnect."
                    else -> e.localizedMessage ?: "Firestore sync error."
                }
                else -> e.localizedMessage ?: "Failed to load Smart Teacher data."
            }
            emit(UiState.Error(msg))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun changeTab(tab: PortalTab) {
        if ((tab == PortalTab.DIRECTORY || tab == PortalTab.ATTENDANCE) && _activeClassId.value == null) {
            _activeTab.value = PortalTab.CLASSES
            _snackbarMessage.value = "Tap a class first to open Roster or Attendance."
            closeModals()
            return
        }
        _activeTab.value = tab
        closeModals()
    }

    fun switchClass(classId: String) {
        _activeClassId.value = classId
        _selectedStudentId.value = null
        _isAddingStudent.value = false
        _activeTab.value = PortalTab.DIRECTORY
        closeModals()
    }

    fun selectStudent(studentId: String) {
        _selectedStudentId.value = studentId
        _activeTab.value = PortalTab.STUDENT_DETAIL
    }

    fun selectDate(isoDate: String) {
        _selectedDate.value = isoDate
        _activeTab.value = PortalTab.MARK_ATTENDANCE
    }

    fun changeMonth(offset: Int) {
        val month = _currentMonth.value
        val year = _currentYear.value
        when {
            month == 0 && offset < 0 -> {
                _currentMonth.value = 11
                _currentYear.value = year - 1
            }
            month == 11 && offset > 0 -> {
                _currentMonth.value = 0
                _currentYear.value = year + 1
            }
            else -> {
                _currentMonth.value = (month + offset).coerceIn(0, 11)
            }
        }
    }

    fun toggleAddStudent() {
        _isAddingStudent.value = !_isAddingStudent.value
    }

    fun openModal(modal: PortalModal, targetId: String? = null) {
        _modalState.value = modal
        _modalTargetId.value = targetId
    }

    fun closeModals() {
        _modalState.value = null
        _modalTargetId.value = null
    }

    fun handleBack(): Boolean {
        if (_modalState.value != null) {
            closeModals()
            return true
        }
        return when (_activeTab.value) {
            PortalTab.STUDENT_DETAIL -> {
                _activeTab.value = PortalTab.DIRECTORY
                true
            }
            PortalTab.MARK_ATTENDANCE -> {
                _activeTab.value = PortalTab.ATTENDANCE
                true
            }
            PortalTab.DIRECTORY, PortalTab.ATTENDANCE -> {
                _activeTab.value = PortalTab.CLASSES
                true
            }
            PortalTab.CLASSES -> false
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun createClass(name: String) {
        viewModelScope.launch {
            closeModals()
            val result = repository.createClass(name)
            result.onSuccess { newId ->
                _activeClassId.value = newId
                _activeTab.value = PortalTab.DIRECTORY
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to create class"
            }
        }
    }

    fun renameClass(newName: String) {
        val target = _modalTargetId.value ?: return
        viewModelScope.launch {
            closeModals()
            repository.renameClass(target, newName).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to rename class"
            }
        }
    }

    fun confirmDeleteClass() {
        val target = _modalTargetId.value ?: return
        viewModelScope.launch {
            closeModals()
            if (_activeClassId.value == target) {
                _activeClassId.value = null
                _activeTab.value = PortalTab.CLASSES
            }
            repository.deleteClass(target).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to delete class"
            }
        }
    }

    fun addStudent(rollNo: String, name: String) {
        val classId = _activeClassId.value ?: return
        viewModelScope.launch {
            _isAddingStudent.value = false
            repository.addStudent(classId, rollNo, name).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to add student"
            }
        }
    }

    fun confirmDeleteStudent() {
        val classId = _activeClassId.value ?: return
        val studentId = _modalTargetId.value ?: return
        viewModelScope.launch {
            closeModals()
            _activeTab.value = PortalTab.DIRECTORY
            _selectedStudentId.value = null
            repository.deleteStudent(classId, studentId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to remove student"
            }
        }
    }

    fun addExamMark(studentId: String, subject: String, obtained: Double, max: Double) {
        val classId = _activeClassId.value ?: return
        viewModelScope.launch {
            repository.addExamMark(classId, studentId, subject, obtained, max).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save exam score"
            }
        }
    }

    fun deleteExamMark(studentId: String, markId: Long) {
        val classId = _activeClassId.value ?: return
        viewModelScope.launch {
            repository.deleteExamMark(classId, studentId, markId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to remove exam score"
            }
        }
    }

    fun markAttendance(isoDate: String, studentId: String, status: AttendanceStatus) {
        val classId = _activeClassId.value ?: return
        viewModelScope.launch {
            repository.markAttendance(classId, isoDate, studentId, status).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save attendance"
            }
        }
    }

    fun markAllAttendance(status: AttendanceStatus) {
        val classId = _activeClassId.value ?: return
        val isoDate = _selectedDate.value
        viewModelScope.launch {
            repository.markAllAttendance(classId, isoDate, status).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to mark all attendance"
            }
        }
    }

    fun requestJoinMaster(key: String) {
        viewModelScope.launch {
            closeModals()
            val result = repository.requestJoinMaster(key)
            result.onSuccess { status ->
                when (status) {
                    JoinMasterResult.NOT_FOUND ->
                        _snackbarMessage.value = "Account ID not found! Are you sure it's correct?"
                    JoinMasterResult.ALREADY_APPROVED -> {
                        _activeClassId.value = null
                        _activeTab.value = PortalTab.CLASSES
                        _snackbarMessage.value = "Connected to Master Key ${key.uppercase()}!"
                    }
                    JoinMasterResult.REQUEST_SENT -> {
                        _activeClassId.value = null
                        _activeTab.value = PortalTab.CLASSES
                    }
                    JoinMasterResult.SWITCHED_OFFLINE -> {
                        _activeClassId.value = null
                        _activeTab.value = PortalTab.CLASSES
                        _snackbarMessage.value = "Loaded local Master Key ${key.uppercase()}"
                    }
                }
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not request access."
            }
        }
    }

    fun respondToPairingRequest(approve: Boolean) {
        viewModelScope.launch {
            repository.respondToPairingRequest(approve).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Could not respond to pairing request."
            }
        }
    }
}
