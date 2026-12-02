package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.R
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.ExamMark
import com.example.model.MasterSyncMeta
import com.example.model.PortalSnapshot
import com.example.model.Student
import com.example.model.SyncStatus
import com.example.model.generateClassId
import com.example.model.generateDeviceLabel
import com.example.model.generateMasterKey
import com.example.model.sortStudentsByRollNo
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Firebase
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
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class JoinMasterResult {
    NOT_FOUND,
    ALREADY_APPROVED,
    REQUEST_SENT,
    SWITCHED_OFFLINE
}

object PortalPreferences {
    private const val PREF_NAME = "smart_teacher_prefs"
    private const val KEY_DEVICE_ID = "teacher_device_id"
    private const val KEY_MASTER_ID = "teacher_master_id"
    private const val KEY_THEME_INDEX = "teacher-theme"
    private const val KEY_OFFLINE_PREFIX = "offline_master_"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getOrCreateDeviceId(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = generateDeviceLabel()
        sp.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getOrCreateMasterId(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_MASTER_ID, null)?.uppercase(Locale.US)
        if (existing != null && existing.matches(Regex("^[A-Z0-9]{6}$"))) return existing
        val created = generateMasterKey()
        sp.edit().putString(KEY_MASTER_ID, created).apply()
        return created
    }

    fun saveMasterId(context: Context, masterId: String) {
        prefs(context).edit().putString(KEY_MASTER_ID, masterId.uppercase(Locale.US)).apply()
    }

    fun loadThemeMode(context: Context): AppThemeMode {
        val idx = prefs(context).getInt(KEY_THEME_INDEX, 0)
        return AppThemeMode.entries.getOrElse(idx) { AppThemeMode.LIGHT }
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putInt(KEY_THEME_INDEX, mode.ordinal).apply()
    }

    fun offlineKey(masterId: String): String = "$KEY_OFFLINE_PREFIX${masterId.uppercase(Locale.US)}"
}

interface PortalRepository {
    fun observePortalSnapshot(): Flow<PortalSnapshot>
    suspend fun ensureInitialized(): Result<Unit>
    suspend fun createClass(name: String): Result<String>
    suspend fun renameClass(classId: String, newName: String): Result<Unit>
    suspend fun deleteClass(classId: String): Result<Unit>
    suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit>
    suspend fun deleteStudent(classId: String, studentId: String): Result<Unit>
    suspend fun addExamMark(classId: String, studentId: String, subject: String, obtained: Double, max: Double): Result<Unit>
    suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit>
    suspend fun markAttendance(classId: String, isoDate: String, studentId: String, status: AttendanceStatus): Result<Unit>
    suspend fun markAllAttendance(classId: String, isoDate: String, status: AttendanceStatus): Result<Unit>
    suspend fun requestJoinMaster(targetMasterKey: String): Result<JoinMasterResult>
    suspend fun respondToPairingRequest(approve: Boolean): Result<Unit>
    suspend fun rotateMasterKeyAfterRejection(): Result<String>
}

