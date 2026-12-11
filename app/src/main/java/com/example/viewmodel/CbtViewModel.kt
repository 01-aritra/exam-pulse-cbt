package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuditLogEntity
import com.example.data.CbtRepository
import com.example.data.ClassEntity
import com.example.data.ExamEntity
import com.example.data.ExamQuestionCrossRef
import com.example.data.ExamSessionEntity
import com.example.data.ExamStatus
import com.example.data.HostPreferences
import com.example.data.QuestionEntity
import com.example.data.QuestionType
import com.example.data.SectionEntity
import com.example.data.SessionStatus
import com.example.data.StaffRole
import com.example.data.StaffRoleEntity
import com.example.data.StudentAnswerEntity
import com.example.data.StudentEntity
import com.example.data.StudentJoinResult
import com.example.network.WsConnectionStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class ExamQuestionDisplay(
    val question: QuestionEntity,
    val displayOptions: List<String>,
    val originalIndexByDisplayIndex: List<Int>,
    val displayIndexByOriginalIndex: Map<Int, Int>
)

data class StudentRunnerUiState(
    val activeJoin: StudentJoinResult? = null,
    val orderedQuestions: List<ExamQuestionDisplay> = emptyList(),
    val currentQuestionIndex: Int = 0,
    val remainingSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val isRunning: Boolean = false,
    val autoSavedAtMillis: Long? = null,
    val showIntegrityWarning: Boolean = false,
    val joinError: String? = null,
    val isJoining: Boolean = false,
    val isSamplePreview: Boolean = false,
    val samplePreviewAnswers: Map<Long, StudentAnswerEntity> = emptyMap()
)

data class ServerSyncState(
    val wsStatus: WsConnectionStatus = WsConnectionStatus.DISCONNECTED,
    val isSyncing: Boolean = false,
    val testResultMessage: String? = null,
    val testSucceeded: Boolean? = null
)

data class HostUiState(
    val exams: List<ExamEntity> = emptyList(),
    val questions: List<QuestionEntity> = emptyList(),
    val examQuestionRefs: List<ExamQuestionCrossRef> = emptyList(),
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val students: List<StudentEntity> = emptyList(),
    val sessions: List<ExamSessionEntity> = emptyList(),
    val answers: List<StudentAnswerEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val staffRoles: List<StaffRoleEntity> = emptyList(),
    val preferences: HostPreferences = HostPreferences(),
    val selectedMonitorExamId: Long? = null,
    val selectedReportExamId: Long? = null,
    val statusMessage: String? = null
)

