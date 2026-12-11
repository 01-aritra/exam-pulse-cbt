package com.example.data

object CbtSeedData {

    suspend fun seedIfEmpty(dao: CbtDao) {
        if (dao.getQuestionCount() > 0) return

        val now = System.currentTimeMillis()
        val delim = QuestionEntity.OPTION_DELIMITER

        val questions = listOf(
            QuestionEntity(
                prompt = "What is the worst-case time complexity of searching for a key in a balanced Binary Search Tree (AVL Tree)?",
                type = QuestionType.MCQ.name,
                topic = "Data Structures",
                difficulty = DifficultyLevel.EASY.name,
                optionsSerialized = listOf("O(1)", "O(log n)", "O(n)", "O(n log n)").joinToString(delim),
                correctIndicesSerialized = "1",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "An AVL tree maintains O(log n) height balance, ensuring worst-case lookup takes O(log n) comparisons.",
                createdAt = now - 700_000L
            ),
            QuestionEntity(
                prompt = "Select ALL algorithms that guarantee O(n log n) worst-case time complexity for sorting n elements.",
                type = QuestionType.MULTIPLE_SELECT.name,
                topic = "Algorithms",
                difficulty = DifficultyLevel.MEDIUM.name,
                optionsSerialized = listOf("Merge Sort", "Quick Sort", "Heap Sort", "Insertion Sort").joinToString(delim),
                correctIndicesSerialized = "0,2",
                marks = 4.0,
                negativeMarks = 1.0,
                explanation = "Merge Sort and Heap Sort always run in O(n log n) worst-case, whereas Quick Sort and Insertion Sort degrade to O(n^2).",
                createdAt = now - 600_000L
            ),
            QuestionEntity(
                prompt = "Dijkstra's shortest path algorithm works reliably on graphs containing negative edge weights.",
                type = QuestionType.TRUE_FALSE.name,
                topic = "Graph Theory",
                difficulty = DifficultyLevel.EASY.name,
                optionsSerialized = listOf("True", "False").joinToString(delim),
                correctIndicesSerialized = "1",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "False. Dijkstra's greedy relaxation assumes non-negative edge weights; Bellman-Ford handles negative weights.",
                createdAt = now - 500_000L
            ),
            QuestionEntity(
                prompt = "Which data structure is used internally by Breadth-First Search (BFS) to track frontier vertices?",
                type = QuestionType.MCQ.name,
                topic = "Graph Theory",
                difficulty = DifficultyLevel.EASY.name,
                optionsSerialized = listOf("Priority Queue", "Stack", "FIFO Queue", "Disjoint Set Union").joinToString(delim),
                correctIndicesSerialized = "2",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "BFS explores vertices level by level using a First-In First-Out (FIFO) queue.",
                createdAt = now - 400_000L
            ),
            QuestionEntity(
                prompt = "Which of the following are valid properties of a B+ Tree used in database indexing?",
                type = QuestionType.MULTIPLE_SELECT.name,
                topic = "Databases",
                difficulty = DifficultyLevel.HARD.name,
                optionsSerialized = listOf(
                    "All data pointers reside in leaf nodes",
                    "Leaf nodes are linked sequentially for range scans",
                    "Internal nodes store complete tuple payloads",
                    "Tree remains height-balanced after insertions"
                ).joinToString(delim),
                correctIndicesSerialized = "0,1,3",
                marks = 4.0,
                negativeMarks = 1.0,
                explanation = "B+ trees keep all record pointers in linked leaf nodes and stay balanced; internal nodes store only routing keys.",
                createdAt = now - 300_000L
            ),
            QuestionEntity(
                prompt = "A hash table with separate chaining has O(1) expected lookup time when the load factor is bounded by a constant.",
                type = QuestionType.TRUE_FALSE.name,
                topic = "Data Structures",
                difficulty = DifficultyLevel.MEDIUM.name,
                optionsSerialized = listOf("True", "False").joinToString(delim),
                correctIndicesSerialized = "0",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "True. Under simple uniform hashing and O(1) load factor, average chain length is O(1).",
                createdAt = now - 200_000L
            ),
            QuestionEntity(
                prompt = "Which CPU scheduling algorithm can suffer from convoy effect when a CPU-bound process arrives first?",
                type = QuestionType.MCQ.name,
                topic = "Operating Systems",
                difficulty = DifficultyLevel.MEDIUM.name,
                optionsSerialized = listOf("First-Come, First-Served (FCFS)", "Shortest Remaining Time First", "Round Robin", "Multilevel Feedback Queue").joinToString(delim),
                correctIndicesSerialized = "0",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "FCFS is non-preemptive, so shorter I/O-bound processes wait behind a long CPU-bound process.",
                createdAt = now - 150_000L
            ),
            QuestionEntity(
                prompt = "Virtual memory systems rely on page tables and Translation Lookaside Buffers (TLBs) to accelerate address translation.",
                type = QuestionType.TRUE_FALSE.name,
                topic = "Operating Systems",
                difficulty = DifficultyLevel.EASY.name,
                optionsSerialized = listOf("True", "False").joinToString(delim),
                correctIndicesSerialized = "0",
                marks = 2.0,
                negativeMarks = 0.5,
                explanation = "True. The TLB caches recent virtual-to-physical page frame translations in hardware.",
                createdAt = now - 100_000L
            )
        )

        val qIds = dao.insertQuestions(questions)

        val class10Id = dao.insertClass(ClassEntity(name = "Class 10", createdAt = now - 600_000L))
        val class12Id = dao.insertClass(ClassEntity(name = "Class 12", createdAt = now - 590_000L))
        if (class10Id > 0) {
            dao.insertSection(SectionEntity(classId = class10Id, name = "Section A", createdAt = now - 580_000L))
            dao.insertSection(SectionEntity(classId = class10Id, name = "Section B", createdAt = now - 570_000L))
        }
        if (class12Id > 0) {
            dao.insertSection(SectionEntity(classId = class12Id, name = "Section A", createdAt = now - 560_000L))
        }

        val students = listOf(
            StudentEntity(studentCode = "ADM-2026-001", fullName = "Aanya Sharma", email = "aanya.sharma@uni.edu", slNo = 1, className = "Class 10", sectionName = "Section A", cohortGroup = "Class 10 • Section A", passcode = "123456", createdAt = now - 500_000L),
            StudentEntity(studentCode = "ADM-2026-002", fullName = "Liam O'Connor", email = "liam.oconnor@uni.edu", slNo = 2, className = "Class 10", sectionName = "Section A", cohortGroup = "Class 10 • Section A", passcode = "123456", createdAt = now - 480_000L),
            StudentEntity(studentCode = "ADM-2026-003", fullName = "Mei Lin Chen", email = "meilin.chen@uni.edu", slNo = 3, className = "Class 10", sectionName = "Section A", cohortGroup = "Class 10 • Section A", passcode = "123456", createdAt = now - 460_000L),
            StudentEntity(studentCode = "ADM-2026-004", fullName = "Mateo Silva", email = "mateo.silva@uni.edu", slNo = 1, className = "Class 10", sectionName = "Section B", cohortGroup = "Class 10 • Section B", passcode = "123456", createdAt = now - 440_000L),
            StudentEntity(studentCode = "ADM-2026-005", fullName = "Zara Al-Mansoor", email = "zara.mansoor@uni.edu", slNo = 2, className = "Class 10", sectionName = "Section B", cohortGroup = "Class 10 • Section B", passcode = "123456", createdAt = now - 420_000L),
            StudentEntity(studentCode = "ADM-2026-006", fullName = "Noah Kim", email = "noah.kim@uni.edu", slNo = 3, className = "Class 10", sectionName = "Section B", cohortGroup = "Class 10 • Section B", passcode = "123456", createdAt = now - 400_000L)
        )
        val sIds = dao.insertStudents(students)

        val exam1 = ExamEntity(
            title = "Algorithms & Data Structures Mid-Term",
            instructions = "Answer all 6 questions within the allotted time. Multiple-select questions require all correct options. Leaving the exam screen triggers an integrity alert.",
            durationMinutes = 30,
            totalMarks = 16.0,
            negativeMarkingEnabled = true,
            negativeMarksPerWrong = 0.5,
            passingPercentage = 50,
            scheduledStartMillis = now - 3_600_000L,
            scheduledEndMillis = now + 86_400_000L,
            status = ExamStatus.LIVE.name,
            accessCode = "CS2026",
            examLink = "https://exampulse.cbt/join/CS2026",
            randomizeQuestions = false,
            randomizeOptions = false,
            resultsVisibleToStudents = true,
            fullScreenAntiCheatEnabled = true,
            createdAt = now - 300_000L
        )
        val exam2 = ExamEntity(
            title = "Operating Systems Architecture Quiz",
            instructions = "Timed assessment covering scheduling, virtual memory, and concurrency fundamentals.",
            durationMinutes = 20,
            totalMarks = 8.0,
            negativeMarkingEnabled = false,
            negativeMarksPerWrong = 0.0,
            passingPercentage = 60,
            scheduledStartMillis = now + 7_200_000L,
            scheduledEndMillis = now + 172_800_000L,
            status = ExamStatus.SCHEDULED.name,
            accessCode = "OS2026",
            examLink = "https://exampulse.cbt/join/OS2026",
            randomizeQuestions = true,
            randomizeOptions = false,
            resultsVisibleToStudents = true,
            fullScreenAntiCheatEnabled = true,
            createdAt = now - 200_000L
        )

        val exam1Id = dao.insertExam(exam1)
        val exam2Id = dao.insertExam(exam2)

        // Link first 6 questions to Exam 1
        dao.insertExamQuestionRefs(
            qIds.take(6).mapIndexed { idx, qId ->
                ExamQuestionCrossRef(examId = exam1Id, questionId = qId, orderIndex = idx)
            }
        )
        // Link 4 questions to Exam 2
        dao.insertExamQuestionRefs(
            listOf(qIds[0], qIds[3], qIds[6], qIds[7]).mapIndexed { idx, qId ->
                ExamQuestionCrossRef(examId = exam2Id, questionId = qId, orderIndex = idx)
            }
        )

        // Allocate all 6 students to Exam 1 with realistic live/completed/not-started states
        val sessionsExam1 = listOf(
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[0],
                individualLinkToken = "TOK-CS26-001",
                status = SessionStatus.NOT_STARTED.name,
                totalQuestions = 6,
                maxScore = 16.0,
                connectionStatus = ConnectionState.ONLINE.name
            ),
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[1],
                individualLinkToken = "TOK-CS26-002",
                status = SessionStatus.ACTIVE.name,
                loginTimeMillis = now - 900_000L,
                startedAtMillis = now - 850_000L,
                lastActivityMillis = now - 15_000L,
                currentQuestionIndex = 4,
                answeredCount = 4,
                totalQuestions = 6,
                maxScore = 16.0,
                tabSwitchCount = 0,
                inactivityAlerts = 0,
                connectionStatus = ConnectionState.ONLINE.name,
                timeSpentSeconds = 850
            ),
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[2],
                individualLinkToken = "TOK-CS26-003",
                status = SessionStatus.COMPLETED.name,
                loginTimeMillis = now - 1_800_000L,
                startedAtMillis = now - 1_750_000L,
                submittedAtMillis = now - 350_000L,
                lastActivityMillis = now - 350_000L,
                currentQuestionIndex = 5,
                answeredCount = 6,
                totalQuestions = 6,
                score = 14.0,
                maxScore = 16.0,
                passed = true,
                tabSwitchCount = 0,
                inactivityAlerts = 0,
                connectionStatus = ConnectionState.ONLINE.name,
                timeSpentSeconds = 1400
            ),
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[3],
                individualLinkToken = "TOK-CS26-004",
                status = SessionStatus.ACTIVE.name,
                loginTimeMillis = now - 1_100_000L,
                startedAtMillis = now - 1_050_000L,
                lastActivityMillis = now - 240_000L,
                currentQuestionIndex = 2,
                answeredCount = 2,
                totalQuestions = 6,
                maxScore = 16.0,
                tabSwitchCount = 2,
                inactivityAlerts = 1,
                connectionStatus = ConnectionState.INTERRUPTED.name,
                timeSpentSeconds = 810
            ),
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[4],
                individualLinkToken = "TOK-CS26-005",
                status = SessionStatus.COMPLETED.name,
                loginTimeMillis = now - 2_000_000L,
                startedAtMillis = now - 1_950_000L,
                submittedAtMillis = now - 600_000L,
                lastActivityMillis = now - 600_000L,
                currentQuestionIndex = 5,
                answeredCount = 6,
                totalQuestions = 6,
                score = 6.5,
                maxScore = 16.0,
                passed = false,
                tabSwitchCount = 1,
                inactivityAlerts = 0,
                connectionStatus = ConnectionState.ONLINE.name,
                timeSpentSeconds = 1350
            ),
            ExamSessionEntity(
                examId = exam1Id,
                studentId = sIds[5],
                individualLinkToken = "TOK-CS26-006",
                status = SessionStatus.NOT_STARTED.name,
                totalQuestions = 6,
                maxScore = 16.0,
                connectionStatus = ConnectionState.OFFLINE.name
            )
        )
        val sessionIds = dao.insertSessions(sessionsExam1)

        // Add sample saved answers for completed Student 3 (Mei Lin Chen) so analytics work immediately
        val completedSessionId = sessionIds[2]
        val sampleAnswers = listOf(
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[0], selectedIndicesSerialized = "1", isCorrect = true, marksAwarded = 2.0, savedAtMillis = now - 1_500_000L),
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[1], selectedIndicesSerialized = "0,2", isCorrect = true, marksAwarded = 4.0, savedAtMillis = now - 1_200_000L),
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[2], selectedIndicesSerialized = "1", isCorrect = true, marksAwarded = 2.0, savedAtMillis = now - 900_000L),
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[3], selectedIndicesSerialized = "2", isCorrect = true, marksAwarded = 2.0, savedAtMillis = now - 700_000L),
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[4], selectedIndicesSerialized = "0,1,3", isCorrect = true, marksAwarded = 4.0, savedAtMillis = now - 500_000L),
            StudentAnswerEntity(sessionId = completedSessionId, questionId = qIds[5], selectedIndicesSerialized = "1", isCorrect = false, marksAwarded = -0.5, savedAtMillis = now - 360_000L)
        )
        sampleAnswers.forEach { dao.upsertAnswer(it) }

        // Allocate first 4 students to Exam 2
        val sessionsExam2 = sIds.take(4).mapIndexed { index, studentId ->
            ExamSessionEntity(
                examId = exam2Id,
                studentId = studentId,
                individualLinkToken = "TOK-OS26-00${index + 1}",
                status = SessionStatus.NOT_STARTED.name,
                totalQuestions = 4,
                maxScore = 8.0
            )
        }
        dao.insertSessions(sessionsExam2)

        // Staff roles
        dao.insertStaffRoles(
            listOf(
                StaffRoleEntity(name = "Dr. Elena Vance", email = "elena.vance@exampulse.edu", role = StaffRole.ADMIN.name, active = true),
                StaffRoleEntity(name = "Marcus Chen", email = "marcus.chen@exampulse.edu", role = StaffRole.INVIGILATOR.name, active = true),
                StaffRoleEntity(name = "Priya Nair", email = "priya.nair@exampulse.edu", role = StaffRole.PROCTOR.name, active = true)
            )
        )

        // Initial audit logs
        dao.insertAuditLogs(
            listOf(
                AuditLogEntity(
                    actorRole = "HOST",
                    actorName = "Dr. Elena Vance",
                    action = "EXAM_PUBLISHED",
                    details = "Published 'Algorithms & Data Structures Mid-Term' (Code: CS2026) with 6 allocated students.",
                    timestampMillis = now - 3_600_000L
                ),
                AuditLogEntity(
                    actorRole = "STUDENT",
                    actorName = "Mei Lin Chen (ADM-2026-003)",
                    action = "EXAM_SUBMITTED",
                    details = "Completed 'Algorithms & Data Structures Mid-Term' with score 14.0/16.0 (PASSED).",
                    timestampMillis = now - 350_000L
                ),
                AuditLogEntity(
                    actorRole = "SYSTEM",
                    actorName = "Proctor Engine",
                    action = "FOCUS_ALERT",
                    details = "Mateo Silva (ADM-2026-004) triggered 2 focus-switch events and an inactivity alert.",
                    timestampMillis = now - 240_000L
                )
            )
        )
    }
}
