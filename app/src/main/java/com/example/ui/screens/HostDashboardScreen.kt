package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionState
import com.example.data.ExamSessionEntity
import com.example.data.SessionStatus
import com.example.data.StudentEntity
import com.example.ui.components.EmptyStateIllustrationCard
import com.example.ui.components.MetricBentoCard
import com.example.ui.components.StatusPill
import com.example.ui.components.buildShareableExamLink
import com.example.ui.components.buildShareableStudentLink
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatClockTime
import com.example.ui.components.formatDurationTimer
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState

private enum class MonitorFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    NOT_STARTED("Not Started"),
    ALERTS("Alerts")
}

@Composable
fun HostDashboardScreen(
    state: HostUiState,
    viewModel: CbtViewModel,
    onCreateTimedExam: () -> Unit,
    onNavigateToExams: () -> Unit,
    onNavigateToReports: () -> Unit
) {
    val context = LocalContext.current
    val selectedExam = remember(state.exams, state.selectedMonitorExamId) {
        state.exams.find { it.id == state.selectedMonitorExamId } ?: state.exams.firstOrNull()
    }
    val examSessions = remember(state.sessions, selectedExam?.id) {
        if (selectedExam == null) emptyList()
        else state.sessions.filter { it.examId == selectedExam.id }
    }
    val studentsMap = remember(state.students) {
        state.students.associateBy { it.id }
    }

    var filter by remember { mutableStateOf(MonitorFilter.ALL) }
    var inspectedSession by remember { mutableStateOf<Pair<ExamSessionEntity, StudentEntity?>?>(null) }

    val totalCount = examSessions.size
    val activeCount = examSessions.count { it.sessionStatus() == SessionStatus.ACTIVE }
    val completedCount = examSessions.count { it.sessionStatus() == SessionStatus.COMPLETED }
    val notStartedCount = examSessions.count { it.sessionStatus() == SessionStatus.NOT_STARTED }
    val alertCount = examSessions.count { it.tabSwitchCount > 0 || it.inactivityAlerts > 0 || it.connectionState() != ConnectionState.ONLINE }

    val filteredSessions = remember(examSessions, filter) {
        when (filter) {
            MonitorFilter.ALL -> examSessions
            MonitorFilter.ACTIVE -> examSessions.filter { it.sessionStatus() == SessionStatus.ACTIVE }
            MonitorFilter.COMPLETED -> examSessions.filter { it.sessionStatus() == SessionStatus.COMPLETED }
            MonitorFilter.NOT_STARTED -> examSessions.filter { it.sessionStatus() == SessionStatus.NOT_STARTED }
            MonitorFilter.ALERTS -> examSessions.filter {
                it.tabSwitchCount > 0 || it.inactivityAlerts > 0 || it.connectionState() != ConnectionState.ONLINE
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.exams.isEmpty()) {
            item {
                EmptyStateIllustrationCard(
                    title = "No Examinations Configured",
                    description = "Create an examination from the Exams tab to allocate students and start live monitoring."
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onCreateTimedExam,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Create Your First Exam")
                }
            }
            return@LazyColumn
        }

        // Exam Selector Strip + Quick Create Timed Exam CTA
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Active Monitoring Target",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onCreateTimedExam,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("dashboard_create_exam_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Create Timed Exam")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.exams.forEach { exam ->
                        val isSelected = exam.id == selectedExam?.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.selectMonitorExam(exam.id) },
                            label = {
                                Text(
                                    text = "${exam.title} (${exam.accessCode})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }

        // KPI Bento Grid
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 600.dp
                if (isWide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MetricBentoCard(
                            title = "Total Students",
                            value = totalCount.toString(),
                            subtitle = "Allocated candidates",
                            icon = Icons.Rounded.Groups,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoCard(
                            title = "Active Now",
                            value = activeCount.toString(),
                            subtitle = "${if (totalCount > 0) (activeCount * 100 / totalCount) else 0}% in progress",
                            icon = Icons.Rounded.PlayCircle,
                            accentColor = Color(0xFF00897B),
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoCard(
                            title = "Completed",
                            value = completedCount.toString(),
                            subtitle = "${if (totalCount > 0) (completedCount * 100 / totalCount) else 0}% submitted",
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = Color(0xFF2563EB),
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoCard(
                            title = "Not Started",
                            value = notStartedCount.toString(),
                            subtitle = "$alertCount active alert(s)",
                            icon = Icons.Rounded.HourglassTop,
                            accentColor = Color(0xFFD97706),
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricBentoCard(
                                title = "Total Students",
                                value = totalCount.toString(),
                                subtitle = "Allocated candidates",
                                icon = Icons.Rounded.Groups,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBentoCard(
                                title = "Active Now",
                                value = activeCount.toString(),
                                subtitle = "${if (totalCount > 0) (activeCount * 100 / totalCount) else 0}% in progress",
                                icon = Icons.Rounded.PlayCircle,
                                accentColor = Color(0xFF00897B),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricBentoCard(
                                title = "Completed",
                                value = completedCount.toString(),
                                subtitle = "${if (totalCount > 0) (completedCount * 100 / totalCount) else 0}% submitted",
                                icon = Icons.Rounded.CheckCircle,
                                accentColor = Color(0xFF2563EB),
                                modifier = Modifier.weight(1f)
                            )
                            MetricBentoCard(
                                title = "Not Started",
                                value = notStartedCount.toString(),
                                subtitle = "$alertCount active alert(s)",
                                icon = Icons.Rounded.HourglassTop,
                                accentColor = Color(0xFFD97706),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Quick Controls & Share Link Card
        if (selectedExam != null) {
            item {
                val shareableExamUrl = buildShareableExamLink(
                    accessCode = selectedExam.accessCode,
                    localServerEnabled = state.preferences.localServerEnabled,
                    localServerUrl = state.preferences.localServerUrl
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.preferences.localServerEnabled) {
                                        "Live Any-Device Exam Link"
                                    } else {
                                        "Exam Access Link (Configure Server for Web Access)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = shareableExamUrl,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                label = selectedExam.accessCode,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.simulateLivePulse(selectedExam.id) },
                                modifier = Modifier.weight(1f).testTag("simulate_pulse_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Pulse", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    shareTextContent(
                                        context,
                                        "Join ${selectedExam.title}",
                                        "Exam: ${selectedExam.title}\nOpen on any browser or ExamPulse app:\n$shareableExamUrl\nAccess Code: ${selectedExam.accessCode}\nDuration: ${selectedExam.durationMinutes} mins"
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Link", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.selectReportExam(selectedExam.id)
                                    onNavigateToReports()
                                },
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Results", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Student Activity Monitor Header + Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Student Activity Monitor",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MonitorFilter.entries.forEach { itemFilter ->
                        FilterChip(
                            selected = filter == itemFilter,
                            onClick = { filter = itemFilter },
                            label = { Text(itemFilter.label) }
                        )
                    }
                }
            }
        }

        if (filteredSessions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No student sessions match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredSessions, key = { it.id }) { session ->
                val student = studentsMap[session.studentId]
                StudentMonitorCard(
                    session = session,
                    student = student,
                    onClick = { inspectedSession = session to student }
                )
            }
        }
    }

    inspectedSession?.let { (session, student) ->
        val exam = selectedExam
        AlertDialog(
            onDismissRequest = { inspectedSession = null },
            title = {
                Text(student?.fullName ?: "Candidate #${session.studentId}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${student?.studentCode ?: "-"} • ${student?.cohortGroup ?: "-"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider()
                    DetailRow("Exam Status", session.sessionStatus().label)
                    DetailRow("Connection", session.connectionState().label)
                    DetailRow("Progress", "${session.answeredCount}/${session.totalQuestions} (${session.progressPercent()}%)")
                    DetailRow("Current Question", "Q${session.currentQuestionIndex + 1}")
                    DetailRow("Login Time", formatClockTime(session.loginTimeMillis))
                    DetailRow("Started At", formatClockTime(session.startedAtMillis))
                    DetailRow("Submitted At", formatClockTime(session.submittedAtMillis))
                    DetailRow("Time Spent", formatDurationTimer(session.timeSpentSeconds))
                    DetailRow("Tab / Focus Alerts", "${session.tabSwitchCount}")
                    DetailRow("Inactivity Alerts", "${session.inactivityAlerts}")
                    if (session.sessionStatus() == SessionStatus.COMPLETED) {
                        DetailRow("Score", "${session.score} / ${session.maxScore} (${if (session.passed) "PASS" else "FAIL"})")
                    }
                    HorizontalDivider()
                    val individualLink = buildShareableStudentLink(
                        accessCode = exam?.accessCode ?: "",
                        token = session.individualLinkToken,
                        localServerEnabled = state.preferences.localServerEnabled,
                        localServerUrl = state.preferences.localServerUrl
                    )
                    Text(
                        text = "Individual Exam Link (Any Device)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = individualLink,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Student Link", individualLink)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                shareTextContent(
                                    context,
                                    "Personal Exam Link for ${student?.fullName ?: "Student"}",
                                    "Exam: ${exam?.title ?: ""}\nPersonal Link: $individualLink\nToken: ${session.individualLinkToken}\nPasscode: ${student?.passcode ?: "1234"}"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedSession = null }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun StudentMonitorCard(
    session: ExamSessionEntity,
    student: StudentEntity?,
    onClick: () -> Unit
) {
    val status = session.sessionStatus()
    val (pillBg, pillFg) = when (status) {
        SessionStatus.ACTIVE -> Color(0xFFD0F5EE) to Color(0xFF004D40)
        SessionStatus.COMPLETED -> Color(0xFFDBEAFE) to Color(0xFF1E3A8A)
        SessionStatus.NOT_STARTED -> Color(0xFFF3F4F6) to Color(0xFF4B5563)
    }
    val progress = session.progressPercent()
    val conn = session.connectionState()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when (conn) {
                                    ConnectionState.ONLINE -> Color(0xFF10B981)
                                    ConnectionState.INTERRUPTED -> Color(0xFFF59E0B)
                                    ConnectionState.OFFLINE -> Color(0xFF9CA3AF)
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = student?.fullName ?: "Student #${session.studentId}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${student?.studentCode ?: "-"} • ${student?.cohortGroup ?: "-"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusPill(label = status.label, containerColor = pillBg, contentColor = pillFg)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = when (status) {
                        SessionStatus.COMPLETED -> Color(0xFF2563EB)
                        SessionStatus.ACTIVE -> Color(0xFF00897B)
                        SessionStatus.NOT_STARTED -> MaterialTheme.colorScheme.outline
                    }
                )
                Text(
                    text = "$progress%",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = formatDurationTimer(session.timeSpentSeconds),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (conn == ConnectionState.ONLINE) Icons.Rounded.Wifi else Icons.Rounded.SignalWifiOff,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = conn.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (session.tabSwitchCount > 0 || session.inactivityAlerts > 0) {
                    StatusPill(
                        label = "${session.tabSwitchCount} Focus / ${session.inactivityAlerts} Idle",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        leadingIcon = Icons.Rounded.Warning
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = "View personal link",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            fontFamily = JetBrainsMonoFontFamily
        )
    }
}
