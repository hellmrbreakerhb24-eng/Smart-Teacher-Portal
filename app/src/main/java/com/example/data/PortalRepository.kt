package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.ComplaintCategory
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.MasterSyncMeta
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.PortalSnapshot
import com.example.model.Student
import com.example.model.SyncStatus
import com.example.model.UserRole
import com.example.model.generateClassId
import com.example.model.generateComplaintId
import com.example.model.generateMasterKey
import com.example.model.generateNoticeId
import com.example.model.sortStudentsByRollNo
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale

enum class JoinMasterResult {
    NOT_FOUND,
    ALREADY_APPROVED,
    REQUEST_SENT,
    SWITCHED_OFFLINE
}

interface PortalRepository {
    fun observePortalSnapshot(): Flow<PortalSnapshot>
    suspend fun ensureInitialized(): Result<Unit>
    suspend fun switchRole(role: UserRole): Result<Unit>
    suspend fun createClass(name: String): Result<String>
    suspend fun renameClass(classId: String, newName: String): Result<Unit>
    suspend fun deleteClass(classId: String): Result<Unit>
    suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit>
    suspend fun deleteStudent(classId: String, studentId: String): Result<Unit>
    suspend fun addExamMark(classId: String, studentId: String, subject: String, obtained: Double, max: Double): Result<Unit>
    suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit>
    suspend fun markAttendance(classId: String, isoDate: String, studentId: String, status: AttendanceStatus): Result<Unit>
    suspend fun markAllAttendance(classId: String, isoDate: String, status: AttendanceStatus): Result<Unit>
    suspend fun createNotice(title: String, body: String, category: NoticeCategory, pinned: Boolean): Result<String>
    suspend fun toggleNoticePin(noticeId: String, pinned: Boolean): Result<Unit>
    suspend fun deleteNotice(noticeId: String): Result<Unit>
    suspend fun submitComplaint(
        category: ComplaintCategory,
        subject: String,
        description: String,
        urgency: Int,
        anonymous: Boolean
    ): Result<String>
    suspend fun updateComplaintReply(complaintId: String, status: ComplaintStatus, reply: String): Result<Unit>
    suspend fun deleteComplaint(complaintId: String): Result<Unit>
    suspend fun requestJoinMaster(targetMasterKey: String): Result<JoinMasterResult>
    suspend fun respondToPairingRequest(approve: Boolean): Result<Unit>
    suspend fun rotateMasterKeyAfterRejection(): Result<String>
}