class CbtViewModel(
    private val repository: CbtRepository
) : ViewModel() {

    private val _selectedMonitorExamId = MutableStateFlow<Long?>(null)
    private val _selectedReportExamId = MutableStateFlow<Long?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private val _studentRunnerState = MutableStateFlow(StudentRunnerUiState())
    val studentRunnerState: StateFlow<StudentRunnerUiState> = _studentRunnerState.asStateFlow()

    private val _serverSyncState = MutableStateFlow(ServerSyncState())
    val serverSyncState: StateFlow<ServerSyncState> = _serverSyncState.asStateFlow()

    private val _deepLinkExamInput = MutableStateFlow<String?>(null)
    val deepLinkExamInput: StateFlow<String?> = _deepLinkExamInput.asStateFlow()

    private var timerJob: Job? = null

    private val academicRosterFlow = combine(
        repository.allClasses,
        repository.allSections,
        repository.allStudents
    ) { classes, sections, students ->
        Triple(classes, sections, students)
    }

    val hostUiState: StateFlow<HostUiState> = combine(
        repository.allExams,
        repository.allQuestions,
        repository.allExamQuestionRefs,
        academicRosterFlow,
        repository.allSessions,
        repository.allAnswers,
        repository.auditLogs,
        repository.staffRoles,
        repository.hostPreferences,
        _selectedMonitorExamId,
        _selectedReportExamId,
        _statusMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val exams = values[0] as List<ExamEntity>
        @Suppress("UNCHECKED_CAST")
        val questions = values[1] as List<QuestionEntity>
        @Suppress("UNCHECKED_CAST")
        val refs = values[2] as List<ExamQuestionCrossRef>
        @Suppress("UNCHECKED_CAST")
        val roster = values[3] as Triple<List<ClassEntity>, List<SectionEntity>, List<StudentEntity>>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[4] as List<ExamSessionEntity>
        @Suppress("UNCHECKED_CAST")
        val answers = values[5] as List<StudentAnswerEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[6] as List<AuditLogEntity>
        @Suppress("UNCHECKED_CAST")
        val staff = values[7] as List<StaffRoleEntity>
        val prefs = values[8] as HostPreferences
        val monId = values[9] as Long?
        val repId = values[10] as Long?
        val msg = values[11] as String?

        val defaultLiveExamId = exams.firstOrNull { it.examStatus() == ExamStatus.LIVE }?.id ?: exams.firstOrNull()?.id
        HostUiState(
            exams = exams,
            questions = questions,
            examQuestionRefs = refs,
            classes = roster.first,
            sections = roster.second,
            students = roster.third,
            sessions = sessions,
            answers = answers,
            auditLogs = logs,
            staffRoles = staff,
            preferences = prefs,
            selectedMonitorExamId = monId ?: defaultLiveExamId,
            selectedReportExamId = repId ?: defaultLiveExamId,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HostUiState()
    )

    init {
        viewModelScope.launch {
            repository.initializeSeedData()
            repository.ensureWebSocketConnected("HOST")
        }
        viewModelScope.launch {
            repository.wsStatus.collect { status ->
                _serverSyncState.update { it.copy(wsStatus = status) }
            }
        }
        viewModelScope.launch {
            repository.wsEvents.collect { event ->
                repository.applyWsMonitorEvent(event)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(6_000L)
                val prefs = hostUiState.value.preferences
                val wsConnected = _serverSyncState.value.wsStatus == WsConnectionStatus.CONNECTED
                val inActiveExam = _studentRunnerState.value.isRunning
                if (prefs.localServerEnabled && !wsConnected && !inActiveExam) {
                    repository.pullServerDataToLocal()
                }
            }
        }
    }

    fun selectMonitorExam(examId: Long) {
        _selectedMonitorExamId.value = examId
    }

    fun selectReportExam(examId: Long) {
        _selectedReportExamId.value = examId
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissLocalBanner() {
        viewModelScope.launch { repository.dismissLocalBanner() }
    }

    fun switchStaffRole(name: String, role: StaffRole) {
        viewModelScope.launch {
            repository.setActiveStaff(name, role)
            _statusMessage.value = "Switched active console role to ${role.label}"
        }
    }

    // --- Local Server Actions ---

    fun saveServerConfig(enabled: Boolean, url: String) {
        viewModelScope.launch {
            repository.setLocalServerConfig(enabled, url)
            _statusMessage.value = if (enabled) "Connected to local server ($url)" else "Switched to on-device mode"
        }
    }

    fun applyIncomingExamLink(uriString: String) {
        viewModelScope.launch {
            val resolvedInput = repository.applyIncomingExamLink(uriString)
            if (!resolvedInput.isNullOrBlank()) {
                _deepLinkExamInput.value = resolvedInput
            }
        }
    }

    fun clearDeepLinkExamInput() {
        _deepLinkExamInput.value = null
    }

    fun testServerConnection(url: String) {
        viewModelScope.launch {
            _serverSyncState.update { it.copy(isSyncing = true, testResultMessage = null) }
            val result = repository.testLocalServer(url)
            result.fold(
                onSuccess = { health ->
                    _serverSyncState.update {
                        it.copy(
                            isSyncing = false,
                            testSucceeded = true,
                            testResultMessage = "Connected: ${health.service} (${health.database})"
                        )
                    }
                },
                onFailure = { err ->
                    _serverSyncState.update {
                        it.copy(
                            isSyncing = false,
                            testSucceeded = false,
                            testResultMessage = err.message ?: "Unable to reach server"
                        )
                    }
                }
            )
        }
    }

    fun pushToServer() {
        viewModelScope.launch {
            _serverSyncState.update { it.copy(isSyncing = true) }
            val res = repository.pushLocalDataToServer()
            _serverSyncState.update {
                it.copy(
                    isSyncing = false,
                    testSucceeded = res.isSuccess,
                    testResultMessage = res.fold(onSuccess = { msg -> msg }, onFailure = { err -> err.message })
                )
            }
            res.onSuccess { _statusMessage.value = it }
        }
    }

    fun pullFromServer() {
        viewModelScope.launch {
            _serverSyncState.update { it.copy(isSyncing = true) }
            val res = repository.pullServerDataToLocal()
            _serverSyncState.update {
                it.copy(
                    isSyncing = false,
                    testSucceeded = res.isSuccess,
                    testResultMessage = res.fold(onSuccess = { msg -> msg }, onFailure = { err -> err.message })
                )
            }
            res.onSuccess { _statusMessage.value = it }
        }
    }

    // --- Question Bank Actions ---

    fun saveQuestion(question: QuestionEntity) {
        viewModelScope.launch {
            repository.saveQuestion(question)
            _statusMessage.value = if (question.id == 0L) "Question added to bank" else "Question updated"
        }
    }

    fun deleteQuestion(questionId: Long) {
        viewModelScope.launch {
            repository.deleteQuestion(questionId)
            _statusMessage.value = "Question removed"
        }
    }

    // --- Exam Actions ---

    fun saveExam(
        exam: ExamEntity,
        selectedQuestionIds: List<Long>,
        allocatedStudentIds: List<Long>
    ) {
        viewModelScope.launch {
            val savedId = repository.saveExamWithQuestionsAndStudents(exam, selectedQuestionIds, allocatedStudentIds)
            _selectedMonitorExamId.value = savedId
            _selectedReportExamId.value = savedId
            _statusMessage.value = "Saved '${exam.title}'"
        }
    }

    fun saveTimedExamWithQuestions(
        exam: ExamEntity,
        questionsInOrder: List<QuestionEntity>,
        allocatedStudentIds: List<Long>,
        onSaved: (ExamEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val savedExam = repository.saveExamWithQuestionEntities(exam, questionsInOrder, allocatedStudentIds)
            _selectedMonitorExamId.value = savedExam.id
            _selectedReportExamId.value = savedExam.id
            _statusMessage.value = "Created '${savedExam.title}' • Shareable link ready"
            onSaved(savedExam)
        }
    }

    fun updateExamStatus(exam: ExamEntity, status: ExamStatus) {
        viewModelScope.launch {
            repository.updateExamStatus(exam, status)
            _statusMessage.value = "'${exam.title}' marked ${status.label}"
        }
    }

    fun deleteExam(exam: ExamEntity) {
        viewModelScope.launch {
            repository.deleteExam(exam)
            _statusMessage.value = "Deleted '${exam.title}'"
        }
    }

    fun simulateLivePulse(examId: Long) {
        viewModelScope.launch {
            repository.simulateLiveActivityPulse(examId)
            _statusMessage.value = "Live monitor activity synced"
        }
    }

    // --- Class, Section & Student Management Actions ---

    fun createClass(name: String) {
        viewModelScope.launch {
            val res = repository.createClass(name)
            _statusMessage.value = res.fold(
                onSuccess = { "Created class '${name.trim()}'" },
                onFailure = { it.message ?: "Failed to create class" }
            )
        }
    }

    fun addSection(classId: Long, sectionName: String) {
        viewModelScope.launch {
            val res = repository.addSection(classId, sectionName)
            _statusMessage.value = res.fold(
                onSuccess = { "Added section '${sectionName.trim()}'" },
                onFailure = { it.message ?: "Failed to add section" }
            )
        }
    }

    fun deleteClass(classEntity: ClassEntity) {
        viewModelScope.launch {
            repository.deleteClass(classEntity)
            _statusMessage.value = "Deleted class '${classEntity.name}'"
        }
    }

    fun deleteSection(sectionEntity: SectionEntity) {
        viewModelScope.launch {
            repository.deleteSection(sectionEntity)
            _statusMessage.value = "Removed section '${sectionEntity.name}'"
        }
    }

    fun saveStudent(student: StudentEntity) {
        viewModelScope.launch {
            val res = repository.saveStudent(student)
            _statusMessage.value = res.fold(
                onSuccess = { if (student.id == 0L) "Registered ${student.fullName} (${student.studentCode})" else "Updated ${student.fullName}" },
                onFailure = { it.message ?: "Failed to save student" }
            )
        }
    }

    fun deleteStudent(student: StudentEntity) {
        viewModelScope.launch {
            repository.deleteStudent(student)
            _statusMessage.value = "Removed ${student.fullName}"
        }
    }

    fun importStudentsCsv(csvText: String, className: String = "", sectionName: String = "") {
        viewModelScope.launch {
            val res = repository.importStudentsCsv(csvText, className, sectionName)
            _statusMessage.value = res.fold(
                onSuccess = { count -> "Imported $count student(s) (Password: 123456)" },
                onFailure = { it.message ?: "CSV import failed" }
            )
        }
    }

    suspend fun generateClassSectionRosterCsv(className: String?, sectionName: String?): String =
        repository.buildClassSectionRosterCsv(className, sectionName)

    fun allocateStudentsToExam(examId: Long, studentIds: List<Long>) {
        viewModelScope.launch {
            repository.allocateStudentsToExam(examId, studentIds)
            _statusMessage.value = "Allocated ${studentIds.size} student(s)"
        }
    }

    // --- Staff RBAC ---

    fun addStaffRole(name: String, email: String, role: StaffRole) {
        viewModelScope.launch {
            repository.addStaffRole(name, email, role)
            _statusMessage.value = "Added $name (${role.label})"
        }
    }

    fun toggleStaffActive(staff: StaffRoleEntity) {
        viewModelScope.launch { repository.toggleStaffActive(staff) }
    }

    fun deleteStaffRole(staff: StaffRoleEntity) {
        viewModelScope.launch { repository.deleteStaffRole(staff) }
    }

    suspend fun generateCsvReport(examId: Long): String = repository.buildExamReportCsv(examId)

    fun generateExamCode(): String = repository.generateAccessCode()

    // --- Student Exam Runner Flow ---

    fun joinExam(codeOrLink: String, studentCode: String, passcode: String) {
        viewModelScope.launch {
            _studentRunnerState.update { it.copy(isJoining = true, joinError = null) }
            val result = repository.authenticateStudentJoin(codeOrLink, studentCode, passcode)
            result.fold(
                onSuccess = { join ->
                    val rawQuestions = repository.observeQuestionsForExam(join.exam.id).first()
                    val orderedQuestions = buildDisplayQuestions(join.exam, join.session.id, rawQuestions)
                    val totalDurationSec = (join.exam.durationMinutes * 60).coerceAtLeast(60)
                    val remaining = (totalDurationSec - join.session.timeSpentSeconds).coerceAtLeast(10)
                    _studentRunnerState.value = StudentRunnerUiState(
                        activeJoin = join,
                        orderedQuestions = orderedQuestions,
                        currentQuestionIndex = join.session.currentQuestionIndex.coerceIn(0, (orderedQuestions.size - 1).coerceAtLeast(0)),
                        remainingSeconds = remaining,
                        elapsedSeconds = join.session.timeSpentSeconds,
                        isRunning = join.session.sessionStatus() == SessionStatus.ACTIVE,
                        isJoining = false
                    )
                    if (join.session.sessionStatus() == SessionStatus.ACTIVE) {
                        startCountdownTimer()
                    }
                },
                onFailure = { error ->
                    _studentRunnerState.update {
                        it.copy(isJoining = false, joinError = error.message ?: "Unable to authenticate")
                    }
                }
            )
        }
    }

    fun openSampleExamPreview(examId: Long? = null) {
        viewModelScope.launch {
            val currentState = hostUiState.value
            val targetExam = currentState.exams.find { it.id == examId }
                ?: currentState.exams.firstOrNull { it.examStatus() == ExamStatus.LIVE }
                ?: currentState.exams.firstOrNull()

            val sampleExam = targetExam ?: ExamEntity(
                id = -1L,
                title = "Sample Online Examination",
                instructions = "Interactive preview of the student exam experience.",
                durationMinutes = 15,
                totalMarks = 6.0,
                negativeMarkingEnabled = false,
                passingPercentage = 50,
                status = ExamStatus.LIVE.name,
                accessCode = "DEMO26",
                examLink = "https://exampulse.cbt/join/DEMO26"
            )

            val rawQuestions = if (targetExam != null) {
                repository.observeQuestionsForExam(targetExam.id).first()
            } else {
                emptyList()
            }.ifEmpty {
                val delim = QuestionEntity.OPTION_DELIMITER
                listOf(
                    QuestionEntity(
                        id = -101L,
                        prompt = "Which data structure operates in Last-In, First-Out (LIFO) order?",
                        type = QuestionType.MCQ.name,
                        topic = "Sample Question",
                        optionsSerialized = listOf("Queue", "Stack", "Binary Heap", "Hash Table").joinToString(delim),
                        correctIndicesSerialized = "1",
                        marks = 2.0
                    ),
                    QuestionEntity(
                        id = -102L,
                        prompt = "Select ALL protocols that operate at the Transport Layer of the OSI model.",
                        type = QuestionType.MULTIPLE_SELECT.name,
                        topic = "Networking",
                        optionsSerialized = listOf("TCP", "HTTP", "UDP", "DNS").joinToString(delim),
                        correctIndicesSerialized = "0,2",
                        marks = 2.0
                    ),
                    QuestionEntity(
                        id = -103L,
                        prompt = "HTTP status code 200 indicates that a request has succeeded.",
                        type = QuestionType.TRUE_FALSE.name,
                        topic = "Web Basics",
                        optionsSerialized = listOf("True", "False").joinToString(delim),
                        correctIndicesSerialized = "0",
                        marks = 2.0
                    )
                )
            }

            val sampleStudent = currentState.students.firstOrNull() ?: StudentEntity(
                id = -1L,
                studentCode = "ADM-2026-001",
                fullName = "Sample Candidate",
                slNo = 1,
                className = "Class 10",
                sectionName = "Section A",
                cohortGroup = "Class 10 • Section A",
                passcode = "123456"
            )
            val sampleSession = ExamSessionEntity(
                id = -999L,
                examId = sampleExam.id,
                studentId = sampleStudent.id,
                individualLinkToken = "SAMPLE-PREVIEW",
                status = SessionStatus.ACTIVE.name,
                loginTimeMillis = System.currentTimeMillis(),
                startedAtMillis = System.currentTimeMillis(),
                lastActivityMillis = System.currentTimeMillis(),
                totalQuestions = rawQuestions.size,
                maxScore = rawQuestions.sumOf { it.marks }
            )
            val ordered = buildDisplayQuestions(sampleExam, sampleSession.id, rawQuestions)
            timerJob?.cancel()
            _studentRunnerState.value = StudentRunnerUiState(
                activeJoin = StudentJoinResult(sampleExam, sampleStudent, sampleSession),
                orderedQuestions = ordered,
                currentQuestionIndex = 0,
                remainingSeconds = (sampleExam.durationMinutes * 60).coerceAtLeast(60),
                elapsedSeconds = 0,
                isRunning = true,
                isSamplePreview = true,
                samplePreviewAnswers = emptyMap()
            )
            startCountdownTimer()
        }
    }

    fun startAuthenticatedExam() {
        val join = _studentRunnerState.value.activeJoin ?: return
        if (_studentRunnerState.value.isSamplePreview) return
        viewModelScope.launch {
            val updated = repository.startStudentExam(join.session.id) ?: return@launch
            val totalSec = (join.exam.durationMinutes * 60).coerceAtLeast(60)
            val remaining = (totalSec - updated.timeSpentSeconds).coerceAtLeast(10)
            _studentRunnerState.update {
                it.copy(
                    activeJoin = join.copy(session = updated),
                    remainingSeconds = remaining,
                    isRunning = true
                )
            }
            startCountdownTimer()
        }
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _studentRunnerState.value
                val join = state.activeJoin ?: break
                if (!state.isRunning || join.session.sessionStatus() == SessionStatus.COMPLETED) break

                val nextRemaining = state.remainingSeconds - 1
                val nextElapsed = state.elapsedSeconds + 1
                _studentRunnerState.update {
                    it.copy(remainingSeconds = nextRemaining.coerceAtLeast(0), elapsedSeconds = nextElapsed)
                }

                if (!state.isSamplePreview && nextElapsed % 5 == 0) {
                    repository.updateCurrentQuestionAndHeartbeat(
                        sessionId = join.session.id,
                        questionIndex = state.currentQuestionIndex,
                        elapsedSeconds = nextElapsed
                    )
                }

                if (nextRemaining <= 0) {
                    submitActiveExam(autoSubmitted = true)
                    break
                }
            }
        }
    }

    fun navigateToQuestion(index: Int) {
        val state = _studentRunnerState.value
        val maxIdx = (state.orderedQuestions.size - 1).coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        _studentRunnerState.update { it.copy(currentQuestionIndex = clamped) }
        val join = state.activeJoin ?: return
        if (state.isSamplePreview) return
        viewModelScope.launch {
            repository.updateCurrentQuestionAndHeartbeat(join.session.id, clamped, state.elapsedSeconds)
        }
    }

    fun saveAnswerSelection(
        questionDisplay: ExamQuestionDisplay,
        selectedDisplayIndices: Set<Int>,
        markedForReview: Boolean
    ) {
        val state = _studentRunnerState.value
        val join = state.activeJoin ?: return
        val originalIndices = selectedDisplayIndices.mapNotNull {
            questionDisplay.originalIndexByDisplayIndex.getOrNull(it)
        }.toSet()

        if (state.isSamplePreview) {
            val now = System.currentTimeMillis()
            val previewAnswer = StudentAnswerEntity(
                sessionId = join.session.id,
                questionId = questionDisplay.question.id,
                selectedIndicesSerialized = originalIndices.sorted().joinToString(","),
                markedForReview = markedForReview,
                savedAtMillis = now
            )
            val updatedMap = state.samplePreviewAnswers + (questionDisplay.question.id to previewAnswer)
            val answeredCount = updatedMap.values.count { it.selectedIndicesSerialized.isNotBlank() }
            _studentRunnerState.update {
                it.copy(
                    samplePreviewAnswers = updatedMap,
                    autoSavedAtMillis = now,
                    activeJoin = join.copy(session = join.session.copy(answeredCount = answeredCount))
                )
            }
            return
        }

        viewModelScope.launch {
            repository.saveStudentAnswer(
                sessionId = join.session.id,
                questionId = questionDisplay.question.id,
                selectedIndices = originalIndices,
                markedForReview = markedForReview,
                currentQuestionIndex = state.currentQuestionIndex
            )
            _studentRunnerState.update { it.copy(autoSavedAtMillis = System.currentTimeMillis()) }
        }
    }

    fun onStudentFocusLost() {
        val state = _studentRunnerState.value
        val join = state.activeJoin ?: return
        if (!state.isRunning || !join.exam.fullScreenAntiCheatEnabled) return
        if (state.isSamplePreview) {
            _studentRunnerState.update {
                it.copy(
                    activeJoin = join.copy(session = join.session.copy(tabSwitchCount = join.session.tabSwitchCount + 1)),
                    showIntegrityWarning = true
                )
            }
            return
        }
        viewModelScope.launch {
            repository.recordTabSwitch(join.session.id)
            _studentRunnerState.update { it.copy(showIntegrityWarning = true) }
        }
    }

    fun dismissIntegrityWarning() {
        _studentRunnerState.update { it.copy(showIntegrityWarning = false) }
    }

    fun submitActiveExam(autoSubmitted: Boolean = false) {
        val state = _studentRunnerState.value
        val join = state.activeJoin ?: return
        timerJob?.cancel()
        if (state.isSamplePreview) {
            var totalScore = 0.0
            var maxScore = 0.0
            var answered = 0
            val evaluated = mutableMapOf<Long, StudentAnswerEntity>()
            state.orderedQuestions.forEach { qd ->
                val q = qd.question
                maxScore += q.marks
                val ans = state.samplePreviewAnswers[q.id]
                val sel = ans?.selectedIndicesSet() ?: emptySet()
                val correct = q.correctIndicesSet()
                if (sel.isNotEmpty()) {
                    answered++
                    val isOk = sel == correct
                    val awarded = if (isOk) q.marks else if (join.exam.negativeMarkingEnabled) -q.negativeMarks else 0.0
                    totalScore += awarded
                    evaluated[q.id] = (ans ?: StudentAnswerEntity(sessionId = join.session.id, questionId = q.id))
                        .copy(isCorrect = isOk, marksAwarded = awarded)
                }
            }
            val pct = if (maxScore > 0) (totalScore / maxScore) * 100.0 else 0.0
            val completedSession = join.session.copy(
                status = SessionStatus.COMPLETED.name,
                submittedAtMillis = System.currentTimeMillis(),
                answeredCount = answered,
                score = totalScore,
                maxScore = maxScore,
                passed = pct >= join.exam.passingPercentage,
                timeSpentSeconds = state.elapsedSeconds,
                autoSubmitted = autoSubmitted
            )
            _studentRunnerState.update {
                it.copy(
                    activeJoin = join.copy(session = completedSession),
                    samplePreviewAnswers = evaluated,
                    isRunning = false
                )
            }
            return
        }
        viewModelScope.launch {
            val completed = repository.submitExam(join.session.id, autoSubmitted)
            if (completed != null) {
                _studentRunnerState.update {
                    it.copy(
                        activeJoin = join.copy(session = completed),
                        isRunning = false
                    )
                }
            }
        }
    }

    fun exitStudentFlow() {
        timerJob?.cancel()
        viewModelScope.launch { repository.ensureWebSocketConnected("HOST") }
        _studentRunnerState.value = StudentRunnerUiState()
    }

    fun clearJoinError() {
        _studentRunnerState.update { it.copy(joinError = null) }
    }

    private fun buildDisplayQuestions(
        exam: ExamEntity,
        sessionId: Long,
        questions: List<QuestionEntity>
    ): List<ExamQuestionDisplay> {
        val seededRandom = Random(sessionId * 31L + exam.id)
        val ordered = if (exam.randomizeQuestions) questions.shuffled(seededRandom) else questions
        return ordered.map { q ->
            val opts = q.optionsList()
            val indices = opts.indices.toList()
            val shuffledIndices = if (exam.randomizeOptions && opts.size > 2) {
                indices.shuffled(Random(sessionId * 17L + q.id))
            } else {
                indices
            }
            val displayOpts = shuffledIndices.map { opts[it] }
            val reverseMap = shuffledIndices.withIndex().associate { (dispIdx, origIdx) -> origIdx to dispIdx }
            ExamQuestionDisplay(
                question = q,
                displayOptions = displayOpts,
                originalIndexByDisplayIndex = shuffledIndices,
                displayIndexByOriginalIndex = reverseMap
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        repository.disconnectWebSocket()
    }
}
