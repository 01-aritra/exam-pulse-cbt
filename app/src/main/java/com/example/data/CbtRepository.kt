package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.network.AuditLogDto
import com.example.network.ExamDto
import com.example.network.ExamQuestionRefDto
import com.example.network.ExamSessionDto
import com.example.network.HealthResponse
import com.example.network.HeartbeatRequest
import com.example.network.LocalServerClient
import com.example.network.QuestionDto
import com.example.network.SaveAnswerRequest
import com.example.network.StaffRoleDto
import com.example.network.StudentAnswerDto
import com.example.network.StudentDto
import com.example.network.StudentJoinRequest
import com.example.network.SubmitExamRequest
import com.example.network.SyncSnapshotDto
import com.example.network.WsConnectionStatus
import com.example.network.WsMonitorEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

private val Context.dataStore by preferencesDataStore(name = "exampulse_prefs")

data class StudentJoinResult(
    val exam: ExamEntity,
    val student: StudentEntity,
    val session: ExamSessionEntity
)

data class HostPreferences(
    val activeStaffName: String = "Dr. Elena Vance",
    val activeStaffRole: StaffRole = StaffRole.ADMIN,
    val localBannerDismissed: Boolean = false,
    val localServerEnabled: Boolean = false,
    val localServerUrl: String = LocalServerClient.DEFAULT_LOCAL_URL
)

