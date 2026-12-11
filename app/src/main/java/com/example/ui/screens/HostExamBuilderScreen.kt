package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DifficultyLevel
import com.example.data.ExamEntity
import com.example.data.ExamStatus
import com.example.data.QuestionEntity
import com.example.data.QuestionType
import com.example.ui.components.StatusPill
import com.example.ui.components.buildShareableExamLink
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.HostUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HostExamBuilderScreen(
    initialExam: ExamEntity?,
    state: HostUiState,
    generatedCode: String,
    onDismiss: () -> Unit,
    onSave: (ExamEntity, List<QuestionEntity>, List<Long>) -> Unit
) {
    BackHandler { onDismiss() }

    val initialQuestions = remember(initialExam?.id, state.examQuestionRefs, state.questions) {
        if (initialExam == null) {
            emptyList()
        } else {
            val qMap = state.questions.associateBy { it.id }
            state.examQuestionRefs
                .filter { it.examId == initialExam.id }
                .sortedBy { it.orderIndex }
                .mapNotNull { qMap[it.questionId] }
        }
    }
    val initialStudentIds = remember(initialExam?.id, state.sessions, state.students) {
        if (initialExam == null) state.students.map { it.id }.toSet()
        else state.sessions.filter { it.examId == initialExam.id }.map { it.studentId }.toSet()
    }

    var title by remember { mutableStateOf(initialExam?.title ?: "") }
    var instructions by remember {
        mutableStateOf(
            initialExam?.instructions
                ?: "Read each question carefully. Answers auto-save automatically. Leaving the exam screen triggers an integrity alert."
        )
    }
    var durationStr by remember { mutableStateOf((initialExam?.durationMinutes ?: 30).toString()) }
    var passingStr by remember { mutableStateOf((initialExam?.passingPercentage ?: 50).toString()) }
    var negativeEnabled by remember { mutableStateOf(initialExam?.negativeMarkingEnabled ?: false) }
    var negativePerWrongStr by remember { mutableStateOf((initialExam?.negativeMarksPerWrong ?: 0.5).toString()) }
    var status by remember { mutableStateOf(initialExam?.examStatus() ?: ExamStatus.LIVE) }
    var randomizeQuestions by remember { mutableStateOf(initialExam?.randomizeQuestions ?: false) }
    var randomizeOptions by remember { mutableStateOf(initialExam?.randomizeOptions ?: false) }
    var resultsVisible by remember { mutableStateOf(initialExam?.resultsVisibleToStudents ?: true) }
    var antiCheat by remember { mutableStateOf(initialExam?.fullScreenAntiCheatEnabled ?: true) }

    val now = remember { System.currentTimeMillis() }
    var startMillis by remember { mutableStateOf(initialExam?.scheduledStartMillis ?: (now - 3600_000L)) }
    var endMillis by remember { mutableStateOf(initialExam?.scheduledEndMillis ?: (now + 86_400_000L)) }

    val examQuestions = remember {
        mutableStateListOf<QuestionEntity>().apply { addAll(initialQuestions) }
    }
    var selectedStuIds by remember { mutableStateOf(initialStudentIds) }
    var showBankPicker by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }

    // Inline Question Composer state
    var composerVisible by remember { mutableStateOf(initialQuestions.isEmpty()) }
    var editingQuestionIndex by remember { mutableStateOf<Int?>(null) }
    var qType by remember { mutableStateOf(QuestionType.MCQ) }
    var qPrompt by remember { mutableStateOf("") }
    var qMarksStr by remember { mutableStateOf("2.0") }
    var qNegMarksStr by remember { mutableStateOf("0.5") }
    val qOptions = remember { mutableStateListOf("", "", "", "") }
    var qCorrectSet by remember { mutableStateOf(setOf(0)) }

    fun resetComposer() {
        editingQuestionIndex = null
        qType = QuestionType.MCQ
        qPrompt = ""
        qMarksStr = "2.0"
        qNegMarksStr = negativePerWrongStr
        qOptions.clear()
        qOptions.addAll(listOf("", "", "", ""))
        qCorrectSet = setOf(0)
    }

    fun loadQuestionIntoComposer(index: Int, q: QuestionEntity) {
        editingQuestionIndex = index
        qType = q.questionType()
        qPrompt = q.prompt
        qMarksStr = q.marks.toString()
        qNegMarksStr = q.negativeMarks.toString()
        qOptions.clear()
        qOptions.addAll(q.optionsList())
        qCorrectSet = q.correctIndicesSet()
        composerVisible = true
    }

    fun buildComposerQuestionOrNull(): QuestionEntity? {
        val cleanPrompt = qPrompt.trim()
        val nonBlankIndices = qOptions.indices.filter { qOptions[it].isNotBlank() }
        if (cleanPrompt.isBlank() || nonBlankIndices.size < 2) return null
        val filteredOptions = nonBlankIndices.map { qOptions[it].trim() }
        val remappedCorrect = nonBlankIndices.mapIndexedNotNull { newIdx, oldIdx ->
            if (oldIdx in qCorrectSet) newIdx else null
        }.toSet()
        if (remappedCorrect.isEmpty()) return null

        val existing = editingQuestionIndex?.let { examQuestions.getOrNull(it) }
        return QuestionEntity(
            id = existing?.id ?: 0L,
            prompt = cleanPrompt,
            type = qType.name,
            topic = existing?.topic ?: title.trim().ifBlank { "Custom Exam" },
            difficulty = existing?.difficulty ?: DifficultyLevel.MEDIUM.name,
            optionsSerialized = filteredOptions.joinToString(QuestionEntity.OPTION_DELIMITER),
            correctIndicesSerialized = remappedCorrect.sorted().joinToString(","),
            marks = (qMarksStr.toDoubleOrNull() ?: 2.0).coerceAtLeast(0.5),
            negativeMarks = (qNegMarksStr.toDoubleOrNull() ?: 0.5).coerceAtLeast(0.0),
            explanation = existing?.explanation ?: "",
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
    }

    val pendingComposerQuestion = buildComposerQuestionOrNull()
    val effectiveQuestionsCount = examQuestions.size + if (editingQuestionIndex == null && pendingComposerQuestion != null) 1 else 0
    val totalMarks = examQuestions.sumOf { it.marks } +
        if (editingQuestionIndex == null && pendingComposerQuestion != null) pendingComposerQuestion.marks else 0.0
    val durationMinutes = (durationStr.toIntOrNull() ?: 30).coerceIn(1, 300)
    val canCreateExam = title.isNotBlank() && effectiveQuestionsCount > 0

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                    }
                },
                title = {
                    Text(
                        text = if (initialExam == null) "Create Timed Exam" else "Edit Timed Exam",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    StatusPill(
                        label = generatedCode,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$effectiveQuestionsCount question(s) • $totalMarks marks • $durationMinutes min timer",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${selectedStuIds.size} student(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            val finalList = examQuestions.toMutableList()
                            if (pendingComposerQuestion != null) {
                                val editIdx = editingQuestionIndex
                                if (editIdx != null && editIdx in finalList.indices) {
                                    finalList[editIdx] = pendingComposerQuestion
                                } else {
                                    finalList.add(pendingComposerQuestion)
                                }
                            }
                            val exam = ExamEntity(
                                id = initialExam?.id ?: 0L,
                                title = title.trim(),
                                instructions = instructions.trim().ifBlank { "Answer all questions before the timer expires." },
                                durationMinutes = durationMinutes,
                                totalMarks = finalList.sumOf { it.marks }.coerceAtLeast(1.0),
                                negativeMarkingEnabled = negativeEnabled,
                                negativeMarksPerWrong = negativePerWrongStr.toDoubleOrNull() ?: 0.5,
                                passingPercentage = (passingStr.toIntOrNull() ?: 50).coerceIn(1, 100),
                                scheduledStartMillis = startMillis,
                                scheduledEndMillis = endMillis,
                                status = status.name,
                                accessCode = generatedCode,
                                examLink = buildShareableExamLink(
                                    accessCode = generatedCode,
                                    localServerEnabled = state.preferences.localServerEnabled,
                                    localServerUrl = state.preferences.localServerUrl
                                ),
                                randomizeQuestions = randomizeQuestions,
                                randomizeOptions = randomizeOptions,
                                resultsVisibleToStudents = resultsVisible,
                                fullScreenAntiCheatEnabled = antiCheat,
                                createdAt = initialExam?.createdAt ?: System.currentTimeMillis()
                            )
                            onSave(exam, finalList, selectedStuIds.toList())
                        },
                        enabled = canCreateExam,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("builder_generate_link_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (initialExam == null) "Create Exam & Generate Link" else "Save Exam & Update Link")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 1: Exam Setup & Timer
            item {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Exam Details & Timer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Exam Title *") },
                            placeholder = { Text("e.g. Midterm Data Structures Quiz") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("builder_exam_title_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = durationStr,
                                onValueChange = { durationStr = it.filter(Char::isDigit) },
                                label = { Text("Duration (mins) *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("builder_exam_duration_input")
                            )
                            OutlinedTextField(
                                value = passingStr,
                                onValueChange = { passingStr = it.filter(Char::isDigit) },
                                label = { Text("Pass %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(10, 15, 30, 45, 60, 90).forEach { mins ->
                                FilterChip(
                                    selected = durationStr == mins.toString(),
                                    onClick = { durationStr = mins.toString() },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = instructions,
                            onValueChange = { instructions = it },
                            label = { Text("Instructions for Students") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Availability Status", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExamStatus.entries.forEach { st ->
                                FilterChip(
                                    selected = status == st,
                                    onClick = { status = st },
                                    label = { Text(st.label) }
                                )
                            }
                        }

                        TextButton(onClick = { showAdvancedOptions = !showAdvancedOptions }) {
                            Text(if (showAdvancedOptions) "Hide Proctoring & Schedule Options" else "Show Proctoring & Schedule Options")
                        }

                        AnimatedVisibility(visible = showAdvancedOptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Schedule Window", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val t = System.currentTimeMillis()
                                            startMillis = t - 60_000L
                                            endMillis = t + 86_400_000L
                                        },
                                        label = { Text("Open 24h") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val t = System.currentTimeMillis()
                                            startMillis = t + 3_600_000L
                                            endMillis = t + 10_800_000L
                                        },
                                        label = { Text("In 1 Hour") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val t = System.currentTimeMillis()
                                            startMillis = t + 86_400_000L
                                            endMillis = t + 93_600_000L
                                        },
                                        label = { Text("Tomorrow") }
                                    )
                                }
                                Text(
                                    text = "${formatTimestampShort(startMillis)} -> ${formatTimestampShort(endMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                BuilderSwitchRow("Negative Marking", negativeEnabled) { negativeEnabled = it }
                                if (negativeEnabled) {
                                    OutlinedTextField(
                                        value = negativePerWrongStr,
                                        onValueChange = { negativePerWrongStr = it },
                                        label = { Text("Default Negative Marks / Wrong") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                BuilderSwitchRow("Randomize Question Order", randomizeQuestions) { randomizeQuestions = it }
                                BuilderSwitchRow("Randomize Option Order", randomizeOptions) { randomizeOptions = it }
                                BuilderSwitchRow("Show Results to Students", resultsVisible) { resultsVisible = it }
                                BuilderSwitchRow("Focus / Tab-Switch Detection", antiCheat) { antiCheat = it }
                            }
                        }
                    }
                }
            }

            // Section 2: Questions Header + Actions
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Questions (${examQuestions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add questions, options, and mark the correct answer(s).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.questions.isNotEmpty()) {
                        OutlinedButton(onClick = { showBankPicker = true }) {
                            Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Bank")
                        }
                    }
                }
            }

            // Existing/Added Questions List
            itemsIndexed(examQuestions) { idx, q ->
                val options = q.optionsList()
                val correctIndices = q.correctIndicesSet()
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    label = "Q${idx + 1}",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                                StatusPill(
                                    label = q.questionType().label,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${q.marks}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                IconButton(
                                    onClick = { loadQuestionIntoComposer(idx, q) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit question Q${idx + 1}")
                                }
                                IconButton(
                                    onClick = {
                                        if (editingQuestionIndex == idx) resetComposer()
                                        examQuestions.removeAt(idx)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove question Q${idx + 1}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Text(
                            text = q.prompt,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        options.forEachIndexed { optIdx, optText ->
                            val isCorrect = optIdx in correctIndices
                            Surface(
                                color = if (isCorrect) Color(0xFFD0F5EE) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    if (isCorrect) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Correct Answer",
                                            tint = Color(0xFF00695C),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = "${('A' + optIdx)}. $optText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCorrect) Color(0xFF004D40) else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inline Question Composer Card
            item {
                if (!composerVisible) {
                    FilledTonalButton(
                        onClick = {
                            resetComposer()
                            composerVisible = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("builder_open_composer_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Another Question")
                    }
                } else {
                    ElevatedCard(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (editingQuestionIndex != null) {
                                        "Edit Question Q${editingQuestionIndex!! + 1}"
                                    } else {
                                        "New Question #${examQuestions.size + 1}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (examQuestions.isNotEmpty()) {
                                    TextButton(onClick = {
                                        resetComposer()
                                        composerVisible = false
                                    }) {
                                        Text("Collapse")
                                    }
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QuestionType.entries.forEach { qt ->
                                    FilterChip(
                                        selected = qType == qt,
                                        onClick = {
                                            qType = qt
                                            if (qt == QuestionType.TRUE_FALSE) {
                                                qOptions.clear()
                                                qOptions.addAll(listOf("True", "False"))
                                                qCorrectSet = setOf(0)
                                            } else if (qOptions.size < 3) {
                                                qOptions.clear()
                                                qOptions.addAll(listOf("", "", "", ""))
                                                qCorrectSet = setOf(0)
                                            } else if (qt == QuestionType.MCQ && qCorrectSet.size > 1) {
                                                qCorrectSet = setOf(qCorrectSet.first())
                                            }
                                        },
                                        label = { Text(qt.label) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = qPrompt,
                                onValueChange = { qPrompt = it },
                                label = { Text("Question Prompt *") },
                                placeholder = { Text("Enter the question text...") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth().testTag("builder_question_prompt_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = qMarksStr,
                                    onValueChange = { qMarksStr = it },
                                    label = { Text("Marks") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (negativeEnabled) {
                                    OutlinedTextField(
                                        value = qNegMarksStr,
                                        onValueChange = { qNegMarksStr = it },
                                        label = { Text("Negative") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Text(
                                text = if (qType == QuestionType.MULTIPLE_SELECT) {
                                    "Options (Check all correct answers)"
                                } else {
                                    "Options (Tap radio to mark correct answer)"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )

                            qOptions.forEachIndexed { optIdx, optText ->
                                val isSelected = optIdx in qCorrectSet
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (qType == QuestionType.MULTIPLE_SELECT) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                qCorrectSet = if (checked) qCorrectSet + optIdx else qCorrectSet - optIdx
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    } else {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { qCorrectSet = setOf(optIdx) },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                    OutlinedTextField(
                                        value = optText,
                                        onValueChange = { newVal -> qOptions[optIdx] = newVal },
                                        placeholder = { Text("Option ${('A' + optIdx)}") },
                                        enabled = qType != QuestionType.TRUE_FALSE,
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("builder_option_input_$optIdx")
                                    )
                                    if (qType != QuestionType.TRUE_FALSE && qOptions.size > 2) {
                                        IconButton(
                                            onClick = {
                                                qOptions.removeAt(optIdx)
                                                qCorrectSet = qCorrectSet
                                                    .filter { it != optIdx }
                                                    .map { if (it > optIdx) it - 1 else it }
                                                    .toSet()
                                                    .ifEmpty { setOf(0) }
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Remove option",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (qType != QuestionType.TRUE_FALSE && qOptions.size < 6) {
                                    TextButton(onClick = { qOptions.add("") }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Add Option")
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }

                                FilledTonalButton(
                                    onClick = {
                                        val built = buildComposerQuestionOrNull() ?: return@FilledTonalButton
                                        val editIdx = editingQuestionIndex
                                        if (editIdx != null && editIdx in examQuestions.indices) {
                                            examQuestions[editIdx] = built
                                        } else {
                                            examQuestions.add(built)
                                        }
                                        resetComposer()
                                        composerVisible = false
                                    },
                                    enabled = pendingComposerQuestion != null,
                                    modifier = Modifier.testTag("builder_add_question_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (editingQuestionIndex != null) "Update Question" else "Add to Exam")
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Candidate Allocation
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Allocate Students (${selectedStuIds.size}/${state.students.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = {
                                    selectedStuIds = if (selectedStuIds.size == state.students.size) emptySet()
                                    else state.students.map { it.id }.toSet()
                                }
                            ) {
                                Text(if (selectedStuIds.size == state.students.size) "Clear All" else "Select All")
                            }
                        }

                        if (state.students.isEmpty()) {
                            Text(
                                text = "No students registered yet. You can still generate the shared exam link and allocate students later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.students.forEach { stu ->
                                val checked = stu.id in selectedStuIds
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedStuIds = if (checked) selectedStuIds - stu.id else selectedStuIds + stu.id
                                        }
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedStuIds = if (isChecked) selectedStuIds + stu.id else selectedStuIds - stu.id
                                        }
                                    )
                                    Text(
                                        text = "${stu.studentCode} • ${stu.fullName} (${stu.cohortGroup})",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showBankPicker) {
        val currentIds = examQuestions.mapNotNull { if (it.id > 0L) it.id else null }.toSet()
        var pickedIds by remember { mutableStateOf(emptySet<Long>()) }
        AlertDialog(
            onDismissRequest = { showBankPicker = false },
            title = { Text("Import from Question Bank") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val available = state.questions.filter { it.id !in currentIds }
                    if (available.isEmpty()) {
                        Text(
                            text = "All Question Bank items are already included in this exam.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        available.forEach { bankQ ->
                            val isPicked = bankQ.id in pickedIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pickedIds = if (isPicked) pickedIds - bankQ.id else pickedIds + bankQ.id
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isPicked,
                                    onCheckedChange = { checked ->
                                        pickedIds = if (checked) pickedIds + bankQ.id else pickedIds - bankQ.id
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bankQ.prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${bankQ.questionType().label} • ${bankQ.marks}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = pickedIds.isNotEmpty(),
                    onClick = {
                        val additions = state.questions.filter { it.id in pickedIds }
                        examQuestions.addAll(additions)
                        if (examQuestions.isNotEmpty() && qPrompt.isBlank()) {
                            composerVisible = false
                        }
                        showBankPicker = false
                    }
                ) {
                    Text("Add Selected (${pickedIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBankPicker = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun BuilderSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
