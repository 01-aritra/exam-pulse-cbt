package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SessionStatus
import com.example.data.StaffRole
import com.example.ui.components.EmptyStateIllustrationCard
import com.example.ui.components.MetricBentoCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatDurationTimer
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ReportsSubTab(val label: String) {
    RESULTS("Results & Analytics"),
    AUDIT("Audit Logs"),
    STAFF("Staff RBAC")
}

@Composable
fun HostReportsScreen(
    state: HostUiState,
    viewModel: CbtViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSubTab by remember { mutableStateOf(ReportsSubTab.RESULTS) }
    var showAddStaffDialog by remember { mutableStateOf(false) }

    val selectedExam = remember(state.exams, state.selectedReportExamId) {
        state.exams.find { it.id == state.selectedReportExamId } ?: state.exams.firstOrNull()
    }
    val completedSessions = remember(state.sessions, selectedExam?.id) {
        if (selectedExam == null) emptyList()
        else state.sessions.filter { it.examId == selectedExam.id && it.sessionStatus() == SessionStatus.COMPLETED }
    }
    val studentsMap = remember(state.students) { state.students.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeSubTab.ordinal) {
            ReportsSubTab.entries.forEach { tab ->
                Tab(
                    selected = activeSubTab == tab,
                    onClick = { activeSubTab = tab },
                    text = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        when (activeSubTab) {
            ReportsSubTab.RESULTS -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.exams.isEmpty()) {
                        item {
                            EmptyStateIllustrationCard(
                                title = "No Reports Available",
                                description = "Create and run an examination to generate performance analytics and CSV exports."
                            )
                        }
                        return@LazyColumn
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.exams.forEach { exam ->
                                FilterChip(
                                    selected = exam.id == selectedExam?.id,
                                    onClick = { viewModel.selectReportExam(exam.id) },
                                    label = { Text("${exam.title} (${exam.accessCode})") }
                                )
                            }
                        }
                    }

                    if (selectedExam != null) {
                        val avgPct = if (completedSessions.isNotEmpty()) {
                            completedSessions.map { s ->
                                if (s.maxScore > 0) (s.score / s.maxScore) * 100.0 else 0.0
                            }.average().roundToInt()
                        } else 0
                        val passCount = completedSessions.count { it.passed }
                        val passRate = if (completedSessions.isNotEmpty()) (passCount * 100 / completedSessions.size) else 0

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                MetricBentoCard(
                                    title = "Average Score",
                                    value = "$avgPct%",
                                    subtitle = "${completedSessions.size} evaluated",
                                    icon = Icons.Rounded.Assessment,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricBentoCard(
                                    title = "Pass Rate",
                                    value = "$passRate%",
                                    subtitle = "$passCount passed (>${selectedExam.passingPercentage}%)",
                                    icon = Icons.Rounded.Security,
                                    accentColor = Color(0xFF00897B),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Question-wise accuracy chart
                        val examQIds = state.examQuestionRefs.filter { it.examId == selectedExam.id }.map { it.questionId }
                        val examQuestions = state.questions.filter { it.id in examQIds }
                        val completedSessionIds = completedSessions.map { it.id }.toSet()

                        if (examQuestions.isNotEmpty() && completedSessions.isNotEmpty()) {
                            val accuracies = examQuestions.mapIndexed { idx, q ->
                                val qAnswers = state.answers.filter { it.sessionId in completedSessionIds && it.questionId == q.id }
                                val pct = if (qAnswers.isEmpty()) 0f else qAnswers.count { it.isCorrect }.toFloat() / qAnswers.size.toFloat()
                                "Q${idx + 1}" to pct
                            }
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Question-Wise Accuracy",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        QuestionAccuracyCanvasChart(
                                            items = accuracies,
                                            barColor = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val csv = viewModel.generateCsvReport(selectedExam.id)
                                        shareTextContent(
                                            context,
                                            "ExamPulse Report - ${selectedExam.title}",
                                            csv
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Export & Share CSV Report")
                            }
                        }

                        item {
                            Text(
                                text = "Student-Wise Results (${completedSessions.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (completedSessions.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No completed submissions yet for '${selectedExam.title}'.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            items(completedSessions, key = { it.id }) { s ->
                                val stu = studentsMap[s.studentId]
                                val pct = if (s.maxScore > 0) ((s.score / s.maxScore) * 100).roundToInt() else 0
                                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stu?.fullName ?: "Student #${s.studentId}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${stu?.studentCode ?: "-"} • Submitted ${formatTimestampShort(s.submittedAtMillis)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                label = if (s.passed) "PASS ($pct%)" else "FAIL ($pct%)",
                                                containerColor = if (s.passed) Color(0xFFD0F5EE) else MaterialTheme.colorScheme.errorContainer,
                                                contentColor = if (s.passed) Color(0xFF004D40) else MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Score: ${s.score}/${s.maxScore}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Time: ${formatDurationTimer(s.timeSpentSeconds)} • Focus Alerts: ${s.tabSwitchCount}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ReportsSubTab.AUDIT -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Security & Activity Audit Trail",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Immutable log of host actions, student logins, exam submissions, and focus alerts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(state.auditLogs, key = { it.id }) { log ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatusPill(
                                        label = "${log.actorRole} • ${log.action}",
                                        containerColor = when (log.actorRole) {
                                            "SYSTEM" -> MaterialTheme.colorScheme.errorContainer
                                            "HOST" -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.secondaryContainer
                                        },
                                        contentColor = when (log.actorRole) {
                                            "SYSTEM" -> MaterialTheme.colorScheme.onErrorContainer
                                            "HOST" -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        leadingIcon = Icons.Rounded.History
                                    )
                                    Text(
                                        text = formatClockTime(log.timestampMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = log.actorName,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            ReportsSubTab.STAFF -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Staff & Invigilator Roles",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Manage role-based access for Administrators, Invigilators, and Proctors.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = { showAddStaffDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Staff")
                            }
                        }
                    }

                    items(state.staffRoles, key = { it.id }) { staff ->
                        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(staff.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${staff.staffRole().label} • ${staff.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = staff.active,
                                    onCheckedChange = { viewModel.toggleStaffActive(staff) }
                                )
                                IconButton(onClick = { viewModel.deleteStaffRole(staff) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove staff", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStaffDialog) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(StaffRole.INVIGILATOR) }
        AlertDialog(
            onDismissRequest = { showAddStaffDialog = false },
            title = { Text("Add Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StaffRole.entries.forEach { sr ->
                            FilterChip(
                                selected = role == sr,
                                onClick = { role = sr },
                                label = { Text(sr.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && email.isNotBlank(),
                    onClick = {
                        viewModel.addStaffRole(name, email, role)
                        showAddStaffDialog = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddStaffDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuestionAccuracyCanvasChart(
    items: List<Pair<String, Float>>,
    barColor: Color,
    trackColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val count = items.size.coerceAtLeast(1)
            val spacing = 14.dp.toPx()
            val totalSpacing = spacing * (count - 1)
            val barWidth = ((size.width - totalSpacing) / count).coerceAtLeast(12f)
            val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

            items.forEachIndexed { index, (_, fraction) ->
                val left = index * (barWidth + spacing)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                val filledHeight = (size.height * fraction.coerceIn(0f, 1f))
                if (filledHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(left, size.height - filledHeight),
                        size = Size(barWidth, filledHeight),
                        cornerRadius = corner
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            items.forEach { (label, frac) ->
                Text(
                    text = "$label\n${(frac * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
