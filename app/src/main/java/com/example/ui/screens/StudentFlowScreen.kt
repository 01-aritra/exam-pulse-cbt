package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.QuestionType
import com.example.data.SessionStatus
import com.example.data.StudentAnswerEntity
import com.example.ui.components.StatusPill
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatDurationTimer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.ExamQuestionDisplay
import com.example.viewmodel.HostUiState
import com.example.viewmodel.StudentRunnerUiState
import kotlin.math.roundToInt

@Composable
fun StudentFlowScreen(
    runnerState: StudentRunnerUiState,
    hostState: HostUiState,
    viewModel: CbtViewModel,
    onExitStudentFlow: () -> Unit
) {
    val join = runnerState.activeJoin ?: return
    val currentSession = hostState.sessions.find { it.id == join.session.id } ?: join.session
    val sessionAnswers = remember(
        runnerState.isSamplePreview,
        runnerState.samplePreviewAnswers,
        hostState.answers,
        currentSession.id
    ) {
        if (runnerState.isSamplePreview) {
            runnerState.samplePreviewAnswers
        } else {
            hostState.answers.filter { it.sessionId == currentSession.id }.associateBy { it.questionId }
        }
    }

    // Lifecycle tab-switch / app-background proctoring detection
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, runnerState.isRunning, join.exam.fullScreenAntiCheatEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && runnerState.isRunning && join.exam.fullScreenAntiCheatEnabled) {
                viewModel.onStudentFocusLost()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler {
        if (currentSession.sessionStatus() == SessionStatus.ACTIVE) {
            showExitConfirm = true
        } else {
            viewModel.exitStudentFlow()
            onExitStudentFlow()
        }
    }

    when (currentSession.sessionStatus()) {
        SessionStatus.NOT_STARTED -> {
            StudentInstructionsScreen(
                examTitle = join.exam.title,
                instructions = join.exam.instructions,
                studentName = join.student.fullName,
                studentCode = join.student.studentCode,
                durationMinutes = join.exam.durationMinutes,
                totalQuestions = runnerState.orderedQuestions.size,
                totalMarks = join.exam.totalMarks,
                passingPercentage = join.exam.passingPercentage,
                negativeMarkingEnabled = join.exam.negativeMarkingEnabled,
                negativePerWrong = join.exam.negativeMarksPerWrong,
                antiCheatEnabled = join.exam.fullScreenAntiCheatEnabled,
                onBack = {
                    viewModel.exitStudentFlow()
                    onExitStudentFlow()
                },
                onStartExam = { viewModel.startAuthenticatedExam() }
            )
        }
        SessionStatus.ACTIVE -> {
            StudentExamRunnerScreen(
                runnerState = runnerState,
                tabSwitchCount = currentSession.tabSwitchCount,
                answersByQuestionId = sessionAnswers,
                viewModel = viewModel
            )
        }
        SessionStatus.COMPLETED -> {
            StudentResultScreen(
                exam = join.exam,
                student = join.student,
                session = currentSession,
                questions = runnerState.orderedQuestions,
                answersByQuestionId = sessionAnswers,
                onExit = {
                    viewModel.exitStudentFlow()
                    onExitStudentFlow()
                }
            )
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave Active Exam?") },
            text = {
                Text("Your progress is auto-saved, and the timer will continue while you are away. Do you want to pause and return to the portal?")
            },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    viewModel.exitStudentFlow()
                    onExitStudentFlow()
                }) { Text("Leave Portal") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Stay in Exam") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentInstructionsScreen(
    examTitle: String,
    instructions: String,
    studentName: String,
    studentCode: String,
    durationMinutes: Int,
    totalQuestions: Int,
    totalMarks: Double,
    passingPercentage: Int,
    negativeMarkingEnabled: Boolean,
    negativePerWrong: Double,
    antiCheatEnabled: Boolean,
    onBack: () -> Unit,
    onStartExam: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Exam Instructions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = "Candidate Verified: $studentCode",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = Icons.Rounded.CheckCircle
                        )
                        Text(
                            text = examTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Candidate: $studentName",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Assessment Rules", style = MaterialTheme.typography.titleMedium)
                        RuleLine("Duration", "$durationMinutes minutes (Auto-submits on expiry)")
                        RuleLine("Total Questions", "$totalQuestions questions ($totalMarks marks)")
                        RuleLine("Passing Threshold", "$passingPercentage%")
                        RuleLine(
                            "Negative Marking",
                            if (negativeMarkingEnabled) "Enabled (-$negativePerWrong default per wrong answer)" else "Disabled"
                        )
                        RuleLine(
                            "Auto-Save",
                            "Every answer and review flag saves automatically"
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Host Instructions", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = instructions,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (antiCheatEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Proctoring Active: Switching apps or leaving the exam screen will be logged and reported to the Host.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onStartExam,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_exam_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Begin Timed Examination")
                }
            }
        }
    }
}