class FirestorePortalRepository(
    context: Context,
    private val currentUserId: String,
    private val userEmail: String?
) : PortalRepository {

    private val appContext = context.applicationContext
    private val db = Firebase.firestore(appContext.getString(R.string.firestore_database_id))
    private val deviceId = PortalPreferences.getOrCreateDeviceId(appContext)
    private val activeMasterIdFlow = MutableStateFlow(PortalPreferences.getOrCreateMasterId(appContext))
    private val writeMutex = Mutex()

    private fun userDoc() = db.collection("users").document(currentUserId)
    private fun masterDoc(masterId: String) = db.collection("masterProfiles").document(masterId)
    private fun classesCol(masterId: String) = masterDoc(masterId).collection("classes")

    override suspend fun ensureInitialized(): Result<Unit> = runCatchingSafe("ensureInitialized") {
        val userSnap = try {
            userDoc().get().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$currentUserId")
            throw e
        }

        val resolvedMasterId: String
        if (!userSnap.exists()) {
            var candidate = PortalPreferences.getOrCreateMasterId(appContext)
            // Ensure candidate Master Key isn't already owned by another user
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
            if (savedMaster != null && savedMaster.matches(Regex("^[A-Z0-9]{6}$"))) {
                resolvedMasterId = savedMaster
            } else {
                resolvedMasterId = generateMasterKey()
                userDoc().update(
                    mapOf(
                        "activeMasterId" to resolvedMasterId,
                        "deviceId" to deviceId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            PortalPreferences.saveMasterId(appContext, resolvedMasterId)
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
        return activeMasterIdFlow.flatMapLatest { masterId ->
            val masterMetaFlow = masterDoc(masterId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { doc ->
                    if (!doc.exists()) null else docToMasterMeta(doc)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.GET, "masterProfiles/$masterId")
                    throw e
                }

            val classesFlow = classesCol(masterId)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val list = snap.documents.mapNotNull { docToClassRoom(it) }
                        .sortedBy { it.sortOrder }
                    val isPending = snap.metadata.hasPendingWrites()
                    Pair(list, isPending)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, "masterProfiles/$masterId/classes")
                    throw e
                }

            combine(masterMetaFlow, classesFlow) { meta, (classes, pendingWrites) ->
                PortalSnapshot(
                    masterId = masterId,
                    deviceId = deviceId,
                    classes = classes,
                    meta = meta,
                    syncStatus = if (pendingWrites) SyncStatus.CONNECTING else SyncStatus.SYNCED,
                    isCloudMode = true,
                    currentUserId = currentUserId,
                    userEmail = userEmail
                )
            }
        }
    }

    override suspend fun createClass(name: String): Result<String> = runCatchingSafe("createClass") {
        val masterId = activeMasterIdFlow.value
        val masterSnap = masterDoc(masterId).get().await()
        val ownerId = masterSnap.getString("ownerId") ?: currentUserId
        val memberUids = extractStringList(masterSnap.get("approvedUids")).ifEmpty { listOf(currentUserId) }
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
        try {
            classesCol(masterId).document(classId).set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "masterProfiles/$masterId/classes/$classId")
            throw e
        }
        classId
    }

    override suspend fun renameClass(classId: String, newName: String): Result<Unit> = runCatchingSafe("renameClass") {
        val clean = newName.trim().take(100)
        if (clean.isEmpty()) return@runCatchingSafe
        val masterId = activeMasterIdFlow.value
        try {
            classesCol(masterId).document(classId).update(
                mapOf(
                    "name" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "masterProfiles/$masterId/classes/$classId")
            throw e
        }
    }

    override suspend fun deleteClass(classId: String): Result<Unit> = runCatchingSafe("deleteClass") {
        val masterId = activeMasterIdFlow.value
        try {
            classesCol(masterId).document(classId).delete().await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "masterProfiles/$masterId/classes/$classId")
            throw e
        }
        val remaining = classesCol(masterId)
            .whereArrayContains("memberUids", currentUserId)
            .get()
            .await()
        if (remaining.isEmpty) {
            val masterSnap = masterDoc(masterId).get().await()
            val ownerId = masterSnap.getString("ownerId") ?: currentUserId
            val approved = extractStringList(masterSnap.get("approvedUids")).ifEmpty { listOf(currentUserId) }
            createInitialClass(masterId, ownerId, approved)
        }
    }

    override suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit> =
        mutateClass(classId) { cls ->
            val cleanRoll = rollNo.trim()
            val cleanName = name.trim()
            if (cleanRoll.isEmpty() || cleanName.isEmpty()) return@mutateClass null
            val newStudent = Student(
                id = System.currentTimeMillis().toString(),
                rollNo = cleanRoll,
                name = cleanName,
                marks = emptyList()
            )
            val updatedStudents = sortStudentsByRollNo(cls.students + newStudent)
            mapOf(
                "students" to updatedStudents.map { studentToMap(it) },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

    override suspend fun deleteStudent(classId: String, studentId: String): Result<Unit> =
        mutateClass(classId) { cls ->
            val updatedStudents = cls.students.filterNot { it.id == studentId }
            mapOf(
                "students" to updatedStudents.map { studentToMap(it) },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

    override suspend fun addExamMark(
        classId: String,
        studentId: String,
        subject: String,
        obtained: Double,
        max: Double
    ): Result<Unit> = mutateClass(classId) { cls ->
        val cleanSubject = subject.trim()
        if (cleanSubject.isEmpty() || obtained < 0.0 || max <= 0.0) return@mutateClass null
        val newMark = ExamMark(
            id = System.currentTimeMillis(),
            subject = cleanSubject,
            obtained = obtained,
            max = max
        )
        val updatedStudents = cls.students.map { st ->
            if (st.id == studentId) st.copy(marks = listOf(newMark) + st.marks) else st
        }
        mapOf(
            "students" to updatedStudents.map { studentToMap(it) },
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    override suspend fun deleteExamMark(
        classId: String,
        studentId: String,
        markId: Long
    ): Result<Unit> = mutateClass(classId) { cls ->
        val updatedStudents = cls.students.map { st ->
            if (st.id == studentId) st.copy(marks = st.marks.filterNot { it.id == markId }) else st
        }
        mapOf(
            "students" to updatedStudents.map { studentToMap(it) },
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    override suspend fun markAttendance(
        classId: String,
        isoDate: String,
        studentId: String,
        status: AttendanceStatus
    ): Result<Unit> = mutateClass(classId) { cls ->
        val updatedAttendance = cls.attendance.toMutableMap()
        val dayMap = (updatedAttendance[isoDate] ?: emptyMap()).toMutableMap()
        dayMap[studentId] = status.wireValue
        updatedAttendance[isoDate] = dayMap
        mapOf(
            "attendance" to updatedAttendance,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    override suspend fun markAllAttendance(
        classId: String,
        isoDate: String,
        status: AttendanceStatus
    ): Result<Unit> = mutateClass(classId) { cls ->
        if (cls.students.isEmpty()) return@mutateClass null
        val updatedAttendance = cls.attendance.toMutableMap()
        val dayMap = (updatedAttendance[isoDate] ?: emptyMap()).toMutableMap()
        cls.students.forEach { dayMap[it.id] = status.wireValue }
        updatedAttendance[isoDate] = dayMap
        mapOf(
            "attendance" to updatedAttendance,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    override suspend fun requestJoinMaster(targetMasterKey: String): Result<JoinMasterResult> =
        runCatchingSafe("requestJoinMaster") {
            val cleanKey = targetMasterKey.trim().uppercase(Locale.US)
            if (!cleanKey.matches(Regex("^[A-Z0-9]{6}$"))) return@runCatchingSafe JoinMasterResult.NOT_FOUND

            val targetSnap = try {
                masterDoc(cleanKey).get().await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "masterProfiles/$cleanKey")
                throw e
            }
            if (!targetSnap.exists()) return@runCatchingSafe JoinMasterResult.NOT_FOUND

            val approvedUids = extractStringList(targetSnap.get("approvedUids"))
            PortalPreferences.saveMasterId(appContext, cleanKey)
            userDoc().update(
                mapOf(
                    "activeMasterId" to cleanKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (currentUserId in approvedUids) {
                activeMasterIdFlow.value = cleanKey
                return@runCatchingSafe JoinMasterResult.ALREADY_APPROVED
            }

            try {
                masterDoc(cleanKey).update(
                    mapOf(
                        "pendingRequesterUid" to currentUserId,
                        "pendingDeviceLabel" to deviceId,
                        "pendingStatus" to "pending",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "masterProfiles/$cleanKey")
                throw e
            }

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
                try {
                    masterDoc(masterId).update(
                        mapOf(
                            "approvedUids" to updatedApproved,
                            "pendingStatus" to "approved",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, "masterProfiles/$masterId")
                    throw e
                }

                // Propagate requester UID into all classes' memberUids so their listener receives live data
                val classDocs = classesCol(masterId)
                    .whereArrayContains("memberUids", currentUserId)
                    .get()
                    .await()
                if (!classDocs.isEmpty) {
                    val batch = db.batch()
                    classDocs.documents.forEach { doc ->
                        val members = (extractStringList(doc.get("memberUids")) + requesterUid).distinct().take(20)
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to members,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            } else {
                try {
                    masterDoc(masterId).update(
                        mapOf(
                            "pendingStatus" to "rejected",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, "masterProfiles/$masterId")
                    throw e
                }
            }
        }

    override suspend fun rotateMasterKeyAfterRejection(): Result<String> =
        runCatchingSafe("rotateMasterKeyAfterRejection") {
            var newKey = generateMasterKey()
            while (masterDoc(newKey).get().await().exists()) {
                newKey = generateMasterKey()
            }
            PortalPreferences.saveMasterId(appContext, newKey)
            userDoc().update(
                mapOf(
                    "activeMasterId" to newKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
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

    private suspend fun createInitialClass(
        masterId: String,
        ownerId: String,
        memberUids: List<String>
    ) {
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
        try {
            classesCol(masterId).document(classId).set(payload).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "masterProfiles/$masterId/classes/$classId")
            throw e
        }
    }

    private suspend fun mutateClass(
        classId: String,
        transform: (ClassRoom) -> Map<String, Any>?
    ): Result<Unit> = runCatchingSafe("mutateClass($classId)") {
        writeMutex.withLock {
            val masterId = activeMasterIdFlow.value
            val ref = classesCol(masterId).document(classId)
            val snap = try {
                ref.get().await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "masterProfiles/$masterId/classes/$classId")
                throw e
            }
            val current = docToClassRoom(snap) ?: return@withLock
            val updates = transform(current) ?: return@withLock
            try {
                ref.update(updates).await()
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "masterProfiles/$masterId/classes/$classId")
                throw e
            }
        }
    }

    private fun docToMasterMeta(doc: DocumentSnapshot): MasterSyncMeta {
        return MasterSyncMeta(
            masterId = doc.getString("masterId") ?: doc.id,
            ownerId = doc.getString("ownerId") ?: "",
            approvedUids = extractStringList(doc.get("approvedUids")),
            pendingRequesterUid = doc.getString("pendingRequesterUid"),
            pendingDeviceLabel = doc.getString("pendingDeviceLabel"),
            pendingStatus = doc.getString("pendingStatus") ?: "none"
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
                ExamMark(id = markId, subject = subj, obtained = obt, max = max)
            }
            Student(id = id, rollNo = rollNo, name = sName, marks = marks)
        }

        val rawAttendance = doc.get("attendance") as? Map<*, *> ?: emptyMap<Any, Any>()
        val attendance = buildMap<String, Map<String, String>> {
            rawAttendance.forEach { (dateKey, dayVal) ->
                val dateStr = dateKey?.toString() ?: return@forEach
                val dayMapRaw = dayVal as? Map<*, *> ?: return@forEach
                val cleanDay = buildMap<String, String> {
                    dayMapRaw.forEach { (sId, stVal) ->
                        val k = sId?.toString()
                        val v = stVal?.toString()
                        if (k != null && v != null) put(k, v)
                    }
                }
                put(dateStr, cleanDay)
            }
        }

        return ClassRoom(
            id = doc.id,
            name = name,
            sortOrder = sortOrder,
            students = sortStudentsByRollNo(students),
            attendance = attendance,
            memberUids = memberUids
        )
    }

    private fun studentToMap(student: Student): Map<String, Any> = mapOf(
        "id" to student.id,
        "rollNo" to student.rollNo,
        "name" to student.name,
        "marks" to student.marks.map { mark ->
            mapOf(
                "id" to mark.id,
                "subject" to mark.subject,
                "obtained" to mark.obtained,
                "max" to mark.max
            )
        }
    )

    private fun extractStringList(raw: Any?): List<String> {
        return (raw as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
    }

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

class OfflinePortalRepository(context: Context) : PortalRepository {

    private val appContext = context.applicationContext
    private val prefs = PortalPreferences.prefs(appContext)
    private val deviceId = PortalPreferences.getOrCreateDeviceId(appContext)
    private var activeMasterId = PortalPreferences.getOrCreateMasterId(appContext)
    private val snapshotFlow = MutableStateFlow(buildSnapshot(loadClasses(activeMasterId)))

    override suspend fun ensureInitialized(): Result<Unit> {
        val loaded = loadClasses(activeMasterId)
        val ensured = if (loaded.isEmpty()) {
            val initial = listOf(
                ClassRoom(
                    id = generateClassId(),
                    name = "My First Class ✨",
                    sortOrder = System.currentTimeMillis()
                )
            )
            saveClasses(activeMasterId, initial)
            initial
        } else {
            loaded
        }
        snapshotFlow.value = buildSnapshot(ensured)
        return Result.success(Unit)
    }

    override fun observePortalSnapshot(): Flow<PortalSnapshot> = snapshotFlow

    override suspend fun createClass(name: String): Result<String> {
        val newId = generateClassId()
        val cleanName = name.trim().ifBlank { "New Class 📚" }.take(100)
        val current = snapshotFlow.value.classes
        val updated = current + ClassRoom(
            id = newId,
            name = cleanName,
            sortOrder = System.currentTimeMillis()
        )
        commit(updated)
        return Result.success(newId)
    }

    override suspend fun renameClass(classId: String, newName: String): Result<Unit> {
        val clean = newName.trim().take(100)
        if (clean.isEmpty()) return Result.success(Unit)
        val updated = snapshotFlow.value.classes.map {
            if (it.id == classId) it.copy(name = clean) else it
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun deleteClass(classId: String): Result<Unit> {
        var updated = snapshotFlow.value.classes.filterNot { it.id == classId }
        if (updated.isEmpty()) {
            updated = listOf(
                ClassRoom(
                    id = generateClassId(),
                    name = "My First Class ✨",
                    sortOrder = System.currentTimeMillis()
                )
            )
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun addStudent(classId: String, rollNo: String, name: String): Result<Unit> {
        val cleanRoll = rollNo.trim()
        val cleanName = name.trim()
        if (cleanRoll.isEmpty() || cleanName.isEmpty()) return Result.success(Unit)
        val student = Student(
            id = System.currentTimeMillis().toString(),
            rollNo = cleanRoll,
            name = cleanName
        )
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) cls.copy(students = sortStudentsByRollNo(cls.students + student)) else cls
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun deleteStudent(classId: String, studentId: String): Result<Unit> {
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) cls.copy(students = cls.students.filterNot { it.id == studentId }) else cls
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun addExamMark(
        classId: String,
        studentId: String,
        subject: String,
        obtained: Double,
        max: Double
    ): Result<Unit> {
        val cleanSubj = subject.trim()
        if (cleanSubj.isEmpty() || obtained < 0.0 || max <= 0.0) return Result.success(Unit)
        val mark = ExamMark(
            id = System.currentTimeMillis(),
            subject = cleanSubj,
            obtained = obtained,
            max = max
        )
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                cls.copy(students = cls.students.map { st ->
                    if (st.id == studentId) st.copy(marks = listOf(mark) + st.marks) else st
                })
            } else {
                cls
            }
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun deleteExamMark(classId: String, studentId: String, markId: Long): Result<Unit> {
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                cls.copy(students = cls.students.map { st ->
                    if (st.id == studentId) st.copy(marks = st.marks.filterNot { it.id == markId }) else st
                })
            } else {
                cls
            }
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun markAttendance(
        classId: String,
        isoDate: String,
        studentId: String,
        status: AttendanceStatus
    ): Result<Unit> {
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                val att = cls.attendance.toMutableMap()
                val day = (att[isoDate] ?: emptyMap()).toMutableMap()
                day[studentId] = status.wireValue
                att[isoDate] = day
                cls.copy(attendance = att)
            } else {
                cls
            }
        }
        commit(updated)
        return Result.success(Unit)
    }

    override suspend fun markAllAttendance(
        classId: String,
        isoDate: String,
        status: AttendanceStatus
    ): Result<Unit> {
        val updated = snapshotFlow.value.classes.map { cls ->
            if (cls.id == classId) {
                val att = cls.attendance.toMutableMap()
                val day = (att[isoDate] ?: emptyMap()).toMutableMap()
                cls.students.forEach { day[it.id] = status.wireValue }
                att[isoDate] = day
                cls.copy(attendance = att)
            } else {
                cls
            }
        }
        commit(updated)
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

    private fun commit(classes: List<ClassRoom>) {
        saveClasses(activeMasterId, classes)
        snapshotFlow.value = buildSnapshot(classes)
    }

    private fun buildSnapshot(classes: List<ClassRoom>): PortalSnapshot {
        return PortalSnapshot(
            masterId = activeMasterId,
            deviceId = deviceId,
            classes = classes.sortedBy { it.sortOrder },
            meta = null,
            syncStatus = SyncStatus.OFFLINE,
            isCloudMode = false,
            currentUserId = "local-offline-user",
            userEmail = null
        )
    }

    private fun loadClasses(masterId: String): List<ClassRoom> {
        val raw = prefs.getString(PortalPreferences.offlineKey(masterId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val studentsArr = obj.optJSONArray("students") ?: JSONArray()
                    val students = buildList {
                        for (j in 0 until studentsArr.length()) {
                            val sObj = studentsArr.getJSONObject(j)
                            val marksArr = sObj.optJSONArray("marks") ?: JSONArray()
                            val marks = buildList {
                                for (k in 0 until marksArr.length()) {
                                    val mObj = marksArr.getJSONObject(k)
                                    add(
                                        ExamMark(
                                            id = mObj.optLong("id", 0L),
                                            subject = mObj.optString("subject", ""),
                                            obtained = mObj.optDouble("obtained", 0.0),
                                            max = mObj.optDouble("max", 100.0)
                                        )
                                    )
                                }
                            }
                            add(
                                Student(
                                    id = sObj.getString("id"),
                                    rollNo = sObj.optString("rollNo", ""),
                                    name = sObj.optString("name", ""),
                                    marks = marks
                                )
                            )
                        }
                    }
                    val attObj = obj.optJSONObject("attendance") ?: JSONObject()
                    val attendance = buildMap<String, Map<String, String>> {
                        val keys = attObj.keys()
                        while (keys.hasNext()) {
                            val dateKey = keys.next()
                            val dayObj = attObj.optJSONObject(dateKey) ?: continue
                            val dayMap = buildMap<String, String> {
                                val sKeys = dayObj.keys()
                                while (sKeys.hasNext()) {
                                    val sId = sKeys.next()
                                    put(sId, dayObj.optString(sId))
                                }
                            }
                            put(dateKey, dayMap)
                        }
                    }
                    add(
                        ClassRoom(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            sortOrder = obj.optLong("sortOrder", i.toLong()),
                            students = sortStudentsByRollNo(students),
                            attendance = attendance
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveClasses(masterId: String, classes: List<ClassRoom>) {
        val arr = JSONArray()
        classes.forEach { cls ->
            val obj = JSONObject().apply {
                put("id", cls.id)
                put("name", cls.name)
                put("sortOrder", cls.sortOrder)
                put("students", JSONArray().apply {
                    cls.students.forEach { st ->
                        put(JSONObject().apply {
                            put("id", st.id)
                            put("rollNo", st.rollNo)
                            put("name", st.name)
                            put("marks", JSONArray().apply {
                                st.marks.forEach { m ->
                                    put(JSONObject().apply {
                                        put("id", m.id)
                                        put("subject", m.subject)
                                        put("obtained", m.obtained)
                                        put("max", m.max)
                                    })
                                }
                            })
                        })
                    }
                })
                put("attendance", JSONObject().apply {
                    cls.attendance.forEach { (dateKey, dayMap) ->
                        put(dateKey, JSONObject().apply {
                            dayMap.forEach { (sId, stVal) -> put(sId, stVal) }
                        })
                    }
                })
            }
            arr.put(obj)
        }
        prefs.edit().putString(PortalPreferences.offlineKey(masterId), arr.toString()).apply()
    }
}
