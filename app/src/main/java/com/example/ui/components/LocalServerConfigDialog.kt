package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.network.WsConnectionStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.ServerSyncState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalServerConfigDialog(
    initialEnabled: Boolean,
    initialUrl: String,
    syncState: ServerSyncState,
    onTestConnection: (String) -> Unit,
    onPushToServer: () -> Unit,
    onPullFromServer: () -> Unit,
    onSave: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(initialEnabled) }
    var serverUrl by remember { mutableStateOf(initialUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Dns, contentDescription = null) },
        title = { Text("Local LAN Server Connection") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Use Local Server Backend",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Sync exams, answers, and live WebSocket proctoring over LAN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("local_server_toggle")
                    )
                }

                StatusPill(
                    label = "WebSocket: ${syncState.wsStatus.label}",
                    containerColor = when (syncState.wsStatus) {
                        WsConnectionStatus.CONNECTED -> Color(0xFFD0F5EE)
                        WsConnectionStatus.CONNECTING -> Color(0xFFFEF3C7)
                        WsConnectionStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
                        WsConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = when (syncState.wsStatus) {
                        WsConnectionStatus.CONNECTED -> Color(0xFF004D40)
                        WsConnectionStatus.CONNECTING -> Color(0xFF78350F)
                        WsConnectionStatus.ERROR -> MaterialTheme.colorScheme.onErrorContainer
                        WsConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Local Server Base URL") },
                    placeholder = { Text("http://192.168.1.50:3000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("local_server_url_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(
                        onClick = { serverUrl = "http://10.0.2.2:3000" },
                        label = { Text("Emulator 10.0.2.2", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = { serverUrl = "http://192.168.1.50:3000" },
                        label = { Text("LAN 192.168.1.50", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall) }
                    )
                }

                OutlinedButton(
                    onClick = { onTestConnection(serverUrl) },
                    enabled = !syncState.isSyncing && serverUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("test_server_button")
                ) {
                    if (syncState.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test Server Connection (/api/health)")
                }

                syncState.testResultMessage?.let { msg ->
                    val isOk = syncState.testSucceeded == true
                    Surface(
                        color = if (isOk) Color(0xFFD0F5EE) else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (isOk) Color(0xFF004D40) else MaterialTheme.colorScheme.onErrorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    text = "Manual Data Sync",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onPushToServer,
                        enabled = !syncState.isSyncing,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Push -> Server", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPullFromServer,
                        enabled = !syncState.isSyncing,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pull <- Server", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(enabled, serverUrl)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_server_config_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
