package com.example.data

import android.content.Context
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.ComplaintCategory
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.OfflineAccount
import com.example.model.PortalSnapshot
import com.example.model.Student
import com.example.model.SyncStatus
import com.example.model.UserRole
import com.example.model.generateClassId
import com.example.model.generateComplaintId
import com.example.model.generateMasterKey
import com.example.model.generateNoticeId
import com.example.model.sortStudentsByRollNo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

class OfflinePortalRepository(
    context: Context,
    initialAccount: OfflineAccount
) : PortalRepository {

    private val appContext = context.applicationContext
    private val deviceId = PortalPreferences.getOrCreateDeviceId(appContext)
    private var activeMasterId = PortalPreferences.getOrCreateMasterId(appContext)
    private var account: OfflineAccount = initialAccount

    private val snapshotFlow = MutableStateFlow(
        buildSnapshot(
            classes = PortalPreferences.loadOfflineClasses(appContext, activeMasterId),
            notices = PortalPreferences.loadOfflineNotices(appContext, activeMasterId),
            complaints = PortalPreferences.loadOfflineComplaints(appContext, activeMasterId)
        )
    )

    override suspend fun ensureInitialized(): Result<Unit> {
        val loaded = PortalPreferences.loadOfflineClasses(appContext, activeMasterId)
        val ensured = if (loaded.isEmpty()) {
            val initial = listOf(
                ClassRoom(
                    id = generateClassId(),
                    name = "My First Class ✨",
                    sortOrder = System.currentTimeMillis()
                )
            )
            PortalPreferences.saveOfflineClasses(appContext, activeMasterId, initial)
            initial
        } else {
            loaded
        }
        snapshotFlow.value = buildSnapshot(
            classes = ensured,
            notices = PortalPreferences.loadOfflineNotices(appContext, activeMasterId),
            complaints = PortalPreferences.loadOfflineComplaints(appContext, activeMasterId)
        )
        return Result.success(Unit)
    }

    override fun observePortalSnapshot(): Flow<PortalSnapshot> = snapshotFlow

    override suspend fun switchRole(role: UserRole): Result<Unit> {
        account = PortalPreferences.updateCurrentOfflineRole(appContext, role) ?: account.copy(role = role)
        snapshotFlow.value = buildSnapshot(
            classes = snapshotFlow.value.classes,
            notices = snapshotFlow.value.notices,
            complaints = snapshotFlow.value.complaints
        )
        return Result.success(Unit)
    }

    override suspend fun createClass(name: String): Result<String> {
        val newId = generateClassId()
        val cleanName = name.trim().ifBlank { "New Class 📚" }.take(100)
        val updated = snapshotFlow.value.classes + ClassRoom(newId, cleanName, System.currentTimeMillis())
        commitClasses(updated)
        return Result.success(newId)
    }

    override suspend fun renameClass(classId: String, newName: String): Result<Unit> {
        val clean = newName.trim().take(100)
        if (clean.isEmpty()) return Result.success(Unit)
        commitClasses(snapshotFlow.value.classes.map { if (it.id == classId) it.copy(name = clean) else it })
        return Result.success(Unit)
    }

    override suspend fun deleteClass(classId: String): Result<Unit> {
        var updated = snapshotFlow.value.classes.filterNot { it.id == classId }
        if (updated.isEmpty()) {
            updated = listOf(ClassRoom(generateClassId(), "My First Class ✨", System.currentTimeMillis()))
        }
        commitClasses(updated)
        return Result.success(Unit)
    }

    override suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit> {
        val cleanRoll = rollNo.trim()
        val cleanName = name.trim()
        if (cleanRoll.isEmpty() || cleanName.isEmpty()) return Result.success(Unit)
        val student = Student(System.currentTimeMillis().toString(), cleanRoll, cleanName)
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) cls.copy(students = sortStudentsByRollNo(cls.students + student)) else cls
        })
        return Result.success(Unit)
    }

    override suspend fun deleteStudent(classId: String, studentId: String): Result<Unit> {
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) cls.copy(students = cls.students.filterNot { it.id == studentId }) else cls
        })
        return Result.success(Unit)
    }

    override suspend fun addExamMark(classId: String, studentId: String, subject: String, obtained: Double, max: Double): Result<Unit> {
        val cleanSubj = subject.trim()
        if (cleanSubj.isEmpty() || obtained < 0.0 || max <= 0.0) return Result.success(Unit)
        val mark = ExamMark(System.currentTimeMillis(), cleanSubj, obtained, max)
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                cls.copy(students = cls.students.map { st ->
                    if (st.id == studentId) st.copy(marks = listOf(mark) + st.marks) else st
                })
            } else {
                cls
            }
        })
        return Result.success(Unit)
    }

    override suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit> {
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                cls.copy(students = cls.students.map { st ->
                    if (st.id == studentId) st.copy(marks = st.marks.filterNot { it.id == markId }) else st
                })
            } else {
                cls
            }
        })
        return Result.success(Unit)
    }

    override suspend fun markAttendance(classId: String, isoDate: String, studentId: String, status: AttendanceStatus): Result<Unit> {
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                val att = cls.attendance.toMutableMap()
                val day = (att[isoDate] ?: emptyMap()).toMutableMap()
                day[studentId] = status.wireValue
                att[isoDate] = day
                cls.copy(attendance = att)
            } else {
                cls
            }
        })
        return Result.success(Unit)
    }

    override suspend fun markAllAttendance(classId: String, isoDate: String, status: AttendanceStatus): Result<Unit> {
        commitClasses(snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                val att = cls.attendance.toMutableMap()
                val day = (att[isoDate] ?: emptyMap()).toMutableMap()
                cls.students.forEach { day[it.id] = status.wireValue }
                att[isoDate] = day
                cls.copy(attendance = att)
            } else {
                cls
            }
        })
        return Result.success(Unit)
    }

    override suspend fun createNotice(title: String, body: String, category: NoticeCategory, pinned: Boolean): Result<String> {
        if (account.role == UserRole.STUDENT) {
            return Result.failure(IllegalStateException("Only Principals and Teachers can issue notices."))
        }
        val cleanTitle = title.trim().take(140)
        val cleanBody = body.trim().take(2000)
        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
            return Result.failure(IllegalArgumentException("Notice title and message are required."))
        }
        val id = generateNoticeId()
        val item = NoticeItem(
            id = id,
            authorUid = currentOfflineUid(),
            authorName = account.displayName,
            authorRole = account.role,
            title = cleanTitle,
            body = cleanBody,
            category = category,
            pinned = pinned,
            createdAtMillis = System.currentTimeMillis()
        )
        val updated = (listOf(item) + snapshotFlow.value.notices)
            .sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { it.createdAtMillis })
        PortalPreferences.saveOfflineNotices(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, updated, snapshotFlow.value.complaints)
        return Result.success(id)
    }

    override suspend fun toggleNoticePin(noticeId: String, pinned: Boolean): Result<Unit> {
        val updated = snapshotFlow.value.notices
            .map { if (it.id == noticeId) it.copy(pinned = pinned) else it }
            .sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { it.createdAtMillis })
        PortalPreferences.saveOfflineNotices(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, updated, snapshotFlow.value.complaints)
        return Result.success(Unit)
    }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> {
        val updated = snapshotFlow.value.notices.filterNot { it.id == noticeId }
        PortalPreferences.saveOfflineNotices(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, updated, snapshotFlow.value.complaints)
        return Result.success(Unit)
    }

    override suspend fun submitComplaint(
        category: ComplaintCategory,
        subject: String,
        description: String,
        urgency: Int,
        anonymous: Boolean
    ): Result<String> {
        val cleanSubject = subject.trim().take(140)
        val cleanDesc = description.trim().take(2000)
        if (cleanSubject.isEmpty() || cleanDesc.isEmpty()) {
            return Result.failure(IllegalArgumentException("Complaint subject and details are required."))
        }
        val id = generateComplaintId()
        val item = ComplaintItem(
            id = id,
            senderUid = currentOfflineUid(),
            senderName = if (anonymous) "Anonymous ${account.role.label}" else account.displayName,
            senderRole = account.role,
            category = category,
            subject = cleanSubject,
            description = cleanDesc,
            urgency = urgency.coerceIn(1, 5),
            anonymous = anonymous,
            status = ComplaintStatus.PENDING,
            principalReply = "",
            createdAtMillis = System.currentTimeMillis()
        )
        val updated = listOf(item) + snapshotFlow.value.complaints
        PortalPreferences.saveOfflineComplaints(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, snapshotFlow.value.notices, updated)
        return Result.success(id)
    }

    override suspend fun updateComplaintReply(complaintId: String, status: ComplaintStatus, reply: String): Result<Unit> {
        val now = System.currentTimeMillis()
        val updated = snapshotFlow.value.complaints.map {
            if (it.id == complaintId) {
                it.copy(
                    status = status,
                    principalReply = reply.trim().take(2000),
                    repliedAtMillis = if (reply.isNotBlank()) now else it.repliedAtMillis
                )
            } else {
                it
            }
        }
        PortalPreferences.saveOfflineComplaints(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, snapshotFlow.value.notices, updated)
        return Result.success(Unit)
    }

    override suspend fun deleteComplaint(complaintId: String): Result<Unit> {
        val updated = snapshotFlow.value.complaints.filterNot { it.id == complaintId }
        PortalPreferences.saveOfflineComplaints(appContext, activeMasterId, updated)
        snapshotFlow.value = buildSnapshot(snapshotFlow.value.classes, snapshotFlow.value.notices, updated)
        return Result.success(Unit)
    }

    override suspend fun requestJoinMaster(targetMasterKey: String): Result<JoinMasterResult> {
        val clean = targetMasterKey.trim().uppercase(Locale.US)
        if (!clean.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.success(JoinMasterResult.NOT_FOUND)
        }
        activeMasterId = clean
        PortalPreferences.saveMasterId(appContext, clean)
        ensureInitialized()
        return Result.success(JoinMasterResult.SWITCHED_OFFLINE)
    }

    override suspend fun respondToPairingRequest(approve: Boolean): Result<Unit> = Result.success(Unit)

    override suspend fun rotateMasterKeyAfterRejection(): Result<String> {
        val newKey = generateMasterKey()
        activeMasterId = newKey
        PortalPreferences.saveMasterId(appContext, newKey)
        ensureInitialized()
        return Result.success(newKey)
    }

    private fun currentOfflineUid(): String = "offline_${account.email}"

    private fun commitClasses(classes: List<ClassRoom>) {
        PortalPreferences.saveOfflineClasses(appContext, activeMasterId, classes)
        snapshotFlow.value = buildSnapshot(classes, snapshotFlow.value.notices, snapshotFlow.value.complaints)
    }

    private fun buildSnapshot(
        classes: List<ClassRoom>,
        notices: List<NoticeItem>,
        complaints: List<ComplaintItem>
    ): PortalSnapshot {
        return PortalSnapshot(
            masterId = activeMasterId,
            deviceId = deviceId,
            classes = classes.sortedBy { it.sortOrder },
            notices = notices.sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { it.createdAtMillis }),
            complaints = complaints.sortedByDescending { it.createdAtMillis },
            meta = null,
            syncStatus = SyncStatus.OFFLINE,
            isCloudMode = false,
            currentUserId = currentOfflineUid(),
            userEmail = account.email,
            displayName = account.displayName,
            activeRole = account.role
        )
    }
}
