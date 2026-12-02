package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class UserRole(
    val wireValue: String,
    val label: String,
    val emoji: String,
    val badgeTitle: String
) {
    PRINCIPAL("principal", "Principal", "🏛️", "Principal End"),
    TEACHER("teacher", "Teacher", "👩‍🏫", "Teacher End"),
    STUDENT("student", "Student", "🎓", "Student End");

    companion object {
        fun fromWire(raw: String?): UserRole =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: TEACHER
    }
}

enum class PortalTab {
    CLASSES,
    DIRECTORY,
    STUDENT_DETAIL,
    ATTENDANCE,
    MARK_ATTENDANCE,
    NOTICES,
    COMPLAINTS
}

enum class AttendanceStatus(val wireValue: String, val shortLabel: String) {
    PRESENT("Present", "P"),
    ABSENT("Absent", "A"),
    LATE("Late", "L");

    companion object {
        fun fromWire(value: String?): AttendanceStatus? =
            entries.firstOrNull { it.wireValue == value }
    }
}

enum class GradeTier {
    A_PLUS, A, B, C, D, F
}

data class GradeInfo(
    val letter: String,
    val tier: GradeTier
)

data class ExamMark(
    val id: Long,
    val subject: String,
    val obtained: Double,
    val max: Double
) {
    val percentage: Int
        get() = if (max <= 0.0) 0 else ((obtained / max) * 100.0).roundToInt().coerceIn(0, 100)
}

data class Student(
    val id: String,
    val rollNo: String,
    val name: String,
    val marks: List<ExamMark> = emptyList()
)

data class AttendanceStats(
    val present: Int,
    val absent: Int,
    val late: Int,
    val total: Int,
    val percentage: Int
)

data class AiReportAnalysis(
    val hasData: Boolean,
    val attendanceTier: Int, // -1 = no records, 2 = >=90, 1 = >=75, 0 = <75
    val bestSubjectName: String?,
    val bestSubjectPercent: Int?,
    val worstSubjectName: String?,
    val worstSubjectPercent: Int?,
    val attendanceWarningSubject: String?
)

data class ClassRoom(
    val id: String,
    val name: String,
    val sortOrder: Long,
    val students: List<Student> = emptyList(),
    val attendance: Map<String, Map<String, String>> = emptyMap(),
    val memberUids: List<String> = emptyList()
)

enum class NoticeCategory(val wireValue: String, val emoji: String) {
    GENERAL("General", "📢"),
    EXAM("Exam", "📝"),
    HOLIDAY("Holiday", "🎉"),
    URGENT("Urgent", "🚨");

    companion object {
        fun fromWire(raw: String?): NoticeCategory =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: GENERAL
    }
}

data class NoticeItem(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorRole: UserRole,
    val title: String,
    val body: String,
    val category: NoticeCategory,
    val pinned: Boolean,
    val createdAtMillis: Long
)

enum class ComplaintCategory(val wireValue: String, val emoji: String) {
    ACADEMIC("Academic", "📚"),
    DISCIPLINE("Discipline", "⚖️"),
    FACILITIES("Facilities", "🏫"),
    SAFETY("Safety", "🛡️"),
    TRANSPORT("Transport", "🚌"),
    OTHER("Other", "💬");

