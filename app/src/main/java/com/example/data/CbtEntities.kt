package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class QuestionType(val label: String) {
    MCQ("Single Choice"),
    MULTIPLE_SELECT("Multiple Select"),
    TRUE_FALSE("True / False")
}

enum class DifficultyLevel(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard")
}

enum class ExamStatus(val label: String) {
    DRAFT("Draft"),
    SCHEDULED("Scheduled"),
    LIVE("Live"),
    COMPLETED("Completed")
}

enum class SessionStatus(val label: String) {
    NOT_STARTED("Not Started"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

enum class ConnectionState(val label: String) {
    ONLINE("Online"),
    INTERRUPTED("Interrupted"),
    OFFLINE("Offline")
}

enum class StaffRole(val label: String) {
    ADMIN("Administrator"),
    INVIGILATOR("Invigilator"),
    PROCTOR("Proctor")
}

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val prompt: String,
    val type: String = QuestionType.MCQ.name,
    val topic: String = "General",
    val difficulty: String = DifficultyLevel.MEDIUM.name,
    val optionsSerialized: String,
    val correctIndicesSerialized: String,
    val marks: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val explanation: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun optionsList(): List<String> =
        if (optionsSerialized.isBlank()) emptyList() else optionsSerialized.split(OPTION_DELIMITER)

    fun correctIndicesSet(): Set<Int> =
        correctIndicesSerialized.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()

    fun questionType(): QuestionType =
        QuestionType.entries.firstOrNull { it.name == type } ?: QuestionType.MCQ

    fun difficultyLevel(): DifficultyLevel =
        DifficultyLevel.entries.firstOrNull { it.name == difficulty } ?: DifficultyLevel.MEDIUM

    companion object {
        const val OPTION_DELIMITER = "\u001F"
    }
}

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val instructions: String,
    val durationMinutes: Int = 30,
    val totalMarks: Double = 10.0,
    val negativeMarkingEnabled: Boolean = true,
    val negativeMarksPerWrong: Double = 0.5,
    val passingPercentage: Int = 50,
    val scheduledStartMillis: Long = System.currentTimeMillis() - 3600_000L,
    val scheduledEndMillis: Long = System.currentTimeMillis() + 86_400_000L,
    val status: String = ExamStatus.LIVE.name,
    val accessCode: String,
    val examLink: String,
    val randomizeQuestions: Boolean = false,
    val randomizeOptions: Boolean = false,
    val resultsVisibleToStudents: Boolean = true,
    val fullScreenAntiCheatEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun examStatus(): ExamStatus =
        ExamStatus.entries.firstOrNull { it.name == status } ?: ExamStatus.DRAFT
}

@Entity(
    tableName = "exam_questions",
    primaryKeys = ["examId", "questionId"],
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("questionId")]
)
data class ExamQuestionCrossRef(
    val examId: Long,
    val questionId: Long,
    val orderIndex: Int = 0
)

@Entity(
    tableName = "classes",
    indices = [Index(value = ["name"], unique = true)]
)
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("classId"), Index(value = ["classId", "name"], unique = true)]
)
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val classId: Long,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "students",
    indices = [Index(value = ["studentCode"], unique = true)]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val studentCode: String, // Admission No. acts as Student ID
    val fullName: String,
    val email: String = "",
    val slNo: Int = 1,
    val className: String = "",
    val sectionName: String = "",
    val cohortGroup: String = "Class 10 • Section A",
    val passcode: String = "123456",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exam_sessions",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id"],
            childColumns = ["studentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("examId"), Index("studentId"), Index(value = ["examId", "studentId"], unique = true)]
)
data class ExamSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val examId: Long,
    val studentId: Long,
    val individualLinkToken: String,
    val status: String = SessionStatus.NOT_STARTED.name,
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
    val connectionStatus: String = ConnectionState.ONLINE.name,
    val timeSpentSeconds: Int = 0,
    val autoSubmitted: Boolean = false
) {
    fun sessionStatus(): SessionStatus =
        SessionStatus.entries.firstOrNull { it.name == status } ?: SessionStatus.NOT_STARTED

    fun connectionState(): ConnectionState =
        ConnectionState.entries.firstOrNull { it.name == connectionStatus } ?: ConnectionState.ONLINE

    fun progressPercent(): Int =
        if (totalQuestions <= 0) 0
        else if (sessionStatus() == SessionStatus.COMPLETED) 100
        else ((answeredCount * 100f) / totalQuestions).toInt().coerceIn(0, 100)
}

@Entity(
    tableName = "student_answers",
    foreignKeys = [
        ForeignKey(
            entity = ExamSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId"), Index("questionId"), Index(value = ["sessionId", "questionId"], unique = true)]
)
data class StudentAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val questionId: Long,
    val selectedIndicesSerialized: String = "",
    val markedForReview: Boolean = false,
    val isCorrect: Boolean = false,
    val marksAwarded: Double = 0.0,
    val savedAtMillis: Long = System.currentTimeMillis()
) {
    fun selectedIndicesSet(): Set<Int> =
        selectedIndicesSerialized.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
}

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actorRole: String,
    val actorName: String,
    val action: String,
    val details: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "staff_roles")
data class StaffRoleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val email: String,
    val role: String = StaffRole.ADMIN.name,
    val active: Boolean = true
) {
    fun staffRole(): StaffRole =
        StaffRole.entries.firstOrNull { it.name == role } ?: StaffRole.INVIGILATOR
}
