package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExamStatus
import com.example.network.WsConnectionStatus
import com.example.ui.components.LocalModeBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.HostUiState
import com.example.viewmodel.ServerSyncState
import com.example.viewmodel.StudentRunnerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GatewayScreen(
    hostState: HostUiState,
    studentState: StudentRunnerUiState,
    serverSyncState: ServerSyncState,
    prefilledLink: String? = null,
    onConsumePrefilledLink: () -> Unit = {},
    onEnterHost: () -> Unit,
    onOpenServerConfig: () -> Unit,
    onDismissBanner: () -> Unit,
    onJoinExam: (codeOrLink: String, studentCode: String, passcode: String) -> Unit,
    onPreviewSampleExam: () -> Unit = {},
    onClearJoinError: () -> Unit
) {
    val liveExams = remember(hostState.exams) {
        hostState.exams.filter { it.examStatus() == ExamStatus.LIVE }
    }
    val primaryLiveExam = liveExams.firstOrNull() ?: hostState.exams.firstOrNull()

    var accessInput by remember(primaryLiveExam?.accessCode) {
        mutableStateOf(primaryLiveExam?.accessCode ?: "")
    }
    var studentCodeInput by remember { mutableStateOf("ADM-2026-001") }
    var passcodeInput by remember { mutableStateOf("123456") }

    LaunchedEffect(prefilledLink) {
        if (!prefilledLink.isNullOrBlank()) {
            accessInput = prefilledLink
            if (prefilledLink.contains("token=", ignoreCase = true)) {
                studentCodeInput = ""
                passcodeInput = ""
            }
            onClearJoinError()
            onConsumePrefilledLink()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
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
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Banner
                Card(
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_cbt_1796976214576),
                            contentDescription = stringResource(R.string.cd_hero_illustration),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF0E1442).copy(alpha = 0.55f),
                                            Color(0xFF0E1442).copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    label = "${liveExams.size} Live Exam(s)",
                                    containerColor = Color(0xFF00BFA5),
                                    contentColor = Color(0xFF00251F),
                                    leadingIcon = Icons.Rounded.AssignmentTurnedIn
                                )
                                StatusPill(
                                    label = "${hostState.students.size} Registered",
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    contentColor = Color.White
                                )
                            }

                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.tagline_cbt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = !hostState.preferences.localBannerDismissed && !hostState.preferences.localServerEnabled) {
                    LocalModeBanner(onDismiss = onDismissBanner)
                }

                // Local LAN Server Bar
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenServerConfig() }
                        .testTag("gateway_server_config_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = if (hostState.preferences.localServerEnabled) Color(0xFF00796B) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (hostState.preferences.localServerEnabled) {
                                        "Server: ${hostState.preferences.localServerUrl}"
                                    } else {
                                        "On-Device Mode (Remote Server Off)"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (hostState.preferences.localServerEnabled) {
                                        if (hostState.preferences.localServerUrl.startsWith("https://", ignoreCase = true) &&
                                            serverSyncState.wsStatus != WsConnectionStatus.CONNECTED
                                        ) {
                                            "Sync: HTTPS Cloud Auto-Sync"
                                        } else {
                                            "WebSocket: ${serverSyncState.wsStatus.label}"
                                        }
                                    } else {
                                        "Tap to connect a Netlify HTTPS site or LAN server"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(onClick = onOpenServerConfig) {
                            Text("Server")
                        }
                    }
                }

                // Host / Admin Control Center Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("enter_host_card")
                        .clickable { onEnterHost() },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.host_portal_title),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "${hostState.preferences.activeStaffName} • ${hostState.preferences.activeStaffRole.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.host_portal_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onEnterHost,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("enter_host_button")
                        ) {
                            Text("Open Host Control Center")
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    }
                }

                // Student Exam Portal Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.student_portal_title),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = stringResource(R.string.student_portal_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = accessInput,
                            onValueChange = {
                                accessInput = it
                                onClearJoinError()
                            },
                            label = { Text("Exam Access Code or Shared Link") },
                            placeholder = { Text("e.g. CS2026 or https://exampulse.cbt/join/CS2026") },
                            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_exam_code_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = studentCodeInput,
                                onValueChange = {
                                    studentCodeInput = it
                                    onClearJoinError()
                                },
                                label = { Text("Admission No. (ID)") },
                                leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("student_id_input")
                            )
                            OutlinedTextField(
                                value = passcodeInput,
                                onValueChange = {
                                    passcodeInput = it
                                    onClearJoinError()
                                },
                                label = { Text("Password (123456)") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("student_passcode_input")
                            )
                        }

                        if (hostState.students.isNotEmpty() && primaryLiveExam != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Quick Fill Allocated Candidates (${primaryLiveExam.accessCode}):",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    hostState.students.take(4).forEach { stu ->
                                        AssistChip(
                                            onClick = {
                                                accessInput = primaryLiveExam.accessCode
                                                studentCodeInput = stu.studentCode
                                                passcodeInput = stu.passcode
                                                onClearJoinError()
                                            },
                                            label = {
                                                Text(
                                                    text = "${stu.studentCode} • ${stu.fullName.substringBefore(" ")}",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (studentState.joinError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = studentState.joinError,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                onJoinExam(accessInput, studentCodeInput, passcodeInput)
                            },
                            enabled = !studentState.isJoining,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("student_join_button")
                        ) {
                            Text(if (studentState.isJoining) "Authenticating..." else "Authenticate & Join Exam")
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }

                        OutlinedButton(
                            onClick = onPreviewSampleExam,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("preview_sample_exam_button")
                        ) {
                            Text("Show Sample Exam Page")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
