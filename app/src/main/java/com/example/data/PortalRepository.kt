package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.AccessGrant
import com.example.model.AttendanceStatus
import com.example.model.AuthSessionStatus
import com.example.model.ClassRoom
import com.example.model.ComplaintCategory
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.PortalConfig
import com.example.model.PortalSnapshot
import com.example.model.Student
import com.example.model.SyncStatus
import com.example.model.TeacherAttendanceRecord
import com.example.model.TeacherAttendanceStatus
import com.example.model.UserRole
import com.example.model.generateClassId
import com.example.model.generateComplaintId
import com.example.model.generateNoticeId
import com.example.model.sortStudentsByRollNo
import com.example.model.teacherAttendanceRecordId
import com.example.model.todayIsoDate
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.Locale

interface PortalRepository {
    fun observePortalSnapshot(): Flow<PortalSnapshot>
    suspend fun ensureInitialized(): Result<Unit>
    suspend fun verifyAndEnterEnd(selectedRole: UserRole, enteredCode: String): Result<Unit>
    suspend fun addTeacherGrant(name: String, gmail: String): Result<AccessGrant>
    suspend fun setGrantRevoked(code: String, revoked: Boolean): Result<Unit>
    suspend fun createClass(name: String): Result<String>
    suspend fun renameClass(classId: String, newName: String): Result<Unit>
    suspend fun deleteClass(classId: String): Result<Unit>
    suspend fun addStudent(classId: String, rollNo: String, name: String, studentEmail: String): Result<AccessGrant>
    suspend fun deleteStudent(classId: String, studentId: String): Result<Unit>
    suspend fun addExamMark(classId: String, studentId: String, subject: String, obtained: Double, max: Double): Result<Unit>
    suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit>
    suspend fun markAttendance(classId: String, isoDate: String, studentId: String, status: AttendanceStatus): Result<Unit>
    suspend fun markAllAttendance(classId: String, isoDate: String, status: AttendanceStatus): Result<Unit>
    suspend fun submitTeacherAttendance(
        status: TeacherAttendanceStatus,
        note: String,
        isoDate: String = todayIsoDate()
    ): Result<Unit>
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
    suspend fun importFromWebRtdb(rtdbKey: String): Result<Int>
    suspend fun pushToWebRtdb(rtdbKey: String, classes: List<ClassRoom>): Result<Unit>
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
    private val writeMutex = Mutex()
    private val schoolCode = PortalConfig.SCHOOL_MASTER_CODE
    private val normalizedEmail = PortalConfig.normalizeEmail(userEmail)
    private val isPrincipal = PortalConfig.isHardcodedPrincipal(normalizedEmail)

    private fun userDoc() = db.collection("users").document(currentUserId)
    private fun grantDoc(code: String) = db.collection("accessGrants").document(code)
    private fun grantsCol() = db.collection("accessGrants")
    private fun masterDoc() = db.collection("masterProfiles").document(schoolCode)
    private fun classesCol() = masterDoc().collection("classes")
    private fun teacherAttendanceCol() = masterDoc().collection("teacherAttendance")
    private fun noticesCol() = masterDoc().collection("notices")
    private fun complaintsCol() = masterDoc().collection("complaints")

    private fun resolvedName(): String {
        val raw = userDisplayName.trim().ifBlank {
            normalizedEmail.substringBefore("@").ifBlank { if (isPrincipal) "Principal" else "User" }
        }
        return raw.take(80)
    }

