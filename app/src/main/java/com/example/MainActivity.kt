package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CbtRepository
import com.example.data.ExamPulseDatabase
import com.example.ui.components.LocalServerConfigDialog
import com.example.ui.screens.GatewayScreen
import com.example.ui.screens.HostWorkspace
import com.example.ui.screens.StudentFlowScreen
import com.example.ui.theme.ExamPulseTheme
import com.example.viewmodel.CbtViewModel

private enum class AppDestination {
    GATEWAY,
    HOST,
    STUDENT
}

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLink(intent)
        setContent {
            ExamPulseTheme {
                val incomingLink by pendingDeepLinkState
                ExamPulseAppRoot(
                    incomingDeepLink = incomingLink,
                    onConsumeIncomingDeepLink = { pendingDeepLinkState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uriString = intent.dataString
            if (!uriString.isNullOrBlank()) {
                pendingDeepLinkState.value = uriString
            }
        }
    }
}

@Composable
fun ExamPulseAppRoot(
    incomingDeepLink: String? = null,
    onConsumeIncomingDeepLink: () -> Unit = {}
) {
    val cbtViewModel: CbtViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = ExamPulseDatabase.getInstance(app)
                val repo = CbtRepository(db.cbtDao(), app)
                CbtViewModel(repo)
            }
        }
    )

    val hostState by cbtViewModel.hostUiState.collectAsStateWithLifecycle()
    val studentState by cbtViewModel.studentRunnerState.collectAsStateWithLifecycle()
    val serverSyncState by cbtViewModel.serverSyncState.collectAsStateWithLifecycle()
    val deepLinkExamInput by cbtViewModel.deepLinkExamInput.collectAsStateWithLifecycle()

    var destination by rememberSaveable { mutableStateOf(AppDestination.GATEWAY) }
    var showServerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(incomingDeepLink) {
        if (!incomingDeepLink.isNullOrBlank()) {
            cbtViewModel.applyIncomingExamLink(incomingDeepLink)
            if (!studentState.isRunning) {
                destination = AppDestination.GATEWAY
            }
            onConsumeIncomingDeepLink()
        }
    }

    LaunchedEffect(studentState.activeJoin) {
        if (studentState.activeJoin != null) {
            destination = AppDestination.STUDENT
        }
    }

    when (destination) {
        AppDestination.GATEWAY -> {
            GatewayScreen(
                hostState = hostState,
                studentState = studentState,
                serverSyncState = serverSyncState,
                prefilledLink = deepLinkExamInput,
                onConsumePrefilledLink = { cbtViewModel.clearDeepLinkExamInput() },
                onEnterHost = { destination = AppDestination.HOST },
                onOpenServerConfig = { showServerDialog = true },
                onDismissBanner = { cbtViewModel.dismissLocalBanner() },
                onJoinExam = { codeOrLink, stuCode, passcode ->
                    cbtViewModel.joinExam(codeOrLink, stuCode, passcode)
                },
                onPreviewSampleExam = { cbtViewModel.openSampleExamPreview() },
                onClearJoinError = { cbtViewModel.clearJoinError() }
            )
        }
        AppDestination.HOST -> {
            HostWorkspace(
                state = hostState,
                viewModel = cbtViewModel,
                onOpenServerConfig = { showServerDialog = true },
                onExitHost = { destination = AppDestination.GATEWAY }
            )
        }
        AppDestination.STUDENT -> {
            if (studentState.activeJoin != null) {
                StudentFlowScreen(
                    runnerState = studentState,
                    hostState = hostState,
                    viewModel = cbtViewModel,
                    onExitStudentFlow = { destination = AppDestination.GATEWAY }
                )
            } else {
                destination = AppDestination.GATEWAY
            }
        }
    }

    if (showServerDialog) {
        LocalServerConfigDialog(
            initialEnabled = hostState.preferences.localServerEnabled,
            initialUrl = hostState.preferences.localServerUrl,
            syncState = serverSyncState,
            onTestConnection = { url -> cbtViewModel.testServerConnection(url) },
            onPushToServer = { cbtViewModel.pushToServer() },
            onPullFromServer = { cbtViewModel.pullFromServer() },
            onSave = { enabled, url -> cbtViewModel.saveServerConfig(enabled, url) },
            onDismiss = { showServerDialog = false }
        )
    }
}