class CbtRepository(
    private val dao: CbtDao,
    private val appContext: Context,
    private val serverClient: LocalServerClient = LocalServerClient()
) {
    private object PrefKeys {
        val STAFF_NAME = stringPreferencesKey("active_staff_name")
        val STAFF_ROLE = stringPreferencesKey("active_staff_role")
        val BANNER_DISMISSED = booleanPreferencesKey("local_banner_dismissed")
        val SERVER_ENABLED = booleanPreferencesKey("local_server_enabled")
        val SERVER_URL = stringPreferencesKey("local_server_url")
    }

    val hostPreferences: Flow<HostPreferences> = appContext.dataStore.data.map { prefs ->
        val roleStr = prefs[PrefKeys.STAFF_ROLE] ?: StaffRole.ADMIN.name
        HostPreferences(
            activeStaffName = prefs[PrefKeys.STAFF_NAME] ?: "Dr. Elena Vance",
            activeStaffRole = StaffRole.entries.firstOrNull { it.name == roleStr } ?: StaffRole.ADMIN,
            localBannerDismissed = prefs[PrefKeys.BANNER_DISMISSED] ?: false,
            localServerEnabled = prefs[PrefKeys.SERVER_ENABLED] ?: false,
            localServerUrl = prefs[PrefKeys.SERVER_URL] ?: LocalServerClient.DEFAULT_LOCAL_URL
        )
    }

    val wsStatus: StateFlow<WsConnectionStatus> = serverClient.wsStatus
    val wsEvents: SharedFlow<WsMonitorEvent> = serverClient.wsEvents

    val allQuestions: Flow<List<QuestionEntity>> = dao.observeAllQuestions()
    val allExams: Flow<List<ExamEntity>> = dao.observeAllExams()
    val allExamQuestionRefs: Flow<List<ExamQuestionCrossRef>> = dao.observeAllExamQuestionRefs()
    val allClasses: Flow<List<ClassEntity>> = dao.observeAllClasses()
    val allSections: Flow<List<SectionEntity>> = dao.observeAllSections()
    val allStudents: Flow<List<StudentEntity>> = dao.observeAllStudents()
    val allSessions: Flow<List<ExamSessionEntity>> = dao.observeAllSessions()
    val allAnswers: Flow<List<StudentAnswerEntity>> = dao.observeAllAnswers()
    val auditLogs: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val staffRoles: Flow<List<StaffRoleEntity>> = dao.observeStaffRoles()

    fun observeExam(examId: Long): Flow<ExamEntity?> = dao.observeExamById(examId)
    fun observeQuestionsForExam(examId: Long): Flow<List<QuestionEntity>> = dao.observeQuestionsForExam(examId)
    fun observeSessionsForExam(examId: Long): Flow<List<ExamSessionEntity>> = dao.observeSessionsForExam(examId)
    fun observeSession(sessionId: Long): Flow<ExamSessionEntity?> = dao.observeSessionById(sessionId)
    fun observeAnswersForSession(sessionId: Long): Flow<List<StudentAnswerEntity>> = dao.observeAnswersForSession(sessionId)

    suspend fun initializeSeedData() {
        CbtSeedData.seedIfEmpty(dao)
    }

    suspend fun setActiveStaff(name: String, role: StaffRole) {
        appContext.dataStore.edit { prefs ->
            prefs[PrefKeys.STAFF_NAME] = name
            prefs[PrefKeys.STAFF_ROLE] = role.name
        }
        logAudit("HOST", name, "ROLE_SWITCHED", "Switched active console role to ${role.label}.")
    }

    suspend fun dismissLocalBanner() {
        appContext.dataStore.edit { prefs ->
            prefs[PrefKeys.BANNER_DISMISSED] = true
        }
    }

    // --- Local Server Configuration & Sync ---

    suspend fun setLocalServerConfig(enabled: Boolean, rawUrl: String) {
        val normalized = serverClient.normalizeBaseUrl(rawUrl).removeSuffix("/")
        appContext.dataStore.edit { prefs ->
            prefs[PrefKeys.SERVER_ENABLED] = enabled
            prefs[PrefKeys.SERVER_URL] = normalized
        }
        val base = if (enabled) normalized else "https://exampulse.cbt"
        dao.observeAllExams().first().forEach { exam ->
            val updatedLink = "$base/join/${exam.accessCode.uppercase(Locale.US)}"
            if (exam.examLink != updatedLink) {
                dao.updateExam(exam.copy(examLink = updatedLink))
            }
        }
        if (enabled) {
            serverClient.connectMonitorWebSocket(normalized, role = "HOST")
        } else {
            serverClient.disconnectWebSocket()
        }
    }

    suspend fun applyIncomingExamLink(rawUri: String): String? {
        val trimmed = rawUri.trim()
        if (trimmed.isBlank()) return null
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US)
            val authority = uri.encodedAuthority
            if ((scheme == "http" || scheme == "https") && !authority.isNullOrBlank()) {
                val host = uri.host?.lowercase(Locale.US)
                if (host != null && host != "exampulse.cbt") {
                    val serverBase = "$scheme://$authority"
                    setLocalServerConfig(enabled = true, rawUrl = serverBase)
                }
            }
            val token = uri.getQueryParameter("token")?.trim()
            if (!token.isNullOrBlank()) {
                return trimmed
            }
            val code = uri.lastPathSegment?.trim()?.uppercase(Locale.US)
            if (!code.isNullOrBlank() && code != "join") {
                return trimmed
            }
            trimmed
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse incoming exam link: ${e.message}")
            trimmed
        }
    }

    suspend fun testLocalServer(rawUrl: String): Result<HealthResponse> =
        serverClient.pingServer(rawUrl)

    fun connectWebSocket(role: String = "HOST") {
        // Uses last saved or default URL asynchronously via caller passing URL
    }

    suspend fun ensureWebSocketConnected(role: String = "HOST") {
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            serverClient.connectMonitorWebSocket(prefs.localServerUrl, role)
        }
    }

    fun disconnectWebSocket() {
        serverClient.disconnectWebSocket()
    }

    suspend fun pushLocalDataToServer(): Result<String> {
        val prefs = hostPreferences.first()
        val url = prefs.localServerUrl
        val cleanBase = url.trim().trimEnd('/')
        return try {
            val payload = SyncSnapshotDto(
                exams = dao.observeAllExams().first().map { exam ->
                    exam.copy(examLink = "$cleanBase/join/${exam.accessCode.uppercase(Locale.US)}").toDto()
                },
                questions = dao.observeAllQuestions().first().map { it.toDto() },
                examQuestionRefs = dao.observeAllExamQuestionRefs().first().map {
                    ExamQuestionRefDto(it.examId, it.questionId, it.orderIndex)
                },
                students = dao.observeAllStudents().first().map { it.toDto() },
                sessions = dao.observeAllSessions().first().map { it.toDto() },
                answers = dao.observeAllAnswers().first().map { it.toDto() },
                auditLogs = dao.observeAuditLogs().first().map { it.toDto() },
                staffRoles = dao.observeStaffRoles().first().map { it.toDto() }
            )
            val response = serverClient.getApi(url).pushSnapshot(payload)
            Result.success("Pushed ${payload.exams.size} exam(s) & ${payload.students.size} student(s) (${response.status})")
        } catch (e: Exception) {
            Log.w(TAG, "Push to local server failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun pullServerDataToLocal(): Result<String> {
        val prefs = hostPreferences.first()
        val url = prefs.localServerUrl
        return try {
            val snapshot = serverClient.getApi(url).pullSnapshot()
            if (snapshot.exams.isEmpty() && snapshot.questions.isEmpty() && snapshot.students.isEmpty()) {
                return Result.success("Remote server is empty — tap Push -> Server to upload local exams")
            }
            applySnapshotToRoom(snapshot)
            Result.success("Pulled ${snapshot.exams.size} exam(s) & ${snapshot.sessions.size} session(s) from server")
        } catch (e: Exception) {
            Log.w(TAG, "Pull from local server failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun applyWsMonitorEvent(event: WsMonitorEvent) {
        val sessionId = event.sessionId ?: return
        val existing = dao.getSessionById(sessionId)
        if (existing == null) {
            // Unknown session created elsewhere on server: pull snapshot
            pullServerDataToLocal()
            return
        }
        val updated = existing.copy(
            status = event.status ?: existing.status,
            currentQuestionIndex = event.currentQuestionIndex ?: existing.currentQuestionIndex,
            answeredCount = event.answeredCount ?: existing.answeredCount,
            totalQuestions = event.totalQuestions ?: existing.totalQuestions,
            tabSwitchCount = event.tabSwitchCount ?: existing.tabSwitchCount,
            timeSpentSeconds = event.timeSpentSeconds ?: existing.timeSpentSeconds,
            score = event.score ?: existing.score,
            passed = event.passed ?: existing.passed,
            lastActivityMillis = System.currentTimeMillis(),
            connectionStatus = ConnectionState.ONLINE.name
        )
        dao.updateSession(updated)
    }

    private suspend fun applySnapshotToRoom(snapshot: SyncSnapshotDto) {
        dao.deleteAllAnswers()
        dao.deleteAllSessions()
        dao.deleteAllExamQuestionRefs()
        dao.deleteAllExams()
        dao.deleteAllQuestions()
        dao.deleteAllStudents()
        dao.deleteAllAuditLogs()
        dao.deleteAllStaffRoles()

        if (snapshot.questions.isNotEmpty()) {
            dao.insertQuestions(snapshot.questions.map { it.toEntity() })
        }
        if (snapshot.students.isNotEmpty()) {
            dao.insertStudents(snapshot.students.map { it.toEntity() })
        }
        if (snapshot.exams.isNotEmpty()) {
            dao.insertAllExams(snapshot.exams.map { it.toEntity() })
        }
        if (snapshot.examQuestionRefs.isNotEmpty()) {
            dao.insertExamQuestionRefs(snapshot.examQuestionRefs.map {
                ExamQuestionCrossRef(it.examId, it.questionId, it.orderIndex)
            })
        }
        if (snapshot.sessions.isNotEmpty()) {
            dao.insertSessions(snapshot.sessions.map { it.toEntity() })
        }
        if (snapshot.answers.isNotEmpty()) {
            dao.insertAllAnswers(snapshot.answers.map { it.toEntity() })
        }
        if (snapshot.auditLogs.isNotEmpty()) {
            dao.insertAuditLogs(snapshot.auditLogs.map { it.toEntity() })
        }
        if (snapshot.staffRoles.isNotEmpty()) {
            dao.insertStaffRoles(snapshot.staffRoles.map { it.toEntity() })
        }
    }

    // --- Question Bank ---

    suspend fun saveQuestion(question: QuestionEntity): Long {
        val actor = hostPreferences.first().activeStaffName
        val id = if (question.id == 0L) {
            val newId = dao.insertQuestion(question)
            logAudit("HOST", actor, "QUESTION_CREATED", "Added ${question.questionType().label} question (${question.topic}).")
            newId
        } else {
            dao.updateQuestion(question)
            logAudit("HOST", actor, "QUESTION_UPDATED", "Updated question #${question.id} (${question.topic}).")
            question.id
        }
        syncIfServerEnabled()
        return id
    }

    suspend fun deleteQuestion(questionId: Long) {
        val actor = hostPreferences.first().activeStaffName
        dao.deleteQuestionById(questionId)
        logAudit("HOST", actor, "QUESTION_DELETED", "Removed question #$questionId from Question Bank.")
        syncIfServerEnabled()
    }

    // --- Exams & Scheduling ---

    suspend fun saveExamWithQuestionsAndStudents(
        exam: ExamEntity,
        selectedQuestionIds: List<Long>,
        allocatedStudentIds: List<Long>
    ): Long {
        val prefs = hostPreferences.first()
        val actor = prefs.activeStaffName
        val questions = dao.observeAllQuestions().first().filter { it.id in selectedQuestionIds }
        val computedTotalMarks = questions.sumOf { it.marks }.let { if (it > 0) it else exam.totalMarks }
        val normalizedCode = exam.accessCode.ifBlank { generateAccessCode() }.uppercase(Locale.US)
        val linkBase = if (prefs.localServerEnabled && prefs.localServerUrl.isNotBlank()) {
            prefs.localServerUrl.trim().trimEnd('/')
        } else {
            "https://exampulse.cbt"
        }
        val normalizedLink = "$linkBase/join/$normalizedCode"

        val finalExam = exam.copy(
            accessCode = normalizedCode,
            examLink = normalizedLink,
            totalMarks = computedTotalMarks
        )

        val examId = if (finalExam.id == 0L) {
            val id = dao.insertExam(finalExam)
            logAudit("HOST", actor, "EXAM_CREATED", "Created '${finalExam.title}' (Code: $normalizedCode, Status: ${finalExam.examStatus().label}).")
            id
        } else {
            dao.updateExam(finalExam)
            logAudit("HOST", actor, "EXAM_UPDATED", "Updated '${finalExam.title}' (Code: $normalizedCode, Status: ${finalExam.examStatus().label}).")
            finalExam.id
        }

        dao.clearQuestionsForExam(examId)
        dao.insertExamQuestionRefs(
            selectedQuestionIds.mapIndexed { idx, qId ->
                ExamQuestionCrossRef(examId = examId, questionId = qId, orderIndex = idx)
            }
        )

        syncAllocatedStudents(examId, allocatedStudentIds, selectedQuestionIds.size, computedTotalMarks, normalizedCode)
        syncIfServerEnabled()
        return examId
    }

    suspend fun saveExamWithQuestionEntities(
        exam: ExamEntity,
        questionsInOrder: List<QuestionEntity>,
        allocatedStudentIds: List<Long>
    ): ExamEntity {
        val resolvedIds = questionsInOrder.map { q ->
            if (q.id == 0L) {
                dao.insertQuestion(q)
            } else {
                dao.updateQuestion(q)
                q.id
            }
        }
        val examId = saveExamWithQuestionsAndStudents(exam, resolvedIds, allocatedStudentIds)
        return dao.getExamById(examId) ?: exam.copy(id = examId)
    }

    private suspend fun syncAllocatedStudents(
        examId: Long,
        targetStudentIds: List<Long>,
        questionCount: Int,
        maxScore: Double,
        accessCode: String
    ) {
        val existingSessions = dao.observeSessionsForExam(examId).first()
        val existingMap = existingSessions.associateBy { it.studentId }
        val targetSet = targetStudentIds.toSet()

        existingSessions.filter { it.studentId !in targetSet && it.sessionStatus() == SessionStatus.NOT_STARTED }
            .forEach { dao.deleteSessionForExamAndStudent(examId, it.studentId) }

        val newSessions = targetStudentIds.filter { it !in existingMap }.map { studentId ->
            ExamSessionEntity(
                examId = examId,
                studentId = studentId,
                individualLinkToken = "TOK-$accessCode-$studentId-${(100..999).random()}",
                status = SessionStatus.NOT_STARTED.name,
                totalQuestions = questionCount,
                maxScore = maxScore
            )
        }
        if (newSessions.isNotEmpty()) {
            dao.insertSessions(newSessions)
        }

        existingSessions.filter { it.studentId in targetSet && it.sessionStatus() != SessionStatus.COMPLETED }
            .forEach { session ->
                if (session.totalQuestions != questionCount || session.maxScore != maxScore) {
                    dao.updateSession(session.copy(totalQuestions = questionCount, maxScore = maxScore))
                }
            }
    }

    suspend fun updateExamStatus(exam: ExamEntity, newStatus: ExamStatus) {
        val actor = hostPreferences.first().activeStaffName
        dao.updateExam(exam.copy(status = newStatus.name))
        logAudit("HOST", actor, "EXAM_STATUS_CHANGED", "Set '${exam.title}' status to ${newStatus.label}.")
        syncIfServerEnabled()
    }

    suspend fun deleteExam(exam: ExamEntity) {
        val actor = hostPreferences.first().activeStaffName
        dao.deleteExamById(exam.id)
        logAudit("HOST", actor, "EXAM_DELETED", "Deleted examination '${exam.title}'.")
        syncIfServerEnabled()
    }

    // --- Classes, Sections, Students & Roster Export ---

    suspend fun createClass(rawName: String): Result<Long> {
        val cleanName = rawName.trim()
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Enter a class name."))
        val existing = dao.getClassByName(cleanName)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("Class '$cleanName' already exists."))
        }
        val actor = hostPreferences.first().activeStaffName
        val id = dao.insertClass(ClassEntity(name = cleanName))
        logAudit("HOST", actor, "CLASS_CREATED", "Created class '$cleanName'.")
        return Result.success(id)
    }

    suspend fun addSection(classId: Long, rawSectionName: String): Result<Long> {
        val cleanName = rawSectionName.trim()
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Enter a section name."))
        val existing = dao.getSectionForClass(classId, cleanName)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("Section '$cleanName' already exists in this class."))
        }
        val actor = hostPreferences.first().activeStaffName
        val id = dao.insertSection(SectionEntity(classId = classId, name = cleanName))
        logAudit("HOST", actor, "SECTION_CREATED", "Added section '$cleanName' to class #$classId.")
        return Result.success(id)
    }

    suspend fun deleteClass(classEntity: ClassEntity) {
        val actor = hostPreferences.first().activeStaffName
        dao.deleteClassById(classEntity.id)
        logAudit("HOST", actor, "CLASS_DELETED", "Deleted class '${classEntity.name}'.")
    }

    suspend fun deleteSection(sectionEntity: SectionEntity) {
        val actor = hostPreferences.first().activeStaffName
        dao.deleteSectionById(sectionEntity.id)
        logAudit("HOST", actor, "SECTION_DELETED", "Deleted section '${sectionEntity.name}'.")
    }

    suspend fun saveStudent(student: StudentEntity): Result<Long> {
        val actor = hostPreferences.first().activeStaffName
        return try {
            val cleanClass = student.className.trim()
            val cleanSection = student.sectionName.trim()
            val resolvedCohort = when {
                cleanClass.isNotBlank() && cleanSection.isNotBlank() -> "$cleanClass • $cleanSection"
                cleanClass.isNotBlank() -> cleanClass
                student.cohortGroup.isNotBlank() -> student.cohortGroup.trim()
                else -> "General"
            }
            val nextSlNo = if (student.id == 0L && student.slNo <= 0) {
                dao.getMaxSlNoInSection(cleanClass, cleanSection) + 1
            } else {
                student.slNo.coerceAtLeast(1)
            }
            val cleanAdmission = student.studentCode.trim().uppercase(Locale.US)
            val normalized = student.copy(
                studentCode = cleanAdmission,
                fullName = student.fullName.trim(),
                email = student.email.trim().ifBlank { "${cleanAdmission.lowercase(Locale.US)}@school.edu" },
                slNo = nextSlNo,
                className = cleanClass,
                sectionName = cleanSection,
                cohortGroup = resolvedCohort,
                passcode = student.passcode.trim().ifBlank { "123456" }
            )
            if (normalized.id == 0L) {
                val existing = dao.getStudentByCode(normalized.studentCode)
                if (existing != null) {
                    return Result.failure(IllegalArgumentException("Admission No. ${normalized.studentCode} already exists."))
                }
                val newId = dao.insertStudent(normalized)
                logAudit("HOST", actor, "STUDENT_ADDED", "Registered ${normalized.fullName} (Admission No: ${normalized.studentCode}, $resolvedCohort).")
                syncIfServerEnabled()
                Result.success(newId)
            } else {
                dao.updateStudent(normalized)
                logAudit("HOST", actor, "STUDENT_UPDATED", "Updated ${normalized.fullName} (Admission No: ${normalized.studentCode}).")
                syncIfServerEnabled()
                Result.success(normalized.id)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(student: StudentEntity) {
        val actor = hostPreferences.first().activeStaffName
        dao.deleteStudentById(student.id)
        logAudit("HOST", actor, "STUDENT_REMOVED", "Removed student ${student.fullName} (${student.studentCode}).")
        syncIfServerEnabled()
    }

    suspend fun importStudentsCsv(
        rawCsv: String,
        targetClassName: String = "",
        targetSectionName: String = ""
    ): Result<Int> {
        val actor = hostPreferences.first().activeStaffName
        val lines = rawCsv.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return Result.failure(IllegalArgumentException("Paste at least one CSV row."))

        val cleanClass = targetClassName.trim()
        val cleanSection = targetSectionName.trim()
        val defaultCohort = when {
            cleanClass.isNotBlank() && cleanSection.isNotBlank() -> "$cleanClass • $cleanSection"
            cleanClass.isNotBlank() -> cleanClass
            else -> "General"
        }
        var nextSl = dao.getMaxSlNoInSection(cleanClass, cleanSection) + 1
        var imported = 0
        for (line in lines) {
            val lower = line.lowercase(Locale.US)
            if (lower.startsWith("studentcode") || lower.startsWith("sl no") || lower.startsWith("admission")) continue
            val parts = line.split(",").map { it.trim() }
            if (parts.size < 2) continue

            // Support either "Sl No,Admission No,Name" or "Admission No,Name,Email,Cohort,Passcode"
            val firstIsDigit = parts[0].all { it.isDigit() } && parts.size >= 3
            val slNo = if (firstIsDigit) (parts[0].toIntOrNull() ?: nextSl) else nextSl
            val code = (if (firstIsDigit) parts[1] else parts[0]).uppercase(Locale.US)
            val name = if (firstIsDigit) parts[2] else parts[1]
            if (code.isBlank() || name.isBlank()) continue

            val email = if (firstIsDigit) {
                "${code.lowercase(Locale.US)}@school.edu"
            } else {
                parts.getOrNull(2)?.ifBlank { "${code.lowercase(Locale.US)}@school.edu" } ?: "${code.lowercase(Locale.US)}@school.edu"
            }
            val cohort = if (firstIsDigit) defaultCohort else parts.getOrNull(3)?.ifBlank { defaultCohort } ?: defaultCohort
            val passcode = if (firstIsDigit) "123456" else parts.getOrNull(4)?.ifBlank { "123456" } ?: "123456"

            if (dao.getStudentByCode(code) == null) {
                val id = dao.insertStudent(
                    StudentEntity(
                        studentCode = code,
                        fullName = name,
                        email = email,
                        slNo = slNo,
                        className = cleanClass,
                        sectionName = cleanSection,
                        cohortGroup = cohort,
                        passcode = passcode
                    )
                )
                if (id > 0) {
                    imported++
                    nextSl++
                }
            }
        }
        if (imported > 0) {
            logAudit("HOST", actor, "STUDENTS_IMPORTED", "Bulk imported $imported student records via CSV.")
            syncIfServerEnabled()
        }
        return Result.success(imported)
    }

    suspend fun buildClassSectionRosterCsv(className: String?, sectionName: String?): String {
        val all = dao.observeAllStudents().first()
        val filtered = all.filter { stu ->
            val matchClass = className.isNullOrBlank() || stu.className.equals(className, ignoreCase = true)
            val matchSec = sectionName.isNullOrBlank() || stu.sectionName.equals(sectionName, ignoreCase = true)
            matchClass && matchSec
        }.sortedWith(compareBy({ it.className }, { it.sectionName }, { it.slNo }, { it.studentCode }))

        val sb = StringBuilder()
        sb.appendLine("Sl No.,Admission No.,Name,Class,Section,Student ID,Password")
        filtered.forEachIndexed { idx, stu ->
            val displaySl = if (stu.slNo > 0) stu.slNo else idx + 1
            sb.appendLine(
                listOf(
                    displaySl.toString(),
                    csvEscape(stu.studentCode),
                    csvEscape(stu.fullName),
                    csvEscape(stu.className.ifBlank { "-" }),
                    csvEscape(stu.sectionName.ifBlank { "-" }),
                    csvEscape(stu.studentCode),
                    csvEscape(stu.passcode)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun allocateStudentsToExam(examId: Long, studentIds: List<Long>) {
        val exam = dao.getExamById(examId) ?: return
        val questions = dao.getQuestionsForExam(examId)
        val actor = hostPreferences.first().activeStaffName
        val existingSessions = dao.observeSessionsForExam(examId).first().associateBy { it.studentId }
        val toAdd = studentIds.filter { it !in existingSessions }.map { studentId ->
            ExamSessionEntity(
                examId = examId,
                studentId = studentId,
                individualLinkToken = "TOK-${exam.accessCode}-$studentId-${(100..999).random()}",
                status = SessionStatus.NOT_STARTED.name,
                totalQuestions = questions.size,
                maxScore = exam.totalMarks
            )
        }
        if (toAdd.isNotEmpty()) {
            dao.insertSessions(toAdd)
            logAudit("HOST", actor, "STUDENTS_ALLOCATED", "Allocated ${toAdd.size} student(s) to '${exam.title}'.")
            syncIfServerEnabled()
        }
    }

    // --- Student Exam Join & Execution ---

    suspend fun authenticateStudentJoin(
        codeOrLinkInput: String,
        studentCodeInput: String,
        passcodeInput: String
    ): Result<StudentJoinResult> {
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            return try {
                val apiResp = serverClient.getApi(prefs.localServerUrl).studentJoin(
                    StudentJoinRequest(
                        codeOrLink = codeOrLinkInput.trim(),
                        studentCode = studentCodeInput.trim(),
                        passcode = passcodeInput.trim()
                    )
                )
                val examEntity = apiResp.exam.toEntity()
                val studentEntity = apiResp.student.toEntity()
                val sessionEntity = apiResp.session.toEntity()

                dao.insertAllExams(listOf(examEntity))
                dao.insertStudent(studentEntity)
                dao.insertQuestions(apiResp.questions.map { it.toEntity() })
                dao.clearQuestionsForExam(examEntity.id)
                dao.insertExamQuestionRefs(
                    apiResp.questions.mapIndexed { idx, q ->
                        ExamQuestionCrossRef(examEntity.id, q.id, idx)
                    }
                )
                dao.insertSessions(listOf(sessionEntity))
                dao.updateSession(sessionEntity)
                if (apiResp.answers.isNotEmpty()) {
                    dao.insertAllAnswers(apiResp.answers.map { it.toEntity() })
                }
                serverClient.connectMonitorWebSocket(prefs.localServerUrl, role = "STUDENT")
                Result.success(StudentJoinResult(examEntity, studentEntity, sessionEntity))
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(
                        "Local server join failed (${prefs.localServerUrl}): ${e.message ?: "Verify server is running & credentials are valid."}"
                    )
                )
            }
        }

        val trimmedInput = codeOrLinkInput.trim()
        if (trimmedInput.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter an examination access code or shared link."))
        }

        val tokenMatch = Regex("token=([A-Za-z0-9\\-]+)").find(trimmedInput)?.groupValues?.getOrNull(1)
            ?: if (trimmedInput.uppercase(Locale.US).startsWith("TOK-")) trimmedInput else null

        if (tokenMatch != null) {
            val tokenSession = dao.getSessionByToken(tokenMatch)
                ?: return Result.failure(IllegalArgumentException("Individual examination link token not recognized."))
            val exam = dao.getExamById(tokenSession.examId)
                ?: return Result.failure(IllegalArgumentException("Examination not found."))
            val student = dao.getStudentById(tokenSession.studentId)
                ?: return Result.failure(IllegalArgumentException("Allocated student not found."))

            if (studentCodeInput.isNotBlank() && !student.studentCode.equals(studentCodeInput.trim(), ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("Student code does not match this individual link."))
            }
            if (passcodeInput.isNotBlank() && student.passcode != passcodeInput.trim()) {
                return Result.failure(IllegalArgumentException("Invalid student passcode."))
            }
            return validateExamWindowAndRecordLogin(exam, student, tokenSession)
        }

        val extractedCode = trimmedInput.substringAfterLast("/join/", trimmedInput)
            .substringBefore("?")
            .trim()
            .uppercase(Locale.US)

        val exam = dao.getExamByAccessCode(extractedCode)
            ?: return Result.failure(IllegalArgumentException("No examination found for code '$extractedCode'."))

        if (studentCodeInput.isBlank() || passcodeInput.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your Student Code and Passcode."))
        }

        val student = dao.getStudentByCode(studentCodeInput.trim())
            ?: return Result.failure(IllegalArgumentException("Student '${studentCodeInput.trim()}' is not registered."))

        if (student.passcode != passcodeInput.trim()) {
            logAudit("STUDENT", "${student.fullName} (${student.studentCode})", "LOGIN_FAILED", "Incorrect passcode attempt for '${exam.title}'.")
            return Result.failure(IllegalArgumentException("Incorrect passcode for ${student.studentCode}."))
        }

        val session = dao.getSessionForExamAndStudent(exam.id, student.id)
            ?: return Result.failure(IllegalArgumentException("You are not allocated to '${exam.title}'. Contact the Host."))

        return validateExamWindowAndRecordLogin(exam, student, session)
    }

    private suspend fun validateExamWindowAndRecordLogin(
        exam: ExamEntity,
        student: StudentEntity,
        session: ExamSessionEntity
    ): Result<StudentJoinResult> {
        val now = System.currentTimeMillis()
        when (exam.examStatus()) {
            ExamStatus.DRAFT -> return Result.failure(IllegalStateException("This examination is still in Draft status."))
            ExamStatus.SCHEDULED -> {
                if (now < exam.scheduledStartMillis) {
                    return Result.failure(IllegalStateException("Examination has not opened yet. Scheduled start: ${formatShortTime(exam.scheduledStartMillis)}"))
                }
            }
            ExamStatus.COMPLETED -> {
                if (session.sessionStatus() != SessionStatus.COMPLETED) {
                    return Result.failure(IllegalStateException("This examination window has closed."))
                }
            }
            ExamStatus.LIVE -> Unit
        }

        val updatedSession = session.copy(
            loginTimeMillis = session.loginTimeMillis ?: now,
            lastActivityMillis = now,
            connectionStatus = ConnectionState.ONLINE.name
        )
        dao.updateSession(updatedSession)
        logAudit("STUDENT", "${student.fullName} (${student.studentCode})", "STUDENT_LOGIN", "Authenticated for '${exam.title}'.")
        return Result.success(StudentJoinResult(exam = exam, student = student, session = updatedSession))
    }

    suspend fun startStudentExam(sessionId: Long): ExamSessionEntity? {
        val session = dao.getSessionById(sessionId) ?: return null
        if (session.sessionStatus() == SessionStatus.COMPLETED) return session
        val now = System.currentTimeMillis()
        val questions = dao.getQuestionsForExam(session.examId)
        var updated = session.copy(
            status = SessionStatus.ACTIVE.name,
            startedAtMillis = session.startedAtMillis ?: now,
            lastActivityMillis = now,
            totalQuestions = questions.size,
            connectionStatus = ConnectionState.ONLINE.name
        )

        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            try {
                updated = serverClient.getApi(prefs.localServerUrl).startSession(sessionId).toEntity()
            } catch (e: Exception) {
                Log.w(TAG, "Remote startSession failed, keeping local state: ${e.message}")
            }
        }

        dao.updateSession(updated)
        val student = dao.getStudentById(session.studentId)
        val exam = dao.getExamById(session.examId)
        logAudit(
            "STUDENT",
            "${student?.fullName ?: "Student"} (${student?.studentCode ?: session.studentId})",
            "EXAM_STARTED",
            "Started '${exam?.title ?: "Exam"}'."
        )
        return updated
    }

    suspend fun saveStudentAnswer(
        sessionId: Long,
        questionId: Long,
        selectedIndices: Set<Int>,
        markedForReview: Boolean,
        currentQuestionIndex: Int
    ) {
        val now = System.currentTimeMillis()
        val existing = dao.getAnswerForSessionAndQuestion(sessionId, questionId)
        val sortedList = selectedIndices.sorted()
        val serialized = sortedList.joinToString(",")
        val entity = existing?.copy(
            selectedIndicesSerialized = serialized,
            markedForReview = markedForReview,
            savedAtMillis = now
        ) ?: StudentAnswerEntity(
            sessionId = sessionId,
            questionId = questionId,
            selectedIndicesSerialized = serialized,
            markedForReview = markedForReview,
            savedAtMillis = now
        )
        dao.upsertAnswer(entity)

        val allAnswers = dao.getAnswersForSession(sessionId)
        val answeredCount = allAnswers.count { it.selectedIndicesSerialized.isNotBlank() }
        val session = dao.getSessionById(sessionId) ?: return
        var updatedSession = session.copy(
            currentQuestionIndex = currentQuestionIndex,
            answeredCount = answeredCount,
            lastActivityMillis = now,
            connectionStatus = ConnectionState.ONLINE.name
        )

        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            try {
                updatedSession = serverClient.getApi(prefs.localServerUrl).saveAnswer(
                    sessionId,
                    SaveAnswerRequest(
                        questionId = questionId,
                        selectedIndices = sortedList,
                        markedForReview = markedForReview,
                        currentQuestionIndex = currentQuestionIndex
                    )
                ).toEntity()
            } catch (e: Exception) {
                Log.w(TAG, "Remote saveAnswer failed, saved locally: ${e.message}")
            }
        }
        dao.updateSession(updatedSession)
    }

    suspend fun updateCurrentQuestionAndHeartbeat(sessionId: Long, questionIndex: Int, elapsedSeconds: Int) {
        val session = dao.getSessionById(sessionId) ?: return
        if (session.sessionStatus() != SessionStatus.ACTIVE) return
        dao.updateSession(
            session.copy(
                currentQuestionIndex = questionIndex,
                timeSpentSeconds = elapsedSeconds,
                lastActivityMillis = System.currentTimeMillis()
            )
        )
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            try {
                serverClient.getApi(prefs.localServerUrl).sendHeartbeat(
                    sessionId,
                    HeartbeatRequest(currentQuestionIndex = questionIndex, elapsedSeconds = elapsedSeconds)
                )
            } catch (e: Exception) {
                Log.w(TAG, "Remote heartbeat failed: ${e.message}")
            }
        }
    }

    suspend fun recordTabSwitch(sessionId: Long) {
        val session = dao.getSessionById(sessionId) ?: return
        if (session.sessionStatus() != SessionStatus.ACTIVE) return
        val newCount = session.tabSwitchCount + 1
        var updated = session.copy(
            tabSwitchCount = newCount,
            connectionStatus = ConnectionState.ONLINE.name,
            lastActivityMillis = System.currentTimeMillis()
        )
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            try {
                updated = serverClient.getApi(prefs.localServerUrl).reportFocusAlert(sessionId).toEntity()
            } catch (e: Exception) {
                Log.w(TAG, "Remote focus alert failed: ${e.message}")
            }
        }
        dao.updateSession(updated)
        val student = dao.getStudentById(session.studentId)
        logAudit(
            "SYSTEM",
            "Proctor Engine",
            "TAB_SWITCH_DETECTED",
            "${student?.fullName ?: "Student"} (${student?.studentCode ?: ""}) left exam focus (Count: ${updated.tabSwitchCount})."
        )
    }

    suspend fun submitExam(sessionId: Long, autoSubmitted: Boolean): ExamSessionEntity? {
        val session = dao.getSessionById(sessionId) ?: return null
        if (session.sessionStatus() == SessionStatus.COMPLETED) return session

        val exam = dao.getExamById(session.examId) ?: return null
        val questions = dao.getQuestionsForExam(exam.id)
        val answersMap = dao.getAnswersForSession(sessionId).associateBy { it.questionId }

        var totalScore = 0.0
        var maxScore = 0.0
        var answeredCount = 0

        for (question in questions) {
            maxScore += question.marks
            val answer = answersMap[question.id]
            val selected = answer?.selectedIndicesSet() ?: emptySet()
            val correct = question.correctIndicesSet()

            if (selected.isNotEmpty()) {
                answeredCount++
                val isCorrect = selected == correct
                val awarded = if (isCorrect) {
                    question.marks
                } else {
                    if (exam.negativeMarkingEnabled) -question.negativeMarks else 0.0
                }
                totalScore += awarded
                if (answer != null) {
                    dao.upsertAnswer(answer.copy(isCorrect = isCorrect, marksAwarded = awarded))
                }
            } else {
                if (answer != null) {
                    dao.upsertAnswer(answer.copy(isCorrect = false, marksAwarded = 0.0))
                }
            }
        }

        val roundedScore = (totalScore * 100.0).roundToInt() / 100.0
        val percentage = if (maxScore > 0) (roundedScore / maxScore) * 100.0 else 0.0
        val passed = percentage >= exam.passingPercentage
        val now = System.currentTimeMillis()

        var completedSession = session.copy(
            status = SessionStatus.COMPLETED.name,
            submittedAtMillis = now,
            lastActivityMillis = now,
            answeredCount = answeredCount,
            totalQuestions = questions.size,
            score = roundedScore,
            maxScore = maxScore,
            passed = passed,
            autoSubmitted = autoSubmitted,
            connectionStatus = ConnectionState.ONLINE.name
        )

        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            try {
                completedSession = serverClient.getApi(prefs.localServerUrl)
                    .submitExam(sessionId, SubmitExamRequest(autoSubmitted = autoSubmitted))
                    .toEntity()
            } catch (e: Exception) {
                Log.w(TAG, "Remote submitExam failed, evaluated locally: ${e.message}")
            }
        }

        dao.updateSession(completedSession)

        val student = dao.getStudentById(session.studentId)
        val modeLabel = if (autoSubmitted) "auto-submitted on timer expiry" else "submitted manually"
        logAudit(
            "STUDENT",
            "${student?.fullName ?: "Student"} (${student?.studentCode ?: ""})",
            "EXAM_SUBMITTED",
            "'${exam.title}' $modeLabel. Score: ${completedSession.score}/${completedSession.maxScore} (${if (completedSession.passed) "PASSED" else "FAILED"})."
        )
        return completedSession
    }

    // --- Live Activity Simulation Helper (Single-Device Local Monitoring Demo) ---

    suspend fun simulateLiveActivityPulse(examId: Long) {
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            pullServerDataToLocal()
            return
        }
        val sessions = dao.observeSessionsForExam(examId).first()
        val now = System.currentTimeMillis()
        for (session in sessions) {
            when (session.sessionStatus()) {
                SessionStatus.ACTIVE -> {
                    val nextAnswered = (session.answeredCount + 1).coerceAtMost(session.totalQuestions)
                    val nextTime = session.timeSpentSeconds + 35
                    dao.updateSession(
                        session.copy(
                            answeredCount = nextAnswered,
                            currentQuestionIndex = (nextAnswered - 1).coerceAtLeast(0),
                            timeSpentSeconds = nextTime,
                            lastActivityMillis = now,
                            connectionStatus = ConnectionState.ONLINE.name
                        )
                    )
                }
                SessionStatus.NOT_STARTED -> {
                    if (Random.nextFloat() < 0.35f) {
                        dao.updateSession(
                            session.copy(
                                status = SessionStatus.ACTIVE.name,
                                loginTimeMillis = now - 30_000L,
                                startedAtMillis = now - 15_000L,
                                lastActivityMillis = now,
                                answeredCount = 1,
                                currentQuestionIndex = 1,
                                timeSpentSeconds = 15,
                                connectionStatus = ConnectionState.ONLINE.name
                            )
                        )
                    }
                }
                SessionStatus.COMPLETED -> Unit
            }
        }
        val actor = hostPreferences.first().activeStaffName
        logAudit("SYSTEM", actor, "MONITOR_REFRESH", "Live session heartbeat synced for exam #$examId.")
    }

    // --- Staff RBAC ---

    suspend fun addStaffRole(name: String, email: String, role: StaffRole) {
        val actor = hostPreferences.first().activeStaffName
        dao.insertStaffRole(StaffRoleEntity(name = name.trim(), email = email.trim(), role = role.name, active = true))
        logAudit("HOST", actor, "STAFF_ADDED", "Added ${role.label}: $name.")
        syncIfServerEnabled()
    }

    suspend fun toggleStaffActive(staff: StaffRoleEntity) {
        dao.updateStaffRole(staff.copy(active = !staff.active))
        syncIfServerEnabled()
    }

    suspend fun deleteStaffRole(staff: StaffRoleEntity) {
        dao.deleteStaffRole(staff)
        syncIfServerEnabled()
    }

    // --- Reports & Export ---

    suspend fun buildExamReportCsv(examId: Long): String {
        val exam = dao.getExamById(examId) ?: return ""
        val sessions = dao.observeSessionsForExam(examId).first()
        val students = dao.observeAllStudents().first().associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("Exam Title,${csvEscape(exam.title)}")
        sb.appendLine("Access Code,${exam.accessCode},Passing %,${exam.passingPercentage}%")
        sb.appendLine()
        sb.appendLine("Student Code,Full Name,Cohort,Status,Answered,Total Questions,Score,Max Score,Percentage,Outcome,Time Spent (s),Tab Switches,Submitted At")
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        for (s in sessions) {
            val stu = students[s.studentId]
            val pct = if (s.maxScore > 0) ((s.score / s.maxScore) * 100).roundToInt() else 0
            val outcome = if (s.sessionStatus() == SessionStatus.COMPLETED) {
                if (s.passed) "PASS" else "FAIL"
            } else s.sessionStatus().label
            val submittedStr = s.submittedAtMillis?.let { fmt.format(Date(it)) } ?: "-"
            sb.appendLine(
                listOf(
                    csvEscape(stu?.studentCode ?: "N/A"),
                    csvEscape(stu?.fullName ?: "Unknown"),
                    csvEscape(stu?.cohortGroup ?: "-"),
                    csvEscape(s.sessionStatus().label),
                    s.answeredCount.toString(),
                    s.totalQuestions.toString(),
                    s.score.toString(),
                    s.maxScore.toString(),
                    "$pct%",
                    outcome,
                    s.timeSpentSeconds.toString(),
                    s.tabSwitchCount.toString(),
                    csvEscape(submittedStr)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private suspend fun syncIfServerEnabled() {
        val prefs = hostPreferences.first()
        if (prefs.localServerEnabled) {
            pushLocalDataToServer()
        }
    }

    private suspend fun logAudit(actorRole: String, actorName: String, action: String, details: String) {
        dao.insertAuditLog(
            AuditLogEntity(
                actorRole = actorRole,
                actorName = actorName,
                action = action,
                details = details
            )
        )
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun generateAccessCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun formatShortTime(millis: Long): String {
        return SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(millis))
    }

    companion object {
        private const val TAG = "CbtRepository"
    }
}

// --- DTO <-> Room Entity Mappers ---

private fun QuestionEntity.toDto() = QuestionDto(
    id = id,
    prompt = prompt,
    type = type,
    topic = topic,
    difficulty = difficulty,
    options = optionsList(),
    correctIndices = correctIndicesSet().sorted(),
    marks = marks,
    negativeMarks = negativeMarks,
    explanation = explanation,
    createdAt = createdAt
)

private fun QuestionDto.toEntity() = QuestionEntity(
    id = id,
    prompt = prompt,
    type = type,
    topic = topic,
    difficulty = difficulty,
    optionsSerialized = options.joinToString(QuestionEntity.OPTION_DELIMITER),
    correctIndicesSerialized = correctIndices.joinToString(","),
    marks = marks,
    negativeMarks = negativeMarks,
    explanation = explanation,
    createdAt = createdAt
)

private fun ExamEntity.toDto() = ExamDto(
    id = id,
    title = title,
    instructions = instructions,
    durationMinutes = durationMinutes,
    totalMarks = totalMarks,
    negativeMarkingEnabled = negativeMarkingEnabled,
    negativeMarksPerWrong = negativeMarksPerWrong,
    passingPercentage = passingPercentage,
    scheduledStartMillis = scheduledStartMillis,
    scheduledEndMillis = scheduledEndMillis,
    status = status,
    accessCode = accessCode,
    examLink = examLink,
    randomizeQuestions = randomizeQuestions,
    randomizeOptions = randomizeOptions,
    resultsVisibleToStudents = resultsVisibleToStudents,
    fullScreenAntiCheatEnabled = fullScreenAntiCheatEnabled,
    createdAt = createdAt
)

private fun ExamDto.toEntity() = ExamEntity(
    id = id,
    title = title,
    instructions = instructions,
    durationMinutes = durationMinutes,
    totalMarks = totalMarks,
    negativeMarkingEnabled = negativeMarkingEnabled,
    negativeMarksPerWrong = negativeMarksPerWrong,
    passingPercentage = passingPercentage,
    scheduledStartMillis = scheduledStartMillis,
    scheduledEndMillis = scheduledEndMillis,
    status = status,
    accessCode = accessCode,
    examLink = examLink,
    randomizeQuestions = randomizeQuestions,
    randomizeOptions = randomizeOptions,
    resultsVisibleToStudents = resultsVisibleToStudents,
    fullScreenAntiCheatEnabled = fullScreenAntiCheatEnabled,
    createdAt = createdAt
)

private fun StudentEntity.toDto() = StudentDto(
    id = id,
    studentCode = studentCode,
    fullName = fullName,
    email = email,
    slNo = slNo,
    className = className,
    sectionName = sectionName,
    cohortGroup = cohortGroup,
    passcode = passcode,
    createdAt = createdAt
)

private fun StudentDto.toEntity() = StudentEntity(
    id = id,
    studentCode = studentCode,
    fullName = fullName,
    email = email,
    slNo = slNo,
    className = className,
    sectionName = sectionName,
    cohortGroup = cohortGroup,
    passcode = passcode,
    createdAt = createdAt
)

private fun ExamSessionEntity.toDto() = ExamSessionDto(
    id = id,
    examId = examId,
    studentId = studentId,
    individualLinkToken = individualLinkToken,
    status = status,
    loginTimeMillis = loginTimeMillis,
    startedAtMillis = startedAtMillis,
    submittedAtMillis = submittedAtMillis,
    lastActivityMillis = lastActivityMillis,
    currentQuestionIndex = currentQuestionIndex,
    answeredCount = answeredCount,
    totalQuestions = totalQuestions,
    score = score,
    maxScore = maxScore,
    passed = passed,
    tabSwitchCount = tabSwitchCount,
    inactivityAlerts = inactivityAlerts,
    connectionStatus = connectionStatus,
    timeSpentSeconds = timeSpentSeconds,
    autoSubmitted = autoSubmitted
)

private fun ExamSessionDto.toEntity() = ExamSessionEntity(
    id = id,
    examId = examId,
    studentId = studentId,
    individualLinkToken = individualLinkToken,
    status = status,
    loginTimeMillis = loginTimeMillis,
    startedAtMillis = startedAtMillis,
    submittedAtMillis = submittedAtMillis,
    lastActivityMillis = lastActivityMillis,
    currentQuestionIndex = currentQuestionIndex,
    answeredCount = answeredCount,
    totalQuestions = totalQuestions,
    score = score,
    maxScore = maxScore,
    passed = passed,
    tabSwitchCount = tabSwitchCount,
    inactivityAlerts = inactivityAlerts,
    connectionStatus = connectionStatus,
    timeSpentSeconds = timeSpentSeconds,
    autoSubmitted = autoSubmitted
)

private fun StudentAnswerEntity.toDto() = StudentAnswerDto(
    id = id,
    sessionId = sessionId,
    questionId = questionId,
    selectedIndices = selectedIndicesSet().sorted(),
    markedForReview = markedForReview,
    isCorrect = isCorrect,
    marksAwarded = marksAwarded,
    savedAtMillis = savedAtMillis
)

private fun StudentAnswerDto.toEntity() = StudentAnswerEntity(
    id = id,
    sessionId = sessionId,
    questionId = questionId,
    selectedIndicesSerialized = selectedIndices.joinToString(","),
    markedForReview = markedForReview,
    isCorrect = isCorrect,
    marksAwarded = marksAwarded,
    savedAtMillis = savedAtMillis
)

private fun AuditLogEntity.toDto() = AuditLogDto(
    id = id,
    actorRole = actorRole,
    actorName = actorName,
    action = action,
    details = details,
    timestampMillis = timestampMillis
)

private fun AuditLogDto.toEntity() = AuditLogEntity(
    id = id,
    actorRole = actorRole,
    actorName = actorName,
    action = action,
    details = details,
    timestampMillis = timestampMillis
)

private fun StaffRoleEntity.toDto() = StaffRoleDto(
    id = id,
    name = name,
    email = email,
    role = role,
    active = active
)

private fun StaffRoleDto.toEntity() = StaffRoleEntity(
    id = id,
    name = name,
    email = email,
    role = role,
    active = active
)