    override suspend fun ensureInitialized(): Result<Unit> = runCatchingSafe("ensureInitialized") {
        require(normalizedEmail.isNotBlank()) { "A verified Gmail account is required." }

        if (isPrincipal) {
            val savedCode = PortalPreferences.loadVerifiedCode(appContext, normalizedEmail)
            if (savedCode == schoolCode) {
                bootstrapPrincipalDocuments()
                return@runCatchingSafe
            }
            val uSnap = userDoc().get().await()
            if (uSnap.exists() && uSnap.getString("assignedCode") == schoolCode && uSnap.getString("role") == UserRole.PRINCIPAL.wireValue) {
                PortalPreferences.saveVerifiedCode(appContext, normalizedEmail, schoolCode)
                bootstrapPrincipalDocuments()
            }
            return@runCatchingSafe
        }

        // For Teachers and Students: check if they already bound a valid, non-revoked 6-digit code
        val uSnap = try {
            userDoc().get().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$currentUserId")
            throw e
        }

        val existingCode = uSnap.getString("assignedCode")?.trim()
            ?: PortalPreferences.loadVerifiedCode(appContext, normalizedEmail)

        if (existingCode != null && PortalConfig.isValidSixDigitCode(existingCode)) {
            try {
                val gSnap = grantDoc(existingCode).get().await()
                if (gSnap.exists()) {
                    val gEmail = PortalConfig.normalizeEmail(gSnap.getString("email"))
                    val revoked = gSnap.getBoolean("revoked") ?: false
                    if (gEmail == normalizedEmail && !revoked) {
                        PortalPreferences.saveVerifiedCode(appContext, normalizedEmail, existingCode)
                        if (gSnap.getString("boundUid") != currentUserId) {
                            grantDoc(existingCode).update(
                                mapOf("boundUid" to currentUserId, "updatedAt" to FieldValue.serverTimestamp())
                            ).await()
                        }
                        if (!uSnap.exists()) {
                            val roleWire = UserRole.fromWire(gSnap.getString("role")).wireValue
                            val gName = gSnap.getString("displayName")?.takeIf { it.isNotBlank() } ?: resolvedName()
                            userDoc().set(
                                mapOf(
                                    "userId" to currentUserId,
                                    "activeMasterId" to schoolCode,
                                    "assignedCode" to existingCode,
                                    "deviceId" to deviceId,
                                    "role" to roleWire,
                                    "displayName" to gName.take(80),
                                    "email" to normalizedEmail.take(160),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
            } catch (_: Exception) {
                // Leave user on Needs Verification screen cleanly
            }
        }
    }

    override suspend fun verifyAndEnterEnd(selectedRole: UserRole, enteredCode: String): Result<Unit> =
        runCatchingSafe("verifyAndEnterEnd") {
            require(normalizedEmail.isNotBlank()) { "Sign in with Google first." }
            val cleanCode = enteredCode.trim()
            require(PortalConfig.isValidSixDigitCode(cleanCode)) {
                "Enter a valid 6-digit numeric Master ID code."
            }

            if (selectedRole == UserRole.PRINCIPAL) {
                if (!isPrincipal) {
                    throw IllegalStateException(
                        "Only the hardcoded Principal Gmail (${PortalConfig.HARDCODED_PRINCIPAL_EMAIL}) can sign in to the Principal End."
                    )
                }
                if (cleanCode != schoolCode) {
                    throw IllegalArgumentException(
                        "Incorrect 6-digit Principal Code for $normalizedEmail. Your 1:1 Principal Code is $schoolCode."
                    )
                }
                bootstrapPrincipalDocuments()
                PortalPreferences.saveSelectedEnd(appContext, UserRole.PRINCIPAL)
                PortalPreferences.saveVerifiedCode(appContext, normalizedEmail, schoolCode)
                return@runCatchingSafe
            }

            // Non-Principal or Teacher/Student verification requires BOTH matching Gmail and active 6-digit ID
            val gSnap = try {
                grantDoc(cleanCode).get().await()
            } catch (e: Exception) {
                throw IllegalStateException(
                    "Code $cleanCode was not found or is not issued for $normalizedEmail. Ask your ${if (selectedRole == UserRole.TEACHER) "Principal" else "Teacher"} to issue your ID."
                )
            }

            if (!gSnap.exists()) {
                throw IllegalArgumentException("6-digit ID $cleanCode does not exist.")
            }

            val grant = docToAccessGrant(gSnap)
                ?: throw IllegalStateException("Invalid ID record.")

            if (grant.email != normalizedEmail) {
                throw IllegalStateException(
                    "ID $cleanCode is linked to another Gmail address, not $normalizedEmail."
                )
            }
            if (grant.role != selectedRole) {
                throw IllegalStateException(
                    "ID $cleanCode is issued for ${grant.role.badgeTitle}, not ${selectedRole.badgeTitle}."
                )
            }
            if (grant.revoked) {
                throw IllegalStateException(
                    "Access Denied: ID $cleanCode has been revoked by the Principal."
                )
            }

            if (grant.boundUid != currentUserId) {
                grantDoc(cleanCode).update(
                    mapOf("boundUid" to currentUserId, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }

            val finalName = grant.displayName.ifBlank { resolvedName() }.take(80)
            val userSnap = userDoc().get().await()
            if (!userSnap.exists()) {
                userDoc().set(
                    mapOf(
                        "userId" to currentUserId,
                        "activeMasterId" to grant.schoolCode,
                        "assignedCode" to cleanCode,
                        "deviceId" to deviceId,
                        "role" to grant.role.wireValue,
                        "displayName" to finalName,
                        "email" to normalizedEmail.take(160),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDoc().update(
                    mapOf(
                        "activeMasterId" to grant.schoolCode,
                        "assignedCode" to cleanCode,
                        "deviceId" to deviceId,
                        "role" to grant.role.wireValue,
                        "displayName" to finalName,
                        "email" to normalizedEmail.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            PortalPreferences.saveSelectedEnd(appContext, grant.role)
            PortalPreferences.saveVerifiedCode(appContext, normalizedEmail, cleanCode)
        }

    private suspend fun bootstrapPrincipalDocuments() {
        val cleanName = resolvedName()
        val mSnap = masterDoc().get().await()
        if (!mSnap.exists()) {
            masterDoc().set(
                mapOf(
                    "masterId" to schoolCode,
                    "ownerId" to currentUserId,
                    "ownerEmail" to normalizedEmail.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (mSnap.getString("ownerId") != currentUserId) {
            masterDoc().update(
                mapOf("ownerId" to currentUserId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

        val gSnap = grantDoc(schoolCode).get().await()
        if (!gSnap.exists()) {
            grantDoc(schoolCode).set(
                mapOf(
                    "code" to schoolCode,
                    "schoolCode" to schoolCode,
                    "email" to normalizedEmail.take(160),
                    "displayName" to cleanName,
                    "role" to UserRole.PRINCIPAL.wireValue,
                    "rollNo" to "",
                    "classId" to "",
                    "className" to "",
                    "issuedByUid" to currentUserId,
                    "issuedByEmail" to normalizedEmail.take(160),
                    "boundUid" to currentUserId,
                    "revoked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val uSnap = userDoc().get().await()
        if (!uSnap.exists()) {
            userDoc().set(
                mapOf(
                    "userId" to currentUserId,
                    "activeMasterId" to schoolCode,
                    "assignedCode" to schoolCode,
                    "deviceId" to deviceId,
                    "role" to UserRole.PRINCIPAL.wireValue,
                    "displayName" to cleanName,
                    "email" to normalizedEmail.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            userDoc().update(
                mapOf(
                    "activeMasterId" to schoolCode,
                    "assignedCode" to schoolCode,
                    "deviceId" to deviceId,
                    "role" to UserRole.PRINCIPAL.wireValue,
                    "displayName" to cleanName,
                    "email" to normalizedEmail.take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePortalSnapshot(): Flow<PortalSnapshot> {
        return userDoc().snapshots(MetadataChanges.INCLUDE).flatMapLatest { userSnap ->
            if (!userSnap.exists()) {
                return@flatMapLatest flowOf(
                    PortalSnapshot(
                        masterId = schoolCode,
                        assignedCode = "",
                        deviceId = deviceId,
                        sessionStatus = AuthSessionStatus.NEEDS_VERIFICATION,
                        syncStatus = SyncStatus.SYNCED,
                        currentUserId = currentUserId,
                        userEmail = normalizedEmail.ifBlank { userEmail },
                        displayName = resolvedName(),
                        activeRole = if (isPrincipal) UserRole.PRINCIPAL else PortalPreferences.loadSelectedEnd(appContext)
                    )
                )
            }

            val assignedCode = userSnap.getString("assignedCode").orEmpty().trim()
            val roleFromUser = UserRole.fromWire(userSnap.getString("role"))
            val displayName = userSnap.getString("displayName")?.takeIf { it.isNotBlank() } ?: resolvedName()

            if (!PortalConfig.isValidSixDigitCode(assignedCode)) {
                return@flatMapLatest flowOf(
                    PortalSnapshot(
                        masterId = schoolCode,
                        assignedCode = "",
                        deviceId = deviceId,
                        sessionStatus = AuthSessionStatus.NEEDS_VERIFICATION,
                        syncStatus = SyncStatus.SYNCED,
                        currentUserId = currentUserId,
                        userEmail = normalizedEmail,
                        displayName = displayName,
                        activeRole = roleFromUser
                    )
                )
            }

            grantDoc(assignedCode).snapshots(MetadataChanges.INCLUDE).flatMapLatest { myGrantSnap ->
                val myGrant = docToAccessGrant(myGrantSnap)
                val isRevoked = !isPrincipal && (myGrant == null || myGrant.revoked || myGrant.email != normalizedEmail)

                if (isRevoked) {
                    return@flatMapLatest flowOf(
                        PortalSnapshot(
                            masterId = schoolCode,
                            assignedCode = assignedCode,
                            deviceId = deviceId,
                            sessionStatus = AuthSessionStatus.REVOKED,
                            myGrant = myGrant,
                            syncStatus = SyncStatus.SYNCED,
                            currentUserId = currentUserId,
                            userEmail = normalizedEmail,
                            displayName = displayName,
                            activeRole = roleFromUser
                        )
                    )
                }

                val effectiveRole = if (isPrincipal) UserRole.PRINCIPAL else (myGrant?.role ?: roleFromUser)

                val classesFlow = classesCol()
                    .snapshots(MetadataChanges.INCLUDE)
                    .map { snap ->
                        val list = snap.documents.mapNotNull { docToClassRoom(it) }.sortedBy { it.sortOrder }
                        Pair(list, snap.metadata.hasPendingWrites())
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        handleFirestoreError(e, OperationType.LIST, "masterProfiles/$schoolCode/classes")
                        throw e
                    }

                val noticesFlow = noticesCol()
                    .snapshots(MetadataChanges.INCLUDE)
                    .map { snap ->
                        snap.documents.mapNotNull { docToNotice(it) }
                            .sortedWith(compareByDescending<NoticeItem> { it.pinned }.thenByDescending { it.createdAtMillis })
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        handleFirestoreError(e, OperationType.LIST, "masterProfiles/$schoolCode/notices")
                        throw e
                    }

                val complaintsQuery = if (effectiveRole == UserRole.PRINCIPAL) {
                    complaintsCol()
                } else {
                    complaintsCol().whereEqualTo("senderUid", currentUserId)
                }
                val complaintsFlow = complaintsQuery
                    .snapshots(MetadataChanges.INCLUDE)
                    .map { snap ->
                        snap.documents.mapNotNull { docToComplaint(it) }
                            .sortedByDescending { it.createdAtMillis }
                    }
                    .catch { e ->
                        if (e is CancellationException) throw e
                        handleFirestoreError(e, OperationType.LIST, "masterProfiles/$schoolCode/complaints")
                        throw e
                    }

                val grantsFlow = when (effectiveRole) {
                    UserRole.PRINCIPAL -> grantsCol()
                        .whereEqualTo("schoolCode", schoolCode)
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { snap -> snap.documents.mapNotNull { docToAccessGrant(it) } }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(emptyList())
                        }
                    UserRole.TEACHER -> grantsCol()
                        .whereEqualTo("issuedByEmail", normalizedEmail)
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { snap -> snap.documents.mapNotNull { docToAccessGrant(it) } }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(emptyList())
                        }
                    UserRole.STUDENT -> flowOf(listOfNotNull(myGrant))
                }

                val teacherAttendanceFlow = when (effectiveRole) {
                    UserRole.PRINCIPAL -> teacherAttendanceCol()
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { snap ->
                            snap.documents.mapNotNull { docToTeacherAttendance(it) }
                                .sortedWith(
                                    compareByDescending<TeacherAttendanceRecord> { it.isoDate }
                                        .thenByDescending { it.updatedAtMillis }
                                )
                        }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(emptyList())
                        }
                    UserRole.TEACHER -> teacherAttendanceCol()
                        .whereEqualTo("teacherUid", currentUserId)
                        .snapshots(MetadataChanges.INCLUDE)
                        .map { snap ->
                            snap.documents.mapNotNull { docToTeacherAttendance(it) }
                                .sortedWith(
                                    compareByDescending<TeacherAttendanceRecord> { it.isoDate }
                                        .thenByDescending { it.updatedAtMillis }
                                )
                        }
                        .catch { e ->
                            if (e is CancellationException) throw e
                            emit(emptyList())
                        }
                    UserRole.STUDENT -> flowOf(emptyList())
                }

                combine(
                    classesFlow,
                    noticesFlow,
                    complaintsFlow,
                    grantsFlow,
                    teacherAttendanceFlow
                ) { classesPair, notices, complaints, grants, teacherAtt ->
                    PortalSnapshot(
                        masterId = schoolCode,
                        assignedCode = assignedCode,
                        deviceId = deviceId,
                        sessionStatus = AuthSessionStatus.ACTIVE,
                        classes = classesPair.first,
                        teacherAttendance = teacherAtt,
                        notices = notices,
                        complaints = complaints,
                        accessGrants = grants.sortedWith(
                            compareBy<AccessGrant> { it.role.ordinal }
                                .thenBy { it.revoked }
                                .thenBy { it.displayName.lowercase(Locale.US) }
                        ),
                        myGrant = myGrant,
                        syncStatus = if (classesPair.second) SyncStatus.CONNECTING else SyncStatus.SYNCED,
                        currentUserId = currentUserId,
                        userEmail = normalizedEmail,
                        displayName = displayName,
                        activeRole = effectiveRole
                    )
                }
            }
        }.catch { e ->
            if (e is CancellationException) throw e
            throw e
        }
    }

    override suspend fun addTeacherGrant(name: String, gmail: String): Result<AccessGrant> =
        runCatchingSafe("addTeacherGrant") {
            require(isPrincipal) { "Only the Principal can issue Teacher IDs." }
            val cleanName = name.trim().take(80)
            val cleanEmail = PortalConfig.normalizeEmail(gmail)
            require(cleanName.isNotEmpty()) { "Teacher full name is required." }
            require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter a valid Gmail address." }
            require(!PortalConfig.isHardcodedPrincipal(cleanEmail)) { "Principal already holds Master Code $schoolCode." }

            val teacherCode = PortalConfig.deterministicSixDigitCode(cleanEmail)
            val existing = grantDoc(teacherCode).get().await()
            if (!existing.exists()) {
                grantDoc(teacherCode).set(
                    mapOf(
                        "code" to teacherCode,
                        "schoolCode" to schoolCode,
                        "email" to cleanEmail.take(160),
                        "displayName" to cleanName,
                        "role" to UserRole.TEACHER.wireValue,
                        "rollNo" to "",
                        "classId" to "",
                        "className" to "",
                        "issuedByUid" to currentUserId,
                        "issuedByEmail" to normalizedEmail.take(160),
                        "boundUid" to "",
                        "revoked" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                grantDoc(teacherCode).update(
                    mapOf(
                        "displayName" to cleanName,
                        "revoked" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            AccessGrant(
                code = teacherCode,
                schoolCode = schoolCode,
                email = cleanEmail,
                displayName = cleanName,
                role = UserRole.TEACHER,
                issuedByUid = currentUserId,
                issuedByEmail = normalizedEmail,
                revoked = false
            )
        }

    override suspend fun setGrantRevoked(code: String, revoked: Boolean): Result<Unit> =
        runCatchingSafe("setGrantRevoked") {
            require(isPrincipal) { "Only the Principal can revoke or reinstate IDs." }
            require(code != schoolCode) { "Cannot revoke the Principal Master ID." }
            grantDoc(code).update(
                mapOf(
                    "revoked" to revoked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun createClass(name: String): Result<String> = runCatchingSafe("createClass") {
        require(!isPrincipal) { "Only Class Teachers can create classes." }
        val ownerId = fetchOwnerId()
        val uSnap = userDoc().get().await()
        val tName = (uSnap.getString("displayName") ?: resolvedName()).take(80)
        val classId = generateClassId()
        val cleanName = name.trim().ifBlank { "New Class 📚" }.take(100)
        val payload = mapOf(
            "masterId" to schoolCode,
            "ownerId" to ownerId,
            "teacherUid" to currentUserId,
            "teacherName" to tName,
            "teacherEmail" to normalizedEmail.take(160),
            "name" to cleanName,
            "sortOrder" to System.currentTimeMillis(),
            "students" to emptyList<Map<String, Any>>(),
            "attendance" to emptyMap<String, Any>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        classesCol().document(classId).set(payload).await()
        classId
    }

    override suspend fun renameClass(classId: String, newName: String): Result<Unit> = runCatchingSafe("renameClass") {
        require(!isPrincipal) { "Only Class Teachers can rename classes." }
        val clean = newName.trim().take(100)
        if (clean.isEmpty()) return@runCatchingSafe
        classesCol().document(classId).update(
            mapOf("name" to clean, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    override suspend fun deleteClass(classId: String): Result<Unit> = runCatchingSafe("deleteClass") {
        classesCol().document(classId).delete().await()
    }

    override suspend fun addStudent(
        classId: String,
        rollNo: String,
        name: String,
        studentEmail: String
    ): Result<AccessGrant> = runCatchingSafe("addStudent") {
        require(!isPrincipal) { "Only Class Teachers add students to class rosters." }
        val cleanRoll = rollNo.trim().take(20)
        val cleanName = name.trim().take(80)
        val cleanEmail = PortalConfig.normalizeEmail(studentEmail)
        require(cleanRoll.isNotEmpty()) { "Roll No. is required." }
        require(cleanName.isNotEmpty()) { "Student name is required." }
        require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Enter student's valid Gmail address." }
        require(!PortalConfig.isHardcodedPrincipal(cleanEmail)) { "Cannot register Principal Gmail as a student." }

        val studentCode = PortalConfig.deterministicSixDigitCode(cleanEmail)
        var resolvedClassName = ""

        mutateClass(classId) { cls ->
            resolvedClassName = cls.name
            val existingByCode = cls.students.firstOrNull { it.studentCode == studentCode || it.email.equals(cleanEmail, ignoreCase = true) }
            val updatedList = if (existingByCode != null) {
                cls.students.map { st ->
                    if (st.id == existingByCode.id) {
                        st.copy(rollNo = cleanRoll, name = cleanName, email = cleanEmail, studentCode = studentCode)
                    } else st
                }
            } else {
                cls.students + Student(
                    id = System.currentTimeMillis().toString(),
                    rollNo = cleanRoll,
                    name = cleanName,
                    email = cleanEmail,
                    studentCode = studentCode
                )
            }
            val sorted = sortStudentsByRollNo(updatedList)
            mapOf("students" to sorted.map { studentToMap(it) }, "updatedAt" to FieldValue.serverTimestamp())
        }.getOrThrow()

        val existingGrant = grantDoc(studentCode).get().await()
        if (!existingGrant.exists()) {
            grantDoc(studentCode).set(
                mapOf(
                    "code" to studentCode,
                    "schoolCode" to schoolCode,
                    "email" to cleanEmail.take(160),
                    "displayName" to cleanName,
                    "role" to UserRole.STUDENT.wireValue,
                    "rollNo" to cleanRoll,
                    "classId" to classId,
                    "className" to resolvedClassName.take(100),
                    "issuedByUid" to currentUserId,
                    "issuedByEmail" to normalizedEmail.take(160),
                    "boundUid" to "",
                    "revoked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val prevRevoked = existingGrant.getBoolean("revoked") ?: false
            if (!prevRevoked || isPrincipal) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "rollNo" to cleanRoll,
                    "classId" to classId,
                    "className" to resolvedClassName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isPrincipal) updates["revoked"] = false
                grantDoc(studentCode).update(updates).await()
            }
        }

        AccessGrant(
            code = studentCode,
            schoolCode = schoolCode,
            email = cleanEmail,
            displayName = cleanName,
            role = UserRole.STUDENT,
            rollNo = cleanRoll,
            classId = classId,
            className = resolvedClassName,
            issuedByUid = currentUserId,
            issuedByEmail = normalizedEmail,
            revoked = false
        )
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

    override suspend fun submitTeacherAttendance(
        status: TeacherAttendanceStatus,
        note: String,
        isoDate: String
    ): Result<Unit> = runCatchingSafe("submitTeacherAttendance") {
        require(!isPrincipal) { "Teacher self-attendance is submitted by active Teachers." }
        require(normalizedEmail.isNotBlank()) { "Verified Gmail required." }
        val uSnap = userDoc().get().await()
        val role = UserRole.fromWire(uSnap.getString("role"))
        require(role == UserRole.TEACHER) { "Only active Teachers can submit Teacher Attendance." }
        val teacherCode = uSnap.getString("assignedCode")?.takeIf { PortalConfig.isValidSixDigitCode(it) }
            ?: PortalConfig.deterministicSixDigitCode(normalizedEmail)
        val teacherName = (uSnap.getString("displayName") ?: resolvedName()).take(80)
        val ownerId = fetchOwnerId()
        val cleanNote = note.trim().take(300)
        val recordId = teacherAttendanceRecordId(isoDate, currentUserId)
        val ref = teacherAttendanceCol().document(recordId)
        val existingSnap = ref.get().await()
        if (!existingSnap.exists()) {
            ref.set(
                mapOf(
                    "masterId" to schoolCode,
                    "ownerId" to ownerId,
                    "teacherUid" to currentUserId,
                    "teacherName" to teacherName,
                    "teacherEmail" to normalizedEmail.take(160),
                    "teacherCode" to teacherCode,
                    "isoDate" to isoDate,
                    "status" to status.wireValue,
                    "note" to cleanNote,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.update(
                mapOf(
                    "status" to status.wireValue,
                    "note" to cleanNote,
                    "teacherName" to teacherName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override suspend fun createNotice(title: String, body: String, category: NoticeCategory, pinned: Boolean): Result<String> =
        runCatchingSafe("createNotice") {
            val ownerId = fetchOwnerId()
            val uSnap = userDoc().get().await()
            val currentRole = if (isPrincipal) UserRole.PRINCIPAL else UserRole.fromWire(uSnap.getString("role"))
            if (currentRole == UserRole.STUDENT) {
                throw IllegalStateException("Only Principals and Teachers can issue notices.")
            }
            val authorName = (uSnap.getString("displayName") ?: resolvedName()).take(80)
            val cleanTitle = title.trim().take(140)
            val cleanBody = body.trim().take(2000)
            require(cleanTitle.isNotEmpty() && cleanBody.isNotEmpty()) { "Notice title and message are required." }
            val noticeId = generateNoticeId()
            val payload = mapOf(
                "masterId" to schoolCode,
                "ownerId" to ownerId,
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
            noticesCol().document(noticeId).set(payload).await()
            noticeId
        }

    override suspend fun toggleNoticePin(noticeId: String, pinned: Boolean): Result<Unit> =
        runCatchingSafe("toggleNoticePin") {
            noticesCol().document(noticeId).update(
                mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    override suspend fun deleteNotice(noticeId: String): Result<Unit> =
        runCatchingSafe("deleteNotice") {
            noticesCol().document(noticeId).delete().await()
        }

    override suspend fun submitComplaint(
        category: ComplaintCategory,
        subject: String,
        description: String,
        urgency: Int,
        anonymous: Boolean
    ): Result<String> = runCatchingSafe("submitComplaint") {
        val ownerId = fetchOwnerId()
        val uSnap = userDoc().get().await()
        val currentRole = if (isPrincipal) UserRole.PRINCIPAL else UserRole.fromWire(uSnap.getString("role"))
        val senderName = if (anonymous) {
            "Anonymous ${currentRole.label}"
        } else {
            (uSnap.getString("displayName") ?: resolvedName()).take(80)
        }
        val cleanSubject = subject.trim().take(140)
        val cleanDesc = description.trim().take(2000)
        require(cleanSubject.isNotEmpty() && cleanDesc.isNotEmpty()) { "Complaint subject and details are required." }
        val complaintId = generateComplaintId()
        val payload = mapOf(
            "masterId" to schoolCode,
            "ownerId" to ownerId,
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
        complaintsCol().document(complaintId).set(payload).await()
        complaintId
    }

    override suspend fun updateComplaintReply(complaintId: String, status: ComplaintStatus, reply: String): Result<Unit> =
        runCatchingSafe("updateComplaintReply") {
            val updates = mutableMapOf<String, Any>(
                "status" to status.wireValue,
                "principalReply" to reply.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reply.isNotBlank()) {
                updates["repliedAt"] = FieldValue.serverTimestamp()
            }
            complaintsCol().document(complaintId).update(updates).await()
        }

    override suspend fun deleteComplaint(complaintId: String): Result<Unit> =
        runCatchingSafe("deleteComplaint") {
            complaintsCol().document(complaintId).delete().await()
        }

    override suspend fun importFromWebRtdb(rtdbKey: String): Result<Int> =
        runCatchingSafe("importFromWebRtdb") {
            require(isPrincipal) { "Only Principal can run legacy RTDB import." }
            val imported = WebRtdbBridge.pullClasses(rtdbKey).getOrThrow()
            if (imported.isEmpty()) return@runCatchingSafe 0
            val ownerId = fetchOwnerId()
            imported.forEach { cls ->
                val safeId = cls.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { generateClassId() }
                classesCol().document(safeId).set(
                    mapOf(
                        "masterId" to schoolCode,
                        "ownerId" to ownerId,
                        "name" to cls.name.take(100),
                        "sortOrder" to cls.sortOrder,
                        "students" to cls.students.map { studentToMap(it) },
                        "attendance" to cls.attendance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            PortalPreferences.saveRtdbSyncKey(appContext, rtdbKey)
            imported.size
        }

    override suspend fun pushToWebRtdb(rtdbKey: String, classes: List<ClassRoom>): Result<Unit> =
        runCatchingSafe("pushToWebRtdb") {
            require(isPrincipal) { "Only Principal can push to legacy RTDB key." }
            WebRtdbBridge.pushClasses(rtdbKey, classes).getOrThrow()
            PortalPreferences.saveRtdbSyncKey(appContext, rtdbKey)
        }

    private suspend fun fetchOwnerId(): String {
        val mSnap = masterDoc().get().await()
        return mSnap.getString("ownerId")?.takeIf { it.isNotBlank() } ?: currentUserId
    }

    private suspend fun mutateClass(classId: String, transform: (ClassRoom) -> Map<String, Any>?): Result<Unit> =
        runCatchingSafe("mutateClass($classId)") {
            require(!isPrincipal) { "Only Class Teachers can update class rosters, marks, or student attendance." }
            writeMutex.withLock {
                val ref = classesCol().document(classId)
                val snap = ref.get().await()
                val current = docToClassRoom(snap) ?: return@withLock
                val updates = transform(current) ?: return@withLock
                ref.update(updates).await()
            }
        }

    private fun docToAccessGrant(doc: DocumentSnapshot): AccessGrant? {
        if (!doc.exists()) return null
        val email = PortalConfig.normalizeEmail(doc.getString("email"))
        if (email.isEmpty()) return null
        val ts = (doc.get("createdAt") as? Timestamp)?.toDate()?.time ?: 0L
        return AccessGrant(
            code = doc.getString("code") ?: doc.id,
            schoolCode = doc.getString("schoolCode") ?: schoolCode,
            email = email,
            displayName = doc.getString("displayName") ?: email.substringBefore("@"),
            role = UserRole.fromWire(doc.getString("role")),
            rollNo = doc.getString("rollNo") ?: "",
            classId = doc.getString("classId") ?: "",
            className = doc.getString("className") ?: "",
            issuedByUid = doc.getString("issuedByUid") ?: "",
            issuedByEmail = PortalConfig.normalizeEmail(doc.getString("issuedByEmail")),
            boundUid = doc.getString("boundUid") ?: "",
            revoked = doc.getBoolean("revoked") ?: false,
            createdAtMillis = ts
        )
    }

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
        val rawStudents = doc.get("students") as? List<*> ?: emptyList<Any>()
        val students = rawStudents.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val id = m["id"]?.toString() ?: return@mapNotNull null
            val rollNo = m["rollNo"]?.toString() ?: ""
            val sName = m["name"]?.toString() ?: return@mapNotNull null
            val sEmail = PortalConfig.normalizeEmail(m["email"]?.toString())
            val sCode = m["studentCode"]?.toString() ?: if (sEmail.isNotEmpty()) PortalConfig.deterministicSixDigitCode(sEmail) else ""
            val rawMarks = m["marks"] as? List<*> ?: emptyList<Any>()
            val marks = rawMarks.mapNotNull { mItem ->
                val mm = mItem as? Map<*, *> ?: return@mapNotNull null
                val markId = (mm["id"] as? Number)?.toLong() ?: 0L
                val subj = mm["subject"]?.toString() ?: return@mapNotNull null
                val obt = (mm["obtained"] as? Number)?.toDouble() ?: 0.0
                val max = (mm["max"] as? Number)?.toDouble() ?: 100.0
                ExamMark(markId, subj, obt, max)
            }
            Student(id, rollNo, sName, sEmail, sCode, marks)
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
        val teacherUid = doc.getString("teacherUid") ?: ""
        val teacherName = doc.getString("teacherName") ?: ""
        val teacherEmail = PortalConfig.normalizeEmail(doc.getString("teacherEmail"))
        return ClassRoom(
            id = doc.id,
            name = name,
            sortOrder = sortOrder,
            students = sortStudentsByRollNo(students),
            attendance = attendance,
            teacherUid = teacherUid,
            teacherName = teacherName,
            teacherEmail = teacherEmail
        )
    }

    private fun docToTeacherAttendance(doc: DocumentSnapshot): TeacherAttendanceRecord? {
        if (!doc.exists()) return null
        val teacherUid = doc.getString("teacherUid") ?: return null
        val isoDate = doc.getString("isoDate") ?: return null
        val status = TeacherAttendanceStatus.fromWire(doc.getString("status")) ?: return null
        val ts = (doc.get("updatedAt") as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
        return TeacherAttendanceRecord(
            id = doc.id,
            schoolCode = doc.getString("masterId") ?: schoolCode,
            teacherUid = teacherUid,
            teacherName = doc.getString("teacherName") ?: "Teacher",
            teacherEmail = PortalConfig.normalizeEmail(doc.getString("teacherEmail")),
            teacherCode = doc.getString("teacherCode") ?: "",
            isoDate = isoDate,
            status = status,
            note = doc.getString("note") ?: "",
            updatedAtMillis = ts
        )
    }

    private fun studentToMap(student: Student): Map<String, Any> = mapOf(
        "id" to student.id,
        "rollNo" to student.rollNo,
        "name" to student.name,
        "email" to student.email,
        "studentCode" to student.studentCode,
        "marks" to student.marks.map { mark ->
            mapOf("id" to mark.id, "subject" to mark.subject, "obtained" to mark.obtained, "max" to mark.max)
        }
    )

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
