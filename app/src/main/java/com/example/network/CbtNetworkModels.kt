package com.example.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String = "ok",
    val service: String = "exampulse-local-server",
    val database: String = "sqlite/postgres",
    val timestamp: Long = 0L
)

@JsonClass(generateAdapter = true)
data class QuestionDto(
    val id: Long = 0L,
    val prompt: String = "",
    val type: String = "MCQ",
    val topic: String = "General",
    val difficulty: String = "MEDIUM",
    val options: List<String> = emptyList(),
    val correctIndices: List<Int> = emptyList(),
    val marks: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val explanation: String = "",
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ExamDto(
    val id: Long = 0L,
    val title: String = "",
    val instructions: String = "",
    val durationMinutes: Int = 30,
    val totalMarks: Double = 10.0,
    val negativeMarkingEnabled: Boolean = true,
    val negativeMarksPerWrong: Double = 0.5,
    val passingPercentage: Int = 50,
    val scheduledStartMillis: Long = 0L,
    val scheduledEndMillis: Long = 0L,
    val status: String = "LIVE",
    val accessCode: String = "",
    val examLink: String = "",
    val randomizeQuestions: Boolean = false,
    val randomizeOptions: Boolean = false,
    val resultsVisibleToStudents: Boolean = true,
    val fullScreenAntiCheatEnabled: Boolean = true,
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ExamQuestionRefDto(
    val examId: Long = 0L,
    val questionId: Long = 0L,
    val orderIndex: Int = 0
)

@JsonClass(generateAdapter = true)
data class StudentDto(
    val id: Long = 0L,
    val studentCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val slNo: Int = 1,
    val className: String = "",
    val sectionName: String = "",
    val cohortGroup: String = "Class 10 • Section A",
    val passcode: String = "123456",
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ExamSessionDto(
    val id: Long = 0L,
    val examId: Long = 0L,
    val studentId: Long = 0L,
    val individualLinkToken: String = "",
    val status: String = "NOT_STARTED",
    val loginTimeMillis: Long? = null,
    val startedAtMillis: Long? = null,
    val submittedAtMillis: Long? = null,
    val lastActivityMillis: Long? = null,
    val currentQuestionIndex: Int = 0,
    val answeredCount: Int = 0,
    val totalQuestions: Int = 0,
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val passed: Boolean = false,
    val tabSwitchCount: Int = 0,
    val inactivityAlerts: Int = 0,
    val connectionStatus: String = "ONLINE",
    val timeSpentSeconds: Int = 0,
    val autoSubmitted: Boolean = false
)

@JsonClass(generateAdapter = true)
data class StudentAnswerDto(
    val id: Long = 0L,
    val sessionId: Long = 0L,
    val questionId: Long = 0L,
    val selectedIndices: List<Int> = emptyList(),
    val markedForReview: Boolean = false,
    val isCorrect: Boolean = false,
    val marksAwarded: Double = 0.0,
    val savedAtMillis: Long = 0L
)

@JsonClass(generateAdapter = true)
data class AuditLogDto(
    val id: Long = 0L,
    val actorRole: String = "",
    val actorName: String = "",
    val action: String = "",
    val details: String = "",
    val timestampMillis: Long = 0L
)

@JsonClass(generateAdapter = true)
data class StaffRoleDto(
    val id: Long = 0L,
    val name: String = "",
    val email: String = "",
    val role: String = "ADMIN",
    val active: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SyncSnapshotDto(
    val exams: List<ExamDto> = emptyList(),
    val questions: List<QuestionDto> = emptyList(),
    val examQuestionRefs: List<ExamQuestionRefDto> = emptyList(),
    val students: List<StudentDto> = emptyList(),
    val sessions: List<ExamSessionDto> = emptyList(),
    val answers: List<StudentAnswerDto> = emptyList(),
    val auditLogs: List<AuditLogDto> = emptyList(),
    val staffRoles: List<StaffRoleDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PushSyncResponse(
    val status: String = "synced",
    val syncedAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class StudentJoinRequest(
    val codeOrLink: String,
    val studentCode: String,
    val passcode: String
)

@JsonClass(generateAdapter = true)
data class StudentJoinApiResponse(
    val exam: ExamDto,
    val student: StudentDto,
    val session: ExamSessionDto,
    val questions: List<QuestionDto>,
    val answers: List<StudentAnswerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SaveAnswerRequest(
    val questionId: Long,
    val selectedIndices: List<Int>,
    val markedForReview: Boolean,
    val currentQuestionIndex: Int
)

@JsonClass(generateAdapter = true)
data class HeartbeatRequest(
    val currentQuestionIndex: Int,
    val elapsedSeconds: Int
)

@JsonClass(generateAdapter = true)
data class SubmitExamRequest(
    val autoSubmitted: Boolean
)

@JsonClass(generateAdapter = true)
data class WsMonitorEvent(
    val type: String = "",
    val examId: Long? = null,
    val sessionId: Long? = null,
    val studentId: Long? = null,
    val status: String? = null,
    val currentQuestionIndex: Int? = null,
    val answeredCount: Int? = null,
    val totalQuestions: Int? = null,
    val tabSwitchCount: Int? = null,
    val timeSpentSeconds: Int? = null,
    val score: Double? = null,
    val passed: Boolean? = null,
    val message: String? = null
)