@Composable
private fun RuleLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StudentExamRunnerScreen(
    runnerState: StudentRunnerUiState,
    tabSwitchCount: Int,
    answersByQuestionId: Map<Long, StudentAnswerEntity>,
    viewModel: CbtViewModel
) {
    val questions = runnerState.orderedQuestions
    if (questions.isEmpty()) return

    val currentIndex = runnerState.currentQuestionIndex.coerceIn(0, questions.lastIndex)
    val currentDisplay = questions[currentIndex]
    val savedAnswer = answersByQuestionId[currentDisplay.question.id]

    val selectedDisplayIndices = remember(savedAnswer, currentDisplay) {
        val origSet = savedAnswer?.selectedIndicesSet() ?: emptySet()
        origSet.mapNotNull { currentDisplay.displayIndexByOriginalIndex[it] }.toSet()
    }
    val isMarked = savedAnswer?.markedForReview ?: false

    var showNavigatorSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    val answeredCount = questions.count { qd ->
        val ans = answersByQuestionId[qd.question.id]
        ans != null && ans.selectedIndicesSerialized.isNotBlank()
    }
    val markedCount = questions.count { qd ->
        answersByQuestionId[qd.question.id]?.markedForReview == true
    }
    val unansweredCount = questions.size - answeredCount

    val timerColors = when {
        runnerState.remainingSeconds <= 60 -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        runnerState.remainingSeconds <= 300 -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 14.dp, end = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = timerColors.first,
                            contentColor = timerColors.second,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("exam_countdown_timer")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = "Time remaining", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formatDurationTimer(runnerState.remainingSeconds),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { showNavigatorSheet = true },
                                modifier = Modifier.testTag("open_navigator_button")
                            ) {
                                Icon(Icons.Rounded.GridView, contentDescription = "Question Navigator")
                            }
                            Button(
                                onClick = { showSubmitConfirm = true },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("submit_exam_button")
                            ) {
                                Text(stringResource(R.string.action_submit_exam))
                            }
                        }
                    }

                    // Progress & Auto-Save row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Question ${currentIndex + 1} of ${questions.size} • $answeredCount answered",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Auto-saved",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (runnerState.autoSavedAtMillis != null) {
                                    "Saved ${formatClockTime(runnerState.autoSavedAtMillis)}"
                                } else "Auto-save ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { answeredCount.toFloat() / questions.size.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    // Compact interactive question strip
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(questions) { idx, qd ->
                            val ans = answersByQuestionId[qd.question.id]
                            val isAns = ans != null && ans.selectedIndicesSerialized.isNotBlank()
                            val isRev = ans?.markedForReview == true
                            val isCurrent = idx == currentIndex

                            val (bg, fg) = when {
                                isCurrent -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
                                isRev -> Color(0xFFFEF3C7) to Color(0xFF78350F)
                                isAns -> Color(0xFFD0F5EE) to Color(0xFF004D40)
                                else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Surface(
                                color = bg,
                                contentColor = fg,
                                shape = CircleShape,
                                border = if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.navigateToQuestion(idx) }
                                    .testTag("nav_pill_${idx + 1}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.navigateToQuestion(currentIndex - 1) },
                        enabled = currentIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("prev_question_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_previous), maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            viewModel.saveAnswerSelection(
                                questionDisplay = currentDisplay,
                                selectedDisplayIndices = selectedDisplayIndices,
                                markedForReview = !isMarked
                            )
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isMarked) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isMarked) Color(0xFF78350F) else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("mark_review_button")
                    ) {
                        Icon(
                            imageVector = if (isMarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Mark for review",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isMarked) stringResource(R.string.action_marked_review) else "Review", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (currentIndex < questions.lastIndex) {
                                viewModel.navigateToQuestion(currentIndex + 1)
                            } else {
                                showSubmitConfirm = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("next_question_button")
                    ) {
                        Text(
                            text = if (currentIndex < questions.lastIndex) stringResource(R.string.action_next) else "Finish",
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (runnerState.isSamplePreview) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sample Exam Page Preview",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Candidate: ${runnerState.activeJoin?.student?.fullName ?: "Student"} (${runnerState.activeJoin?.student?.studentCode ?: "ADM-2026-001"}) • Live timer, navigator & auto-save active",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = tabSwitchCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Proctoring Alert: $tabSwitchCount focus/tab switch(es) recorded and visible to the Host.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Question Metadata Header
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            label = currentDisplay.question.questionType().label,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            label = currentDisplay.question.topic,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "+${currentDisplay.question.marks}m",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                // Question Prompt Card
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(
                        text = currentDisplay.question.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(20.dp)
                    )
                }

                // Answer Options
                val qType = currentDisplay.question.questionType()
                Text(
                    text = if (qType == QuestionType.MULTIPLE_SELECT) "Select all correct options:" else "Choose one option:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                currentDisplay.displayOptions.forEachIndexed { dispIdx, optionLabel ->
                    val isSelected = dispIdx in selectedDisplayIndices
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                val nextSelection = if (qType == QuestionType.MULTIPLE_SELECT) {
                                    if (isSelected) selectedDisplayIndices - dispIdx else selectedDisplayIndices + dispIdx
                                } else {
                                    setOf(dispIdx)
                                }
                                viewModel.saveAnswerSelection(
                                    questionDisplay = currentDisplay,
                                    selectedDisplayIndices = nextSelection,
                                    markedForReview = isMarked
                                )
                            }
                            .testTag("option_card_$dispIdx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            if (qType == QuestionType.MULTIPLE_SELECT) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = null
                                )
                            } else {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (selectedDisplayIndices.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            viewModel.saveAnswerSelection(
                                questionDisplay = currentDisplay,
                                selectedDisplayIndices = emptySet(),
                                markedForReview = isMarked
                            )
                        }
                    ) {
                        Text("Clear Selection")
                    }
                }
            }
        }
    }

    if (showNavigatorSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNavigatorSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Question Navigator",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatusPill(
                        label = "Answered: $answeredCount",
                        containerColor = Color(0xFFD0F5EE),
                        contentColor = Color(0xFF004D40)
                    )
                    StatusPill(
                        label = "Marked: $markedCount",
                        containerColor = Color(0xFFFEF3C7),
                        contentColor = Color(0xFF78350F)
                    )
                    StatusPill(
                        label = "Left: $unansweredCount",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    questions.forEachIndexed { idx, qd ->
                        val ans = answersByQuestionId[qd.question.id]
                        val isAns = ans != null && ans.selectedIndicesSerialized.isNotBlank()
                        val isRev = ans?.markedForReview == true
                        val isCurrent = idx == currentIndex

                        val (bg, fg) = when {
                            isRev -> Color(0xFFFEF3C7) to Color(0xFF78350F)
                            isAns -> Color(0xFFD0F5EE) to Color(0xFF004D40)
                            else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Surface(
                            color = bg,
                            contentColor = fg,
                            shape = RoundedCornerShape(12.dp),
                            border = if (isCurrent) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.navigateToQuestion(idx)
                                    showNavigatorSheet = false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit Examination?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("You are about to submit your final answers for evaluation:")
                    HorizontalDivider()
                    RuleLine("Answered", "$answeredCount / ${questions.size}")
                    RuleLine("Unanswered", "$unansweredCount")
                    RuleLine("Marked for Review", "$markedCount")
                    RuleLine("Remaining Time", formatDurationTimer(runnerState.remainingSeconds))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        viewModel.submitActiveExam(autoSubmitted = false)
                    },
                    modifier = Modifier.testTag("confirm_submit_exam_button")
                ) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) { Text("Continue Exam") }
            }
        )
    }

    if (runnerState.showIntegrityWarning) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissIntegrityWarning() },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Focus Switch Detected") },
            text = {
                Text(
                    "You navigated away from the examination window. This event (#$tabSwitchCount) has been logged in the Host's proctoring monitor."
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.dismissIntegrityWarning() }) {
                    Text("Resume Examination")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentResultScreen(
    exam: com.example.data.ExamEntity,
    student: com.example.data.StudentEntity,
    session: com.example.data.ExamSessionEntity,
    questions: List<ExamQuestionDisplay>,
    answersByQuestionId: Map<Long, StudentAnswerEntity>,
    onExit: () -> Unit
) {
    val pct = if (session.maxScore > 0) ((session.score / session.maxScore) * 100).roundToInt() else 0

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Examination Summary") },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Portal")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusPill(
                            label = if (session.autoSubmitted) "Auto-Submitted on Timer Expiry" else "Submitted Successfully",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            leadingIcon = Icons.Rounded.CheckCircle
                        )
                        Text(exam.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${student.fullName} (${student.studentCode})", style = MaterialTheme.typography.bodyMedium)

                        if (exam.resultsVisibleToStudents) {
                            HorizontalDivider()
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Text("Final Score", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${session.score} / ${session.maxScore}",
                                        style = MaterialTheme.typography.displaySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (session.passed) Color(0xFF00796B) else MaterialTheme.colorScheme.error
                                    )
                                }
                                StatusPill(
                                    label = if (session.passed) "PASSED ($pct%)" else "FAILED ($pct%)",
                                    containerColor = if (session.passed) Color(0xFFD0F5EE) else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (session.passed) Color(0xFF004D40) else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            RuleLine("Time Taken", formatDurationTimer(session.timeSpentSeconds))
                            RuleLine("Focus Alerts", "${session.tabSwitchCount}")
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Results are currently withheld by the Host. Your responses have been securely saved.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (exam.resultsVisibleToStudents) {
                item {
                    Text(
                        text = "Question Breakdown",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                itemsIndexed(questions) { idx, qd ->
                    val ans = answersByQuestionId[qd.question.id]
                    val selectedOrig = ans?.selectedIndicesSet() ?: emptySet()
                    val correctOrig = qd.question.correctIndicesSet()
                    val options = qd.question.optionsList()

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Q${idx + 1}", style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily)
                                val awarded = ans?.marksAwarded ?: 0.0
                                StatusPill(
                                    label = when {
                                        selectedOrig.isEmpty() -> "Skipped (0.0)"
                                        ans?.isCorrect == true -> "Correct (+$awarded)"
                                        else -> "Incorrect ($awarded)"
                                    },
                                    containerColor = when {
                                        selectedOrig.isEmpty() -> MaterialTheme.colorScheme.surfaceVariant
                                        ans?.isCorrect == true -> Color(0xFFD0F5EE)
                                        else -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    contentColor = when {
                                        selectedOrig.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                                        ans?.isCorrect == true -> Color(0xFF004D40)
                                        else -> MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                            Text(qd.question.prompt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Your answer: ${if (selectedOrig.isEmpty()) "None" else selectedOrig.mapNotNull { options.getOrNull(it) }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Correct answer: ${correctOrig.mapNotNull { options.getOrNull(it) }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF00796B),
                                fontWeight = FontWeight.Medium
                            )
                            if (qd.question.explanation.isNotBlank()) {
                                Text(
                                    text = qd.question.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Return to ExamPulse Portal")
                }
            }
        }
    }
}