    companion object {
        fun fromWire(raw: String?): ComplaintCategory =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class ComplaintStatus(val wireValue: String, val emoji: String) {
    PENDING("Pending", "⏳"),
    IN_REVIEW("In Review", "👀"),
    RESOLVED("Resolved", "✅");

    companion object {
        fun fromWire(raw: String?): ComplaintStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

data class ComplaintItem(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val senderRole: UserRole,
    val category: ComplaintCategory,
    val subject: String,
    val description: String,
    val urgency: Int,
    val anonymous: Boolean,
    val status: ComplaintStatus,
    val principalReply: String,
    val createdAtMillis: Long,
    val repliedAtMillis: Long? = null
)

data class OfflineAccount(
    val email: String,
    val displayName: String,
    val passcode: String,
    val role: UserRole
)

data class LiquidGlassConfig(
    val blurDp: Float = 16f,
    val refractionDp: Float = 20f,
    val cornerRadiusDp: Float = 26f,
    val compactBottomBar: Boolean = false
)

data class MasterSyncMeta(
    val masterId: String,
    val ownerId: String,
    val approvedUids: List<String>,
    val pendingRequesterUid: String?,
    val pendingDeviceLabel: String?,
    val pendingStatus: String
)

enum class SyncStatus {
    CONNECTING,
    SYNCED,
    OFFLINE,
    ERROR
}

enum class PortalModal {
    CREATE_CLASS,
    RENAME_CLASS,
    DELETE_CLASS,
    DELETE_STUDENT,
    JOIN_MASTER,
    LIQUID_SETTINGS,
    ROLE_SWITCHER
}

data class PortalSnapshot(
    val masterId: String,
    val deviceId: String,
    val classes: List<ClassRoom>,
    val notices: List<NoticeItem> = emptyList(),
    val complaints: List<ComplaintItem> = emptyList(),
    val meta: MasterSyncMeta?,
    val syncStatus: SyncStatus,
    val isCloudMode: Boolean,
    val currentUserId: String,
    val userEmail: String?,
    val displayName: String = "Teacher",
    val activeRole: UserRole = UserRole.TEACHER
)

fun getGradeLetter(percent: Int): GradeInfo = when {
    percent >= 90 -> GradeInfo("A+", GradeTier.A_PLUS)
    percent >= 80 -> GradeInfo("A", GradeTier.A)
    percent >= 70 -> GradeInfo("B", GradeTier.B)
    percent >= 60 -> GradeInfo("C", GradeTier.C)
    percent >= 50 -> GradeInfo("D", GradeTier.D)
    else -> GradeInfo("F", GradeTier.F)
}

fun getStudentAverage(student: Student): Int {
    if (student.marks.isEmpty()) return 0
    var totalObtained = 0.0
    var totalMax = 0.0
    for (mark in student.marks) {
        totalObtained += mark.obtained
        totalMax += if (mark.max > 0.0) mark.max else 100.0
    }
    return if (totalMax <= 0.0) 0 else ((totalObtained / totalMax) * 100.0).roundToInt()
}

fun getStudentAttendanceStats(
    studentId: String,
    attendanceMap: Map<String, Map<String, String>>
): AttendanceStats {
    var present = 0
    var absent = 0
    var late = 0
    var total = 0
    for (dayRecord in attendanceMap.values) {
        val status = dayRecord[studentId] ?: continue
        total++
        when (status) {
            AttendanceStatus.PRESENT.wireValue -> present++
            AttendanceStatus.ABSENT.wireValue -> absent++
            AttendanceStatus.LATE.wireValue -> late++
        }
    }
    val pct = if (total == 0) 0 else ((present.toDouble() / total) * 100.0).roundToInt()
    return AttendanceStats(
        present = present,
        absent = absent,
        late = late,
        total = total,
        percentage = pct
    )
}

fun getAiAnalysis(
    student: Student,
    attendanceMap: Map<String, Map<String, String>>
): AiReportAnalysis {
    val att = getStudentAttendanceStats(student.id, attendanceMap)
    val marks = student.marks
    if (marks.isEmpty() && att.total == 0) {
        return AiReportAnalysis(
            hasData = false,
            attendanceTier = -1,
            bestSubjectName = null,
            bestSubjectPercent = null,
            worstSubjectName = null,
            worstSubjectPercent = null,
            attendanceWarningSubject = null
        )
    }

    var best: ExamMark? = null
    var worst: ExamMark? = null
    for (m in marks) {
        val mRatio = if (m.max > 0) m.obtained / m.max else 0.0
        if (best == null || mRatio > (best.obtained / best.max.coerceAtLeast(1.0))) {
            best = m
        }
        if (worst == null || mRatio < (worst.obtained / worst.max.coerceAtLeast(1.0))) {
            worst = m
        }
    }
    val bestPerc = best?.let { ((it.obtained / it.max.coerceAtLeast(1.0)) * 100.0).roundToInt() }
    val worstPerc = worst?.let { ((it.obtained / it.max.coerceAtLeast(1.0)) * 100.0).roundToInt() }

    val attTier = when {
        att.total == 0 -> -1
        att.percentage >= 90 -> 2
        att.percentage >= 75 -> 1
        else -> 0
    }

    val warningSubj = if (att.percentage < 75 && worst != null && (worstPerc ?: 100) < 60) {
        worst.subject
    } else {
        null
    }

    return AiReportAnalysis(
        hasData = true,
        attendanceTier = attTier,
        bestSubjectName = best?.subject,
        bestSubjectPercent = bestPerc,
        worstSubjectName = worst?.subject,
        worstSubjectPercent = worstPerc,
        attendanceWarningSubject = warningSubj
    )
}

fun sortStudentsByRollNo(students: List<Student>): List<Student> {
    return students.sortedWith { a, b ->
        val aNum = a.rollNo.trim().toIntOrNull()
        val bNum = b.rollNo.trim().toIntOrNull()
        when {
            aNum != null && bNum != null && aNum != bNum -> aNum.compareTo(bNum)
            aNum != null && bNum == null -> -1
            aNum == null && bNum != null -> 1
            else -> a.rollNo.compareTo(b.rollNo, ignoreCase = true)
        }
    }
}

fun todayIsoDate(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Calendar.getInstance().time)
}

fun daysInMonth(year: Int, monthZeroIndexed: Int): Int {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, monthZeroIndexed)
    cal.set(Calendar.DAY_OF_MONTH, 1)
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun formatIsoDateLong(isoDate: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = parser.parse(isoDate) ?: return isoDate
        val formatter = SimpleDateFormat("EEEE, MMMM d", Locale.US)
        formatter.format(date)
    } catch (_: Exception) {
        isoDate
    }
}

fun formatShortTimestamp(millis: Long): String {
    if (millis <= 0L) return "Just now"
    return try {
        SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(millis))
    } catch (_: Exception) {
        "Just now"
    }
}

fun generateMasterKey(): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    return buildString(6) {
        repeat(6) { append(chars.random()) }
    }
}

fun generateDeviceLabel(): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    return "DEV-" + buildString(8) {
        repeat(8) { append(chars.random()) }
    }
}

fun generateClassId(): String {
    return "CLS-" + System.currentTimeMillis().toString(36).uppercase(Locale.US)
}

fun generateNoticeId(): String {
    return "NTC-" + System.currentTimeMillis().toString(36).uppercase(Locale.US)
}

fun generateComplaintId(): String {
    return "CMP-" + System.currentTimeMillis().toString(36).uppercase(Locale.US)
}
