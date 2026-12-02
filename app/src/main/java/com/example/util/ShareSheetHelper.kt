package com.example.util

import android.content.Context
import android.content.Intent
import com.example.model.AccessGrant
import com.example.model.ClassRoom
import com.example.model.NoticeItem
import com.example.model.Student
import com.example.model.formatIsoDateLong
import com.example.model.formatShortTimestamp
import com.example.model.getAiAnalysis
import com.example.model.getGradeLetter
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import java.util.Locale

object ShareSheetHelper {

    fun shareCredentialId(
        context: Context,
        grant: AccessGrant
    ) {
        val body = buildString {
            appendLine("SMART TEACHER PORTAL — ACCESS CREDENTIALS")
            appendLine("=========================================")
            appendLine("Role End: ${grant.role.badgeTitle}")
            appendLine("Name: ${grant.displayName}")
            if (grant.className.isNotBlank()) {
                appendLine("Class: ${grant.className} (Roll ${grant.rollNo})")
            }
            appendLine("Registered Gmail: ${grant.email}")
            appendLine("6-Digit Access ID: ${grant.code}")
            appendLine()
            appendLine("Sign in with Google using ${grant.email} and enter code ${grant.code} in both Android & Web portals.")
        }
        launchShareChooser(
            context = context,
            subject = "${grant.role.label} Portal ID for ${grant.displayName}: ${grant.code}",
            text = body
        )
    }

    fun shareNotice(
        context: Context,
        notice: NoticeItem
    ) {
        val body = buildString {
            appendLine("SMART TEACHER PORTAL — SCHOOL NOTICE")
            appendLine("====================================")
            appendLine("Category: ${notice.category.emoji} ${notice.category.wireValue}")
            appendLine("Title: ${notice.title}")
            appendLine("Issued By: ${notice.authorName} (${notice.authorRole.badgeTitle})")
            appendLine("Posted: ${formatShortTimestamp(notice.createdAtMillis)}")
            appendLine()
            appendLine(notice.body)
        }
        launchShareChooser(
            context = context,
            subject = "Notice: ${notice.title}",
            text = body
        )
    }

    fun shareStudentReport(
        context: Context,
        classRoom: ClassRoom,
        student: Student
    ) {
        val att = getStudentAttendanceStats(student.id, classRoom.attendance)
        val avg = getStudentAverage(student)
        val grade = getGradeLetter(avg)
        val ai = getAiAnalysis(student, classRoom.attendance)

        val body = buildString {
            appendLine("SMART TEACHER PORTAL — STUDENT REPORT")
            appendLine("======================================")
            appendLine("Class: ${classRoom.name}")
            appendLine("Student: ${student.name} (Roll No: ${student.rollNo})")
            if (student.email.isNotBlank()) {
                appendLine("Gmail: ${student.email} | ID: ${student.studentCode}")
            }
            appendLine(
                if (student.marks.isNotEmpty()) {
                    "Overall Average: $avg% (Grade ${grade.letter})"
                } else {
                    "Overall Average: N/A"
                }
            )
            appendLine("Attendance: ${att.percentage}% (Present: ${att.present}, Absent: ${att.absent}, Late: ${att.late}, Total: ${att.total})")
            appendLine()
            appendLine("AI Performance Summary:")
            if (!ai.hasData) {
                appendLine("- Not enough data for analysis yet.")
            } else {
                val attDesc = when (ai.attendanceTier) {
                    2 -> "attending very regularly"
                    1 -> "maintaining acceptable attendance"
                    0 -> "missing a lot of classes"
                    else -> "has no attendance records"
                }
                val acadDesc = if (ai.bestSubjectName != null && ai.bestSubjectPercent != null) {
                    val worstPart = if (ai.worstSubjectName != null && (ai.worstSubjectPercent ?: 100) < 60) {
                        "but struggling with ${ai.worstSubjectName} (${ai.worstSubjectPercent}%)."
                    } else {
                        "and maintaining steady scores."
                    }
                    "excelling in ${ai.bestSubjectName} (${ai.bestSubjectPercent}%) $worstPart"
                } else {
                    "hasn't received any exam scores yet."
                }
                appendLine("- Based on recent data, ${student.name} is currently $attDesc. Academically, they are $acadDesc")
                if (ai.attendanceWarningSubject != null) {
                    appendLine("- Alert: Poor attendance is likely impacting ${ai.attendanceWarningSubject}.")
                }
            }
            if (student.marks.isNotEmpty()) {
                appendLine()
                appendLine("Exam Marks:")
                student.marks.forEach { m ->
                    val g = getGradeLetter(m.percentage)
                    appendLine("• ${m.subject}: ${formatNumber(m.obtained)} / ${formatNumber(m.max)} (${m.percentage}% - ${g.letter})")
                }
            }
        }

        launchShareChooser(
            context = context,
            subject = "${student.name} - Progress Report (${classRoom.name})",
            text = body
        )
    }

    fun shareDailyAttendance(
        context: Context,
        classRoom: ClassRoom,
        isoDate: String
    ) {
        val dayMap = classRoom.attendance[isoDate].orEmpty()
        val displayDate = formatIsoDateLong(isoDate)
        val presentCount = dayMap.values.count { it == "Present" }
        val absentCount = dayMap.values.count { it == "Absent" }
        val lateCount = dayMap.values.count { it == "Late" }

        val body = buildString {
            appendLine("SMART TEACHER PORTAL — ATTENDANCE SHEET")
            appendLine("=========================================")
            appendLine("Class: ${classRoom.name}")
            appendLine("Date: $displayDate ($isoDate)")
            appendLine("Summary: $presentCount Present · $absentCount Absent · $lateCount Late")
            appendLine()
            classRoom.students.forEach { student ->
                val status = dayMap[student.id] ?: "Not Marked"
                appendLine("Roll ${student.rollNo} · ${student.name}: $status")
            }
        }

        launchShareChooser(
            context = context,
            subject = "Attendance: ${classRoom.name} ($isoDate)",
            text = body
        )
    }

    fun shareClassSummary(
        context: Context,
        classRoom: ClassRoom
    ) {
        val body = buildString {
            appendLine("SMART TEACHER PORTAL — CLASS ROSTER SUMMARY")
            appendLine("===========================================")
            appendLine("Class: ${classRoom.name}")
            appendLine("Total Students: ${classRoom.students.size}")
            appendLine()
            classRoom.students.forEach { student ->
                val att = getStudentAttendanceStats(student.id, classRoom.attendance)
                val avg = getStudentAverage(student)
                val gradeText = if (student.marks.isNotEmpty()) "$avg% (${getGradeLetter(avg).letter})" else "No exams"
                appendLine("Roll ${student.rollNo} · ${student.name} | Att: ${att.percentage}% | Avg: $gradeText")
            }
        }

        launchShareChooser(
            context = context,
            subject = "Class Summary: ${classRoom.name}",
            text = body
        )
    }

    private fun launchShareChooser(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
    }
}
