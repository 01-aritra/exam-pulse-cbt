package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExamEntity
import com.example.data.ExamStatus
import com.example.ui.components.EmptyStateIllustrationCard
import com.example.ui.components.StatusPill
import com.example.ui.components.buildShareableExamLink
import com.example.ui.components.buildShareableStudentLink
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatTimestampShort
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostExamsScreen(
    state: HostUiState,
    viewModel: CbtViewModel,
    onOpenExamBuilder: (ExamEntity?) -> Unit
) {
    var sharingExam by remember { mutableStateOf<ExamEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenExamBuilder(null) },
                modifier = Modifier.testTag("create_exam_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create Exam")
            }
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
                Text(
                    text = "Examinations & Scheduling",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Configure duration, negative marking, schedule windows, and shareable links.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.exams.isEmpty()) {
                item {
                    EmptyStateIllustrationCard(
                        title = "No Examinations Yet",
                        description = "Tap + to schedule a new CBT exam and allocate questions and students."
                    )
                }
            } else {
                items(state.exams, key = { it.id }) { exam ->
                    val linkedQCount = state.examQuestionRefs.count { it.examId == exam.id }
                    val allocatedCount = state.sessions.count { it.examId == exam.id }
                    val status = exam.examStatus()
                    val (badgeBg, badgeFg) = when (status) {
                        ExamStatus.LIVE -> Color(0xFFD0F5EE) to Color(0xFF004D40)
                        ExamStatus.SCHEDULED -> Color(0xFFFEF3C7) to Color(0xFF78350F)
                        ExamStatus.COMPLETED -> Color(0xFFDBEAFE) to Color(0xFF1E3A8A)
                        ExamStatus.DRAFT -> Color(0xFFF3F4F6) to Color(0xFF4B5563)
                    }

                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exam.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Code: ${exam.accessCode} • ${exam.durationMinutes} mins • ${exam.totalMarks} marks",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                StatusPill(label = status.label, containerColor = badgeBg, contentColor = badgeFg)
                            }

                            Text(
                                text = "$linkedQCount question(s) • $allocatedCount student(s) allocated • Pass >= ${exam.passingPercentage}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${formatTimestampShort(exam.scheduledStartMillis)} -> ${formatTimestampShort(exam.scheduledEndMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider()

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (status != ExamStatus.LIVE) {
                                    OutlinedButton(
                                        onClick = { viewModel.updateExamStatus(exam, ExamStatus.LIVE) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Go Live", maxLines = 1)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { viewModel.updateExamStatus(exam, ExamStatus.COMPLETED) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("End", maxLines = 1)
                                    }
                                }

                                OutlinedButton(
                                    onClick = { sharingExam = exam },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Links", maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { viewModel.openSampleExamPreview(exam.id) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("preview_exam_${exam.id}_button")
                                ) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Preview", maxLines = 1)
                                }

                                IconButton(
                                    onClick = { onOpenExamBuilder(exam) }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit exam")
                                }
                                IconButton(
                                    onClick = { viewModel.deleteExam(exam) }
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete exam",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    sharingExam?.let { exam ->
        ShareExamLinksDialog(
            exam = exam,
            state = state,
            isNewlyCreated = false,
            onDismiss = { sharingExam = null }
        )
    }
}

@Composable
fun ShareExamLinksDialog(
    exam: ExamEntity,
    state: HostUiState,
    isNewlyCreated: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sessions = state.sessions.filter { it.examId == exam.id }
    val stuMap = state.students.associateBy { it.id }
    val shareableExamUrl = buildShareableExamLink(
        accessCode = exam.accessCode,
        localServerEnabled = state.preferences.localServerEnabled,
        localServerUrl = state.preferences.localServerUrl
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isNewlyCreated) "Exam Created • ${exam.accessCode}"
                else "Share Links • ${exam.accessCode}"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isNewlyCreated) {
                    Text(
                        text = "'${exam.title}' (${exam.durationMinutes} min timer) is ready. Share the link below with students:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (state.preferences.localServerEnabled) {
                        "Any-Device Web & App Link"
                    } else {
                        "Shareable Exam Link"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = shareableExamUrl,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!state.preferences.localServerEnabled) {
                    Text(
                        text = "Tip: Connect a LAN or cloud server under Server settings so students on laptops, iOS, or Android browsers can open this URL directly.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "Exam Link", shareableExamUrl) },
                        modifier = Modifier.weight(1f).testTag("copy_generated_exam_link_btn")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Link")
                    }
                    OutlinedButton(
                        onClick = {
                            shareTextContent(
                                context,
                                "Exam Link: ${exam.title}",
                                "Join '${exam.title}' (${exam.durationMinutes} mins) from any browser or ExamPulse app:\n$shareableExamUrl\nAccess Code: ${exam.accessCode}"
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("share_generated_exam_link_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                }

                HorizontalDivider()
                Text(
                    text = "Individual Student Links (${sessions.size})",
                    style = MaterialTheme.typography.labelLarge
                )
                if (sessions.isEmpty()) {
                    Text(
                        text = "No students allocated yet. Edit the exam to allocate students.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sessions.forEach { sess ->
                        val stu = stuMap[sess.studentId]
                        val personalUrl = buildShareableStudentLink(
                            accessCode = exam.accessCode,
                            token = sess.individualLinkToken,
                            localServerEnabled = state.preferences.localServerEnabled,
                            localServerUrl = state.preferences.localServerUrl
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stu?.fullName ?: "Student"} (${stu?.studentCode ?: ""})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = personalUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { copyToClipboard(context, "Personal Link", personalUrl) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy personal link", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    shareTextContent(
                                        context,
                                        "Personal Exam Link • ${exam.title}",
                                        "Personal Link for ${stu?.fullName ?: "Candidate"}:\n$personalUrl\nPasscode: ${stu?.passcode ?: "1234"}"
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share personal link", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
