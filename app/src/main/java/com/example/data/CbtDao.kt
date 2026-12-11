package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CbtDao {
    // Questions
    @Query("SELECT * FROM questions ORDER BY createdAt DESC")
    fun observeAllQuestions(): Flow<List<QuestionEntity>>

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun getQuestionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestion(question: QuestionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(questions: List<QuestionEntity>): List<Long>

    @Update
    suspend fun updateQuestion(question: QuestionEntity)

    @Query("DELETE FROM questions WHERE id = :questionId")
    suspend fun deleteQuestionById(questionId: Long)

    // Exams
    @Query("SELECT * FROM exams ORDER BY createdAt DESC")
    fun observeAllExams(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    fun observeExamById(examId: Long): Flow<ExamEntity?>

    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    suspend fun getExamById(examId: Long): ExamEntity?

    @Query("SELECT * FROM exams WHERE UPPER(accessCode) = UPPER(:code) LIMIT 1")
    suspend fun getExamByAccessCode(code: String): ExamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: ExamEntity): Long

    @Update
    suspend fun updateExam(exam: ExamEntity)

    @Query("DELETE FROM exams WHERE id = :examId")
    suspend fun deleteExamById(examId: Long)

    // Exam-Question CrossRefs
    @Query("SELECT * FROM exam_questions ORDER BY orderIndex ASC")
    fun observeAllExamQuestionRefs(): Flow<List<ExamQuestionCrossRef>>

    @Query(
        """
        SELECT q.* FROM questions q
        INNER JOIN exam_questions eq ON q.id = eq.questionId
        WHERE eq.examId = :examId
        ORDER BY eq.orderIndex ASC
        """
    )
    fun observeQuestionsForExam(examId: Long): Flow<List<QuestionEntity>>

    @Query(
        """
        SELECT q.* FROM questions q
        INNER JOIN exam_questions eq ON q.id = eq.questionId
        WHERE eq.examId = :examId
        ORDER BY eq.orderIndex ASC
        """
    )
    suspend fun getQuestionsForExam(examId: Long): List<QuestionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamQuestionRefs(refs: List<ExamQuestionCrossRef>)

    @Query("DELETE FROM exam_questions WHERE examId = :examId")
    suspend fun clearQuestionsForExam(examId: Long)

    // Classes & Sections
    @Query("SELECT * FROM classes ORDER BY name ASC")
    fun observeAllClasses(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getClassByName(name: String): ClassEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertClass(classEntity: ClassEntity): Long

    @Query("DELETE FROM classes WHERE id = :classId")
    suspend fun deleteClassById(classId: Long)

    @Query("SELECT * FROM sections ORDER BY name ASC")
    fun observeAllSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE classId = :classId AND LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getSectionForClass(classId: Long, name: String): SectionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSection(sectionEntity: SectionEntity): Long

    @Query("DELETE FROM sections WHERE id = :sectionId")
    suspend fun deleteSectionById(sectionId: Long)

    // Students
    @Query("SELECT * FROM students ORDER BY className ASC, sectionName ASC, slNo ASC, studentCode ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query("SELECT COALESCE(MAX(slNo), 0) FROM students WHERE LOWER(className) = LOWER(:className) AND LOWER(sectionName) = LOWER(:sectionName)")
    suspend fun getMaxSlNoInSection(className: String, sectionName: String): Int

    @Query("SELECT * FROM students WHERE UPPER(studentCode) = UPPER(:code) LIMIT 1")
    suspend fun getStudentByCode(code: String): StudentEntity?

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getStudentById(studentId: Long): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStudents(students: List<StudentEntity>): List<Long>

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteStudentById(studentId: Long)

    // Sessions
    @Query("SELECT * FROM exam_sessions ORDER BY lastActivityMillis DESC, id ASC")
    fun observeAllSessions(): Flow<List<ExamSessionEntity>>

    @Query("SELECT * FROM exam_sessions WHERE examId = :examId ORDER BY id ASC")
    fun observeSessionsForExam(examId: Long): Flow<List<ExamSessionEntity>>

    @Query("SELECT * FROM exam_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionById(sessionId: Long): Flow<ExamSessionEntity?>

    @Query("SELECT * FROM exam_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ExamSessionEntity?

    @Query("SELECT * FROM exam_sessions WHERE examId = :examId AND studentId = :studentId LIMIT 1")
    suspend fun getSessionForExamAndStudent(examId: Long, studentId: Long): ExamSessionEntity?

    @Query("SELECT * FROM exam_sessions WHERE individualLinkToken = :token LIMIT 1")
    suspend fun getSessionByToken(token: String): ExamSessionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: ExamSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessions(sessions: List<ExamSessionEntity>): List<Long>

    @Update
    suspend fun updateSession(session: ExamSessionEntity)

    @Query("DELETE FROM exam_sessions WHERE examId = :examId AND studentId = :studentId")
    suspend fun deleteSessionForExamAndStudent(examId: Long, studentId: Long)

    // Student Answers
    @Query("SELECT * FROM student_answers WHERE sessionId = :sessionId")
    fun observeAnswersForSession(sessionId: Long): Flow<List<StudentAnswerEntity>>

    @Query("SELECT * FROM student_answers WHERE sessionId = :sessionId")
    suspend fun getAnswersForSession(sessionId: Long): List<StudentAnswerEntity>

    @Query("SELECT * FROM student_answers")
    fun observeAllAnswers(): Flow<List<StudentAnswerEntity>>

    @Query("SELECT * FROM student_answers WHERE sessionId = :sessionId AND questionId = :questionId LIMIT 1")
    suspend fun getAnswerForSessionAndQuestion(sessionId: Long, questionId: Long): StudentAnswerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnswer(answer: StudentAnswerEntity): Long

    // Audit Logs
    @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    // Staff Roles
    @Query("SELECT * FROM staff_roles ORDER BY id ASC")
    fun observeStaffRoles(): Flow<List<StaffRoleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffRole(role: StaffRoleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffRoles(roles: List<StaffRoleEntity>)

    @Update
    suspend fun updateStaffRole(role: StaffRoleEntity)

    @Delete
    suspend fun deleteStaffRole(role: StaffRoleEntity)

    // Snapshot Sync Helpers
    @Query("DELETE FROM student_answers")
    suspend fun deleteAllAnswers()

    @Query("DELETE FROM exam_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM exam_questions")
    suspend fun deleteAllExamQuestionRefs()

    @Query("DELETE FROM exams")
    suspend fun deleteAllExams()

    @Query("DELETE FROM questions")
    suspend fun deleteAllQuestions()

    @Query("DELETE FROM students")
    suspend fun deleteAllStudents()

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAllAuditLogs()

    @Query("DELETE FROM staff_roles")
    suspend fun deleteAllStaffRoles()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAnswers(answers: List<StudentAnswerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllExams(exams: List<ExamEntity>)
}
