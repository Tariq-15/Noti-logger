package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ExportFormat
import com.example.model.SupportedApp
import com.example.ui.viewmodel.ExportScope
import com.example.ui.viewmodel.ExportViewModel
import com.example.ui.viewmodel.PendingExportPayload

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExportBottomSheet(
    exportViewModel: ExportViewModel,
    initialScope: ExportScope = ExportScope.AllLogs,
    availableScopes: List<ExportScope> = listOf(
        ExportScope.AllLogs,
        ExportScope.AppOnly(SupportedApp.WHATSAPP),
        ExportScope.AppOnly(SupportedApp.MESSENGER),
        ExportScope.AppOnly(SupportedApp.INSTAGRAM)
    ),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedScope by remember(initialScope) { mutableStateOf(initialScope) }
    var selectedFormat by remember { mutableStateOf(ExportFormat.CSV) }
    var pendingPayload by remember { mutableStateOf<PendingExportPayload?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(selectedFormat.mimeType)
    ) { uri ->
        val payload = pendingPayload
        if (uri != null && payload != null) {
            exportViewModel.writeExportToUri(uri, payload)
            pendingPayload = null
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Export Captured Logs",
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Includes application, group/conversation, sender, message, date, and time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Export Scope",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableScopes.forEach { scope ->
                    FilterChip(
                        selected = selectedScope == scope,
                        onClick = { selectedScope = scope },
                        label = { Text(scope.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "File Format",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(modifier = Modifier.height(8.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ExportFormat.entries.forEachIndexed { index, format ->
                    SegmentedButton(
                        selected = selectedFormat == format,
                        onClick = { selectedFormat = format },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ExportFormat.entries.size
                        )
                    ) {
                        Text("${format.label} (.${format.extension})")
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        exportViewModel.prepareExport(selectedScope, selectedFormat) { payload ->
                            exportViewModel.buildShareIntent(payload) { intent ->
                                context.startActivity(
                                    android.content.Intent.createChooser(intent, "Share ${payload.fileName}")
                                )
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }

                Button(
                    onClick = {
                        exportViewModel.prepareExport(selectedScope, selectedFormat) { payload ->
                            pendingPayload = payload
                            saveDocumentLauncher.launch(payload.fileName)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save File")
                }
            }
        }
    }
}