class FirestorePortalRepository(
    context: Context,
    private val currentUserId: String,
    private val userEmail: String?,
    private val userDisplayName: String
) : PortalRepository {

    private val appContext = context.applicationContext
    private val db = Firebase.firestore(appContext.getString(R.string.firestore_database_id))
    private val deviceId = PortalPreferences.getOrCreateDeviceId(appContext)
    private val activeMasterIdFlow = MutableStateFlow(PortalPreferences.getOrCreateMasterId(appContext))
    private val writeMutex = Mutex()

    private fun userDoc() = db.collection("users").document(currentUserId)
    private fun masterDoc(masterId: String) = db.collection("masterProfiles").document(masterId)
    private fun classesCol(masterId: String) = masterDoc(masterId).collection("classes")
    private fun noticesCol(masterId: String) = masterDoc(masterId).collection("notices")
    private fun complaintsCol(masterId: String) = masterDoc(masterId).collection("complaints")

    private fun resolvedName(): String {
        val raw = userDisplayName.trim().ifBlank {
            userEmail?.substringBefore("@").orEmpty().ifBlank { "Teacher" }
        }
        return raw.take(80)
    }

    override suspend fun ensureInitialized(): Result<Unit> = runCatchingSafe("ensureInitialized") {
        val userSnap = try {
            userDoc().get().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$currentUserId")
            throw e
        }

        val pendingRole = PortalPreferences.consumePendingOnlineRole(appContext)
        val fallbackRole = pendingRole ?: PortalPreferences.loadSelectedOnlineRole(appContext)
        val cleanName = resolvedName()
        val cleanEmail = userEmail.orEmpty().take(160)

        val resolvedMasterId: String
        if (!userSnap.exists()) {
            var candidate = PortalPreferences.getOrCreateMasterId(appContext)
            val checkSnap = masterDoc(candidate).get().await()
            if (checkSnap.exists() && checkSnap.getString("ownerId") != currentUserId) {
                candidate = generateMasterKey()
            }
            resolvedMasterId = candidate
            PortalPreferences.saveMasterId(appContext, resolvedMasterId)

            val userPayload = mapOf(
                "userId" to currentUserId,
                "activeMasterId" to resolvedMasterId,
                "deviceId" to deviceId,
                "role" to fallbackRole.wireValue,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                userDoc().set(userPayload).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "users/$currentUserId")
                throw e
            }
        } else {
            val savedMaster = userSnap.getString("activeMasterId")?.uppercase(Locale.US)
            resolvedMasterId = if (savedMaster != null && savedMaster.matches(Regex("^[A-Z0-9]{6}$"))) {
                savedMaster
            } else {
                generateMasterKey()
            }
            PortalPreferences.saveMasterId(appContext, resolvedMasterId)

            val existingRole = userSnap.getString("role")
            val desiredRole = pendingRole?.wireValue ?: existingRole ?: fallbackRole.wireValue
            val existingName = userSnap.getString("displayName")
            val existingEmail = userSnap.getString("email")
            if (savedMaster != resolvedMasterId || pendingRole != null || existingRole == null || existingName.isNullOrBlank() || existingEmail == null) {
                userDoc().update(
                    mapOf(
                        "activeMasterId" to resolvedMasterId,
                        "deviceId" to deviceId,
                        "role" to desiredRole,
                        "displayName" to (existingName?.takeIf { it.isNotBlank() } ?: cleanName),
                        "email" to cleanEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        activeMasterIdFlow.value = resolvedMasterId

        val masterSnap = try {
            masterDoc(resolvedMasterId).get().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "masterProfiles/$resolvedMasterId")
            throw e
        }

        if (!masterSnap.exists()) {
            val masterPayload = mapOf(
                "masterId" to resolvedMasterId,
                "ownerId" to currentUserId,
                "approvedUids" to listOf(currentUserId),
                "pendingStatus" to "none",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                masterDoc(resolvedMasterId).set(masterPayload).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "masterProfiles/$resolvedMasterId")
                throw e
            }
            createInitialClass(resolvedMasterId, currentUserId, listOf(currentUserId))
        } else {
            val approved = extractStringList(masterSnap.get("approvedUids"))
            val ownerId = masterSnap.getString("ownerId") ?: currentUserId
            if (currentUserId in approved) {
                val existingClasses = try {
                    classesCol(resolvedMasterId)
                        .whereArrayContains("memberUids", currentUserId)
                        .get()
                        .await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, "masterProfiles/$resolvedMasterId/classes")
                    throw e
                }
                if (existingClasses.isEmpty) {
                    createInitialClass(resolvedMasterId, ownerId, approved)
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePortalSnapshot(): Flow<PortalSnapshot> {
        val userFlow = userDoc()
            .snapshots(MetadataChanges.INCLUDE)
            .map { doc ->
                val role = UserRole.fromWire(doc.getString("role"))
                val name = doc.getString("displayName")?.takeIf { it.isNotBlank() } ?: resolvedName()
                Pair(role, name)
            }
            .catch { e ->
                if (e is CancellationException) throw e
                emit(Pair(PortalPreferences.loadSelectedOnlineRole(appContext), resolvedName()))
            }

        return activeMasterIdFlow.flatMapLatest { masterId ->
            val masterMetaFlow = masterDoc(masterId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { doc -> if (!doc.exists()) null else docToMasterMeta(doc) }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.GET, "masterProfiles/$masterId")
                    throw e
                }

            val classesFlow = classesCol(masterId)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val list = snap.documents.mapNotNull { docToClassRoom(it) }.sortedBy { it.sortOrder }
                    Pair(list, snap.metadata.hasPendingWrites())
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, "masterProfiles/$masterId/classes")
                    throw e
                }

            val noticesFlow = noticesCol(masterId)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { docToNotice(it) }
                        .sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { it.createdAtMillis })
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, "masterProfiles/$masterId/notices")
                    throw e
                }

            val complaintsFlow = complaintsCol(masterId)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    snap.documents.mapNotNull { docToComplaint(it) }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, "masterProfiles/$masterId/complaints")
                    throw e
                }

            combine(userFlow, masterMetaFlow, classesFlow, noticesFlow, complaintsFlow) { userPair, meta, classesPair, notices, complaints ->
                PortalSnapshot(
                    masterId = masterId,
                    deviceId = deviceId,
                    classes = classesPair.first,
                    notices = notices,
                    complaints = complaints,
                    meta = meta,
                    syncStatus = if (classesPair.second) SyncStatus.CONNECTING else SyncStatus.SYNCED,
                    isCloudMode = true,
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    displayName = userPair.second,
                    activeRole = userPair.first
                )
            }
        }
    }

    override suspend fun switchRole(role: UserRole): Result<Unit> = runCatchingSafe("switchRole") {
        PortalPreferences.saveSelectedOnlineRole(appContext, role, markPending = false)
        userDoc().update(
            mapOf(
                "role" to role.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun createClass(name: String): Result<String> = runCatchingSafe("createClass") {
        val masterId = activeMasterIdFlow.value
        val (ownerId, memberUids) = fetchMasterOwners(masterId)
        val classId = generateClassId()
        val cleanName = name.trim().ifBlank { "New Class 📚" }.take(100)
        val payload = mapOf(
            "masterId" to masterId,
            "ownerId" to ownerId,
            "memberUids" to memberUids,
            "name" to cleanName,
            "sortOrder" to System.currentTimeMillis(),
            "students" to emptyList<Map<String, Any>>(),
            "attendance" to emptyMap<String, Any>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        classesCol(masterId).document(classId).set(payload).await()
        classId
    }

    override suspend fun renameClass(classId: String, newName: String): Result<Unit> = runCatchingSafe("renameClass") {
        val clean = newName.trim().take(100)
        if (clean.isEmpty()) return@runCatchingSafe
        val masterId = activeMasterIdFlow.value
        classesCol(masterId).document(classId).update(
            mapOf("name" to clean, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    override suspend fun deleteClass(classId: String): Result<Unit> = runCatchingSafe("deleteClass") {
        val masterId = activeMasterIdFlow.value
        classesCol(masterId).document(classId).delete().await()
        val remaining = classesCol(masterId).whereArrayContains("memberUids", currentUserId).get().await()
        if (remaining.isEmpty) {
            val (ownerId, approved) = fetchMasterOwners(masterId)
            createInitialClass(masterId, ownerId, approved)
        }
    }

    override suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit> =
        mutateClass(classId) { cls ->
            val cleanRoll = rollNo.trim()
            val cleanName = name.trim()
            if (cleanRoll.isEmpty() || cleanName.isEmpty()) return@mutateClass null
            val newStudent = Student(System.currentTimeMillis().toString(), cleanRoll, cleanName)
            val updatedStudents = sortStudentsByRollNo(cls.students + newStudent)
            mapOf("students" to updatedStudents.map { studentToMap(it) }, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun deleteStudent(classId: String, studentId: String): Result<Unit> =
        mutateClass(classId) { cls ->
            val updatedStudents = cls.students.filterNot { it.id == studentId }
            mapOf("students" to updatedStudents.map { studentToMap(it) }, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun addExamMark(classId: String, studentId: String, subject: String, obtained: Double, max: Double): Result<Unit> =
        mutateClass(classId) { cls ->
            val cleanSubject = subject.trim()
            if (cleanSubject.isEmpty() || obtained < 0.0 || max <= 0.0) return@mutateClass null
            val newMark = ExamMark(System.currentTimeMillis(), cleanSubject, obtained, max)
            val updatedStudents = cls.students.map { st ->
                if (st.id == studentId) st.copy(marks = listOf(newMark) + st.marks) else st
            }
            mapOf("students" to updatedStudents.map { studentToMap(it) }, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit> =
        mutateClass(classId) { cls ->
            val updatedStudents = cls.students.map { st ->
                if (st.id == studentId) st.copy(marks = st.marks.filterNot { it.id == markId }) else st
            }
            mapOf("students" to updatedStudents.map { studentToMap(it) }, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun markAttendance(classId: String, isoDate: String, studentId: String, status: AttendanceStatus): Result<Unit> =
        mutateClass(classId) { cls ->
            val updatedAttendance = cls.attendance.toMutableMap()
            val dayMap = (updatedAttendance[isoDate] ?: emptyMap()).toMutableMap()
            dayMap[studentId] = status.wireValue
            updatedAttendance[isoDate] = dayMap
            mapOf("attendance" to updatedAttendance, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun markAllAttendance(classId: String, isoDate: String, status: AttendanceStatus): Result<Unit> =
        mutateClass(classId) { cls ->
            if (cls.students.isEmpty()) return@mutateClass null
            val updatedAttendance = cls.attendance.toMutableMap()
            val dayMap = (updatedAttendance[isoDate] ?: emptyMap()).toMutableMap()
            cls.students.forEach { dayMap[it.id] = status.wireValue }
            updatedAttendance[isoDate] = dayMap
            mapOf("attendance" to updatedAttendance, "updatedAt" to FieldValue.serverTimestamp())
        }

    override suspend fun createNotice(title: String, body: String, category: NoticeCategory, pinned: Boolean): Result<String> =
        runCatchingSafe("createNotice") {
            val masterId = activeMasterIdFlow.value
            val (ownerId, memberUids) = fetchMasterOwners(masterId)
            val uSnap = userDoc().get().await()
            val currentRole = UserRole.fromWire(uSnap.getString("role"))
            if (currentRole == UserRole.STUDENT) {
                throw IllegalStateException("Only Principals and Teachers can issue notices.")
            }
            val authorName = (uSnap.getString("displayName") ?: resolvedName()).take(80)
            val cleanTitle = title.trim().take(140)
            val cleanBody = body.trim().take(2000)
            if (cleanTitle.isEmpty() || cleanBody.isEmpty()) {
                throw IllegalArgumentException("Notice title and message are required.")
            }
            val noticeId = generateNoticeId()
            val payload = mapOf(
                "masterId" to masterId,
                "ownerId" to ownerId,
                "memberUids" to memberUids,
                "authorUid" to currentUserId,
                "authorName" to authorName,
                "authorRole" to currentRole.wireValue,
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to category.wireValue,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            noticesCol(masterId).document(noticeId).set(payload).await()
            noticeId
        }

    override suspend fun toggleNoticePin(noticeId: String, pinned: Boolean): Result<Unit> =
        runCatchingSafe("toggleNoticePin") {
            val masterId = activeMasterIdFlow.value
            noticesCol(masterId).document(noticeId).update(
                mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> =
        runCatchingSafe("deleteNotice") {
            val masterId = activeMasterIdFlow.value
            noticesCol(masterId).document(noticeId).delete().await()
        }

    override suspend fun submitComplaint(
        category: ComplaintCategory,
        subject: String,
        description: String,
        urgency: Int,
        anonymous: Boolean
    ): Result<String> = runCatchingSafe("submitComplaint") {
        val masterId = activeMasterIdFlow.value
        val (ownerId, memberUids) = fetchMasterOwners(masterId)
        val uSnap = userDoc().get().await()
        val currentRole = UserRole.fromWire(uSnap.getString("role"))
        val senderName = if (anonymous) {
            "Anonymous ${currentRole.label}"
        } else {
            (uSnap.getString("displayName") ?: resolvedName()).take(80)
        }
        val cleanSubject = subject.trim().take(140)
        val cleanDesc = description.trim().take(2000)
        if (cleanSubject.isEmpty() || cleanDesc.isEmpty()) {
            throw IllegalArgumentException("Complaint subject and details are required.")
        }
        val complaintId = generateComplaintId()
        val payload = mapOf(
            "masterId" to masterId,
            "ownerId" to ownerId,
            "memberUids" to memberUids,
            "senderUid" to currentUserId,
            "senderName" to senderName,
            "senderRole" to currentRole.wireValue,
            "category" to category.wireValue,
            "subject" to cleanSubject,
            "description" to cleanDesc,
            "urgency" to urgency.coerceIn(1, 5),
            "anonymous" to anonymous,
            "status" to ComplaintStatus.PENDING.wireValue,
            "principalReply" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        complaintsCol(masterId).document(complaintId).set(payload).await()
        complaintId
    }

    override suspend fun updateComplaintReply(complaintId: String, status: ComplaintStatus, reply: String): Result<Unit> =
        runCatchingSafe("updateComplaintReply") {
            val masterId = activeMasterIdFlow.value
            val updates = mutableMapOf<String, Any>(
                "status" to status.wireValue,
                "principalReply" to reply.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reply.isNotBlank()) {
                updates["repliedAt"] = FieldValue.serverTimestamp()
            }
            complaintsCol(masterId).document(complaintId).update(updates).await()
        }

    override suspend fun deleteComplaint(complaintId: String): Result<Unit> =
        runCatchingSafe("deleteComplaint") {
            val masterId = activeMasterIdFlow.value
            complaintsCol(masterId).document(complaintId).delete().await()
        }

    override suspend fun requestJoinMaster(targetMasterKey: String): Result<JoinMasterResult> =
        runCatchingSafe("requestJoinMaster") {
            val cleanKey = targetMasterKey.trim().uppercase(Locale.US)
            if (!cleanKey.matches(Regex("^[A-Z0-9]{6}$"))) return@runCatchingSafe JoinMasterResult.NOT_FOUND

            val targetSnap = masterDoc(cleanKey).get().await()
            if (!targetSnap.exists()) return@runCatchingSafe JoinMasterResult.NOT_FOUND

            val approvedUids = extractStringList(targetSnap.get("approvedUids"))
            PortalPreferences.saveMasterId(appContext, cleanKey)
            userDoc().update(mapOf("activeMasterId" to cleanKey, "updatedAt" to FieldValue.serverTimestamp())).await()

            if (currentUserId in approvedUids) {
                activeMasterIdFlow.value = cleanKey
                return@runCatchingSafe JoinMasterResult.ALREADY_APPROVED
            }

            masterDoc(cleanKey).update(
                mapOf(
                    "pendingRequesterUid" to currentUserId,
                    "pendingDeviceLabel" to deviceId,
                    "pendingStatus" to "pending",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            activeMasterIdFlow.value = cleanKey
            JoinMasterResult.REQUEST_SENT
        }

    override suspend fun respondToPairingRequest(approve: Boolean): Result<Unit> =
        runCatchingSafe("respondToPairingRequest") {
            val masterId = activeMasterIdFlow.value
            val masterSnap = masterDoc(masterId).get().await()
            if (!masterSnap.exists()) return@runCatchingSafe
            val requesterUid = masterSnap.getString("pendingRequesterUid") ?: return@runCatchingSafe
            val currentApproved = extractStringList(masterSnap.get("approvedUids"))

            if (approve) {
                val updatedApproved = (currentApproved + requesterUid).distinct().take(20)
                masterDoc(masterId).update(
                    mapOf(
                        "approvedUids" to updatedApproved,
                        "pendingStatus" to "approved",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val collections = listOf(classesCol(masterId), noticesCol(masterId), complaintsCol(masterId))
                collections.forEach { col ->
                    val docs = col.whereArrayContains("memberUids", currentUserId).get().await()
                    if (!docs.isEmpty) {
                        val batch = db.batch()
                        docs.documents.forEach { doc ->
                            val members = (extractStringList(doc.get("memberUids")) + requesterUid).distinct().take(20)
                            batch.update(
                                doc.reference,
                                mapOf("memberUids" to members, "updatedAt" to FieldValue.serverTimestamp())
                            )
                        }
                        batch.commit().await()
                    }
                }
            } else {
                masterDoc(masterId).update(
                    mapOf("pendingStatus" to "rejected", "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }

    override suspend fun rotateMasterKeyAfterRejection(): Result<String> =
        runCatchingSafe("rotateMasterKeyAfterRejection") {
            var newKey = generateMasterKey()
            while (masterDoc(newKey).get().await().exists()) {
                newKey = generateMasterKey()
            }
            PortalPreferences.saveMasterId(appContext, newKey)
            userDoc().update(mapOf("activeMasterId" to newKey, "updatedAt" to FieldValue.serverTimestamp())).await()
            val masterPayload = mapOf(
                "masterId" to newKey,
                "ownerId" to currentUserId,
                "approvedUids" to listOf(currentUserId),
                "pendingStatus" to "none",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            masterDoc(newKey).set(masterPayload).await()
            createInitialClass(newKey, currentUserId, listOf(currentUserId))
            activeMasterIdFlow.value = newKey
            newKey
        }

    private suspend fun fetchMasterOwners(masterId: String): Pair<String, List<String>> {
        val masterSnap = masterDoc(masterId).get().await()
        val ownerId = masterSnap.getString("ownerId") ?: currentUserId
        val memberUids = extractStringList(masterSnap.get("approvedUids")).ifEmpty { listOf(currentUserId) }
        return Pair(ownerId, memberUids.distinct().take(20))
    }

    private suspend fun createInitialClass(masterId: String, ownerId: String, memberUids: List<String>) {
        val classId = generateClassId()
        val payload = mapOf(
            "masterId" to masterId,
            "ownerId" to ownerId,
            "memberUids" to memberUids.distinct().take(20),
            "name" to "My First Class ✨",
            "sortOrder" to System.currentTimeMillis(),
            "students" to emptyList<Map<String, Any>>(),
            "attendance" to emptyMap<String, Any>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        classesCol(masterId).document(classId).set(payload).await()
    }

    private suspend fun mutateClass(classId: String, transform: (ClassRoom) -> Map<String, Any>?): Result<Unit> =
        runCatchingSafe("mutateClass($classId)") {
            writeMutex.withLock {
                val masterId = activeMasterIdFlow.value
                val ref = classesCol(masterId).document(classId)
                val snap = ref.get().await()
                val current = docToClassRoom(snap) ?: return@withLock
                val updates = transform(current) ?: return@withLock
                ref.update(updates).await()
            }
        }

    private fun docToMasterMeta(doc: DocumentSnapshot): MasterSyncMeta = MasterSyncMeta(
        masterId = doc.getString("masterId") ?: doc.id,
        ownerId = doc.getString("ownerId") ?: "",
        approvedUids = extractStringList(doc.get("approvedUids")),
        pendingRequesterUid = doc.getString("pendingRequesterUid"),
        pendingDeviceLabel = doc.getString("pendingDeviceLabel"),
        pendingStatus = doc.getString("pendingStatus") ?: "none"
    )

    private fun docToNotice(doc: DocumentSnapshot): NoticeItem? {
        if (!doc.exists()) return null
        val title = doc.getString("title") ?: return null
        val ts = (doc.get("createdAt") as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
        return NoticeItem(
            id = doc.id,
            authorUid = doc.getString("authorUid") ?: "",
            authorName = doc.getString("authorName") ?: "Teacher",
            authorRole = UserRole.fromWire(doc.getString("authorRole")),
            title = title,
            body = doc.getString("body") ?: "",
            category = NoticeCategory.fromWire(doc.getString("category")),
            pinned = doc.getBoolean("pinned") ?: false,
            createdAtMillis = ts
        )
    }

    private fun docToComplaint(doc: DocumentSnapshot): ComplaintItem? {
        if (!doc.exists()) return null
        val subject = doc.getString("subject") ?: return null
        val created = (doc.get("createdAt") as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
        val replied = (doc.get("repliedAt") as? Timestamp)?.toDate()?.time
        return ComplaintItem(
            id = doc.id,
            senderUid = doc.getString("senderUid") ?: "",
            senderName = doc.getString("senderName") ?: "User",
            senderRole = UserRole.fromWire(doc.getString("senderRole")),
            category = ComplaintCategory.fromWire(doc.getString("category")),
            subject = subject,
            description = doc.getString("description") ?: "",
            urgency = (doc.get("urgency") as? Number)?.toInt()?.coerceIn(1, 5) ?: 3,
            anonymous = doc.getBoolean("anonymous") ?: false,
            status = ComplaintStatus.fromWire(doc.getString("status")),
            principalReply = doc.getString("principalReply") ?: "",
            createdAtMillis = created,
            repliedAtMillis = replied
        )
    }

    private fun docToClassRoom(doc: DocumentSnapshot): ClassRoom? {
        if (!doc.exists()) return null
        val name = doc.getString("name") ?: return null
        val sortOrder = (doc.get("sortOrder") as? Number)?.toLong() ?: 0L
        val memberUids = extractStringList(doc.get("memberUids"))
        val rawStudents = doc.get("students") as? List<*> ?: emptyList<Any>()
        val students = rawStudents.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val id = m["id"]?.toString() ?: return@mapNotNull null
            val rollNo = m["rollNo"]?.toString() ?: ""
            val sName = m["name"]?.toString() ?: return@mapNotNull null
            val rawMarks = m["marks"] as? List<*> ?: emptyList<Any>()
            val marks = rawMarks.mapNotNull { mItem ->
                val mm = mItem as? Map<*, *> ?: return@mapNotNull null
                val markId = (mm["id"] as? Number)?.toLong() ?: 0L
                val subj = mm["subject"]?.toString() ?: return@mapNotNull null
                val obt = (mm["obtained"] as? Number)?.toDouble() ?: 0.0
                val max = (mm["max"] as? Number)?.toDouble() ?: 100.0
                ExamMark(markId, subj, obt, max)
            }
            Student(id, rollNo, sName, marks)
        }
        val rawAttendance = doc.get("attendance") as? Map<*, *> ?: emptyMap<Any, Any>()
        val attendance = buildMap<String, Map<String, String>> {
            rawAttendance.forEach { (dateKey, dayVal) ->
                val dateStr = dateKey?.toString() ?: return@forEach
                val dayMapRaw = dayVal as? Map<*, *> ?: return@forEach
                put(dateStr, buildMap {
                    dayMapRaw.forEach { (sId, stVal) ->
                        val k = sId?.toString()
                        val v = stVal?.toString()
                        if (k != null && v != null) put(k, v)
                    }
                })
            }
        }
        return ClassRoom(doc.id, name, sortOrder, sortStudentsByRollNo(students), attendance, memberUids)
    }

    private fun studentToMap(student: Student): Map<String, Any> = mapOf(
        "id" to student.id,
        "rollNo" to student.rollNo,
        "name" to student.name,
        "marks" to student.marks.map { mark ->
            mapOf("id" to mark.id, "subject" to mark.subject, "obtained" to mark.obtained, "max" to mark.max)
        }
    )

    private fun extractStringList(raw: Any?): List<String> =
        (raw as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

    private suspend inline fun <T> runCatchingSafe(tag: String, block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("FirestorePortalRepo", "$tag failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
