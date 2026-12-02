package com.example

import com.example.model.ComplaintCategory
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.LiquidGlassConfig
import com.example.model.NoticeCategory
import com.example.model.Student
import com.example.model.UserRole
import com.example.model.generateComplaintId
import com.example.model.generateNoticeId
import com.example.model.getAiAnalysis
import com.example.model.getGradeLetter
import com.example.model.getStudentAttendanceStats
import com.example.model.getStudentAverage
import com.example.model.sortStudentsByRollNo
import org.junit.Assert.assertEquals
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
        assertEquals(UserRole.TEACHER, UserRole.fromWire("unknown"))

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
}
