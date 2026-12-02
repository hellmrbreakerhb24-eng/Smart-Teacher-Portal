package com.example

import com.example.model.ClassRoom
import com.example.model.ComplaintCategory
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.LiquidGlassConfig
import com.example.model.NoticeCategory
import com.example.model.PortalConfig
import com.example.model.Student
import com.example.model.TeacherAttendanceStatus
import com.example.model.UserRole
import com.example.model.generateComplaintId
import com.example.model.generateNoticeId
import com.example.model.getAiAnalysis
import com.example.model.getClassOverviewStats
import com.example.model.getGradeLetter
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import com.example.model.sortStudentsByRollNo
import com.example.model.teacherAttendanceRecordId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `grade letter and student average calculations match portal rules`() {
        assertEquals("A+", getGradeLetter(92).letter)
        assertEquals("A", getGradeLetter(85).letter)
        assertEquals("B", getGradeLetter(74).letter)
        assertEquals("C", getGradeLetter(65).letter)
        assertEquals("D", getGradeLetter(55).letter)
        assertEquals("F", getGradeLetter(42).letter)

        val student = Student(
            id = "s1",
            rollNo = "1",
            name = "Aarav",
            marks = listOf(
                ExamMark(1L, "Math", 90.0, 100.0),
                ExamMark(2L, "Science", 40.0, 50.0)
            )
        )
        assertEquals(87, getStudentAverage(student))
    }

    @Test
    fun `attendance stats and AI analysis compute correctly`() {
        val student = Student(
            id = "s1",
            rollNo = "2",
            name = "Diya",
            marks = listOf(
                ExamMark(1L, "Math", 95.0, 100.0),
                ExamMark(2L, "History", 45.0, 100.0)
            )
        )
        val attendance = mapOf(
            "2026-12-01" to mapOf("s1" to "Present"),
            "2026-12-02" to mapOf("s1" to "Absent"),
            "2026-12-03" to mapOf("s1" to "Late")
        )
        val stats = getStudentAttendanceStats("s1", attendance)
        assertEquals(1, stats.present)
        assertEquals(1, stats.absent)
        assertEquals(1, stats.late)
        assertEquals(3, stats.total)
        assertEquals(33, stats.percentage)

        val ai = getAiAnalysis(student, attendance)
        assertTrue(ai.hasData)
        assertEquals(0, ai.attendanceTier)
        assertEquals("Math", ai.bestSubjectName)
        assertEquals(95, ai.bestSubjectPercent)
        assertEquals("History", ai.worstSubjectName)
        assertEquals(45, ai.worstSubjectPercent)
        assertEquals("History", ai.attendanceWarningSubject)
    }

    @Test
    fun `students sort numerically by roll number`() {
        val sorted = sortStudentsByRollNo(
            listOf(
                Student("a", "10", "Ten"),
                Student("b", "2", "Two"),
                Student("c", "1", "One")
            )
        )
        assertEquals(listOf("1", "2", "10"), sorted.map { it.rollNo })
    }

    @Test
    fun `roles, notices, complaints, and liquid glass defaults resolve cleanly`() {
        assertEquals(UserRole.PRINCIPAL, UserRole.fromWire("principal"))
        assertEquals(UserRole.TEACHER, UserRole.fromWire("teacher"))
        assertEquals(UserRole.STUDENT, UserRole.fromWire("student"))
        assertEquals(UserRole.STUDENT, UserRole.fromWire("unknown"))

        assertEquals(NoticeCategory.EXAM, NoticeCategory.fromWire("Exam"))
        assertEquals(ComplaintCategory.SAFETY, ComplaintCategory.fromWire("Safety"))
        assertEquals(ComplaintStatus.RESOLVED, ComplaintStatus.fromWire("Resolved"))

        assertTrue(generateNoticeId().startsWith("NTC-"))
        assertTrue(generateComplaintId().startsWith("CMP-"))

        val config = LiquidGlassConfig()
        assertEquals(16f, config.blurDp)
        assertEquals(20f, config.refractionDp)
        assertEquals(26f, config.cornerRadiusDp)
        assertEquals(false, config.compactBottomBar)
    }

    @Test
    fun `one email generates deterministic six digit code and validates principal`() {
        val code1 = PortalConfig.deterministicSixDigitCode("  Teacher.One@Gmail.com ")
        val code2 = PortalConfig.deterministicSixDigitCode("teacher.one@gmail.com")
        val otherCode = PortalConfig.deterministicSixDigitCode("teacher.two@gmail.com")

        assertEquals(code1, code2)
        assertEquals(6, code1.length)
        assertTrue(code1.all { it.isDigit() })
        assertTrue(code1.toInt() in 100000..999999)
        assertNotEquals(code1, otherCode)

        assertTrue(PortalConfig.isHardcodedPrincipal("HELLMRBREAKERHB24@GMAIL.COM"))
        assertFalse(PortalConfig.isHardcodedPrincipal("teacher.one@gmail.com"))
        assertEquals(
            PortalConfig.deterministicSixDigitCode(PortalConfig.HARDCODED_PRINCIPAL_EMAIL),
            PortalConfig.SCHOOL_MASTER_CODE
        )
    }

    @Test
    fun `teacher attendance helpers and class overview stats compute accurately`() {
        assertEquals(TeacherAttendanceStatus.PRESENT, TeacherAttendanceStatus.fromWire("Present"))
        assertEquals(TeacherAttendanceStatus.LATE, TeacherAttendanceStatus.fromWire("late"))
        assertEquals(TeacherAttendanceStatus.ABSENT, TeacherAttendanceStatus.fromWire("Absent"))
        assertEquals(TeacherAttendanceStatus.ON_LEAVE, TeacherAttendanceStatus.fromWire("On Leave"))
        assertNull(TeacherAttendanceStatus.fromWire("Unknown"))

        assertEquals("2026-12-02_uid123", teacherAttendanceRecordId(" 2026-12-02 ", " uid123 "))

        val cls = ClassRoom(
            id = "CLS-1",
            name = "Class 10A",
            sortOrder = 1L,
            students = listOf(
                Student(
                    id = "s1",
                    rollNo = "1",
                    name = "Aarav",
                    marks = listOf(ExamMark(1L, "Math", 80.0, 100.0))
                ),
                Student(
                    id = "s2",
                    rollNo = "2",
                    name = "Diya",
                    marks = listOf(ExamMark(2L, "Math", 100.0, 100.0))
                )
            ),
            attendance = mapOf(
                "2026-12-02" to mapOf("s1" to "Present", "s2" to "Absent")
            ),
            teacherUid = "t1",
            teacherName = "Prof. Verma",
            teacherEmail = "verma@gmail.com"
        )
        val overview = getClassOverviewStats(cls, todayIso = "2026-12-02")
        assertEquals(2, overview.studentCount)
        assertEquals(90, overview.averageExamPercent)
        assertEquals(50, overview.averageAttendancePercent)
        assertEquals(2, overview.todayMarkedCount)
    }
}
