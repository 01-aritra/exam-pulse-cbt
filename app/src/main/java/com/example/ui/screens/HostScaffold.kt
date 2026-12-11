package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExamEntity
import com.example.viewmodel.CbtViewModel
import com.example.viewmodel.HostUiState

enum class HostTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    MONITOR(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    EXAMS(R.string.nav_exams, Icons.Rounded.Assignment, Icons.Outlined.Assignment),
    BANK(R.string.nav_bank, Icons.Rounded.Quiz, Icons.Outlined.Quiz),
    STUDENTS(R.string.nav_students, Icons.Rounded.Group, Icons.Outlined.Group),
    REPORTS(R.string.nav_reports, Icons.Rounded.Assessment, Icons.Outlined.Assessment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostWorkspace(
    state: HostUiState,
    viewModel: CbtViewModel,
    onOpenServerConfig: () -> Unit,
    onExitHost: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(HostTab.MONITOR) }
    var showRoleDialog by remember { mutableStateOf(false) }
    var builderOpen by remember { mutableStateOf(false) }
    var editingExamForBuilder by remember { mutableStateOf<ExamEntity?>(null) }
    var newlyCreatedExamForShare by remember { mutableStateOf<ExamEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler {
        if (builderOpen) {
            builderOpen = false
            editingExamForBuilder = null
        } else if (selectedTab != HostTab.MONITOR) {
            selectedTab = HostTab.MONITOR
        } else {
            onExitHost()
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Column {
                            Text(
                                text = "CBT Control Center",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.preferences.activeStaffName} (${state.preferences.activeStaffRole.label})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenServerConfig,
                            modifier = Modifier.testTag("host_server_config_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = "Configure Local Server",
                                tint = if (state.preferences.localServerEnabled) Color(0xFF00796B) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { showRoleDialog = true }
                                .testTag("switch_staff_role_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch Staff Role",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Role",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onExitHost,
                            modifier = Modifier.testTag("exit_host_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = "Back to Portal Gateway"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                        HostTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.titleRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("host_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.weight(0.1f))
                        HostTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        HostTab.MONITOR -> HostDashboardScreen(
                            state = state,
                            viewModel = viewModel,
                            onCreateTimedExam = {
                                editingExamForBuilder = null
                                builderOpen = true
                            },
                            onNavigateToExams = { selectedTab = HostTab.EXAMS },
                            onNavigateToReports = { selectedTab = HostTab.REPORTS }
                        )
                        HostTab.EXAMS -> HostExamsScreen(
                            state = state,
                            viewModel = viewModel,
                            onOpenExamBuilder = { examToEdit ->
                                editingExamForBuilder = examToEdit
                                builderOpen = true
                            }
                        )
                        HostTab.BANK -> HostQuestionBankScreen(state = state, viewModel = viewModel)
                        HostTab.STUDENTS -> HostStudentsScreen(state = state, viewModel = viewModel)
                        HostTab.REPORTS -> HostReportsScreen(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (builderOpen) {
        val generatedCode = remember(editingExamForBuilder?.id, builderOpen) {
            editingExamForBuilder?.accessCode ?: viewModel.generateExamCode()
        }
        HostExamBuilderScreen(
            initialExam = editingExamForBuilder,
            state = state,
            generatedCode = generatedCode,
            onDismiss = {
                builderOpen = false
                editingExamForBuilder = null
            },
            onSave = { exam, questionsInOrder, studentIds ->
                viewModel.saveTimedExamWithQuestions(exam, questionsInOrder, studentIds) { savedExam ->
                    builderOpen = false
                    editingExamForBuilder = null
                    selectedTab = HostTab.EXAMS
                    newlyCreatedExamForShare = savedExam
                }
            }
        )
    }

    newlyCreatedExamForShare?.let { savedExam ->
        ShareExamLinksDialog(
            exam = savedExam,
            state = state,
            isNewlyCreated = true,
            onDismiss = { newlyCreatedExamForShare = null }
        )
    }

    if (showRoleDialog) {
        AlertDialog(
            onDismissRequest = { showRoleDialog = false },
            icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
            title = { Text("Active Console Role (RBAC)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Switch between registered Administrators, Invigilators, and Proctors.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.staffRoles.filter { it.active }.forEach { staff ->
                        val isCurrent = state.preferences.activeStaffName == staff.name
                        ListItem(
                            headlineContent = { Text(staff.name, fontWeight = FontWeight.Medium) },
                            supportingContent = { Text("${staff.staffRole().label} • ${staff.email}") },
                            leadingContent = {
                                RadioButton(
                                    selected = isCurrent,
                                    onClick = {
                                        viewModel.switchStaffRole(staff.name, staff.staffRole())
                                        showRoleDialog = false
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.switchStaffRole(staff.name, staff.staffRole())
                                    showRoleDialog = false
                                }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRoleDialog = false }) { Text("Close") }
            }
        )
    }
}
