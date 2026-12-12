package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.SenderEntity
import com.example.model.MatchMode
import com.example.model.SupportedApp
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlatformAvatar
import com.example.ui.components.SearchInputField
import com.example.ui.theme.platformColorsFor
import com.example.ui.viewmodel.ExportScope
import com.example.ui.viewmodel.ManageSendersViewModel

@Composable
fun ManageSendersScreen(
    viewModel: ManageSendersViewModel,
    onExportSender: (ExportScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedApp by viewModel.selectedApp.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val senders by viewModel.filteredSenders.collectAsStateWithLifecycle()
    val senderCounts by viewModel.senderCountsByApp.collectAsStateWithLifecycle()
    val defaultMatchMode by viewModel.defaultMatchMode.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSender by remember { mutableStateOf<SenderEntity?>(null) }
    var deletingSender by remember { mutableStateOf<SenderEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.feedback.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (showAddDialog) {
        SenderEditorDialog(
            title = "Add Sender to ${selectedApp.displayName}",
            app = selectedApp,
            initialName = "",
            initialExactMatch = defaultMatchMode == MatchMode.EXACT,
            confirmLabel = "Add Sender",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, exact ->
                viewModel.addSender(selectedApp, name, exact) {
                    showAddDialog = false
                }
            }
        )
    }

    editingSender?.let { target ->
        SenderEditorDialog(
            title = "Edit Sender",
            app = SupportedApp.fromPackageName(target.packageName) ?: selectedApp,
            initialName = target.senderName,
            initialExactMatch = target.exactMatch,
            confirmLabel = "Save",
            onDismiss = { editingSender = null },
            onConfirm = { name, exact ->
                viewModel.updateSender(target, name, exact) {
                    editingSender = null
                }
            }
        )
    }

    deletingSender?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSender = null },
            title = { Text("Delete Sender?") },
            text = {
                Text("Remove \"${target.senderName}\" from ${selectedApp.displayName}? Previously captured messages remain saved in your database.")
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteSender(target)
                    deletingSender = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSender = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add sender") },
                text = { Text("Add Sender") },
                modifier = Modifier.testTag("add_sender_fab")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "Manage Senders",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Configure monitored usernames & senders per platform",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ScrollableTabRow(
                selectedTabIndex = SupportedApp.entries.indexOf(selectedApp),
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background,
                divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
            ) {
                SupportedApp.entries.forEach { app ->
                    val count = senderCounts[app] ?: 0
                    Tab(
                        selected = selectedApp == app,
                        onClick = { viewModel.selectApp(app) },
                        modifier = Modifier.testTag("senders_tab_${app.name.lowercase()}"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlatformAvatar(app = app, size = 22.dp)
                                Text("${app.shortName} ($count)")
                            }
                        }
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                SearchInputField(
                    query = searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    placeholder = "Search ${selectedApp.shortName} senders...",
                    testTag = "sender_search_input"
                )
            }

            if (senders.isEmpty()) {
                val hint = when (selectedApp) {
                    SupportedApp.WHATSAPP -> "e.g., Subah Saraf, Rahim Traders"
                    SupportedApp.MESSENGER -> "e.g., Subah Saraf, John Business"
                    SupportedApp.INSTAGRAM -> "e.g., @subah_saraf, @business_account"
                }
                EmptyStateView(
                    icon = Icons.Filled.PersonAdd,
                    title = if (searchQuery.isBlank()) {
                        "No ${selectedApp.displayName} senders yet"
                    } else {
                        "No matching senders"
                    },
                    subtitle = if (searchQuery.isBlank()) {
                        "Add senders to monitor ($hint). Only notifications matching enabled rules for ${selectedApp.displayName} will be saved."
                    } else {
                        "No configured sender matches \"$searchQuery\"."
                    },
                    actionLabel = if (searchQuery.isBlank()) "Add Sender" else null,
                    onAction = if (searchQuery.isBlank()) {
                        { showAddDialog = true }
                    } else null
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(senders, key = { it.id }) { sender ->
                        SenderRuleCard(
                            app = selectedApp,
                            sender = sender,
                            onToggleEnabled = { viewModel.toggleEnabled(sender) },
                            onToggleExactMatch = { viewModel.toggleExactMatch(sender) },
                            onEdit = { editingSender = sender },
                            onDelete = { deletingSender = sender },
                            onExportSender = {
                                onExportSender(ExportScope.SenderOnly(sender.senderName, selectedApp))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SenderRuleCard(
    app: SupportedApp,
    sender: SenderEntity,
    onToggleEnabled: () -> Unit,
    onToggleExactMatch: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExportSender: () -> Unit
) {
    val platformColors = platformColorsFor(app)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (sender.isEnabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sender.senderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sender.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (sender.exactMatch) {
                                platformColors.container
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(8.dp),
                            onClick = onToggleExactMatch
                        ) {
                            Text(
                                text = if (sender.exactMatch) "Exact Match" else "Flexible Match",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sender.exactMatch) {
                                    platformColors.accent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = if (sender.isEnabled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (sender.isEnabled) "Active" else "Disabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sender.isEnabled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Switch(
                    checked = sender.isEnabled,
                    onCheckedChange = { onToggleEnabled() },
                    modifier = Modifier.testTag("sender_switch_${sender.id}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExportSender,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Export sender logs",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit sender",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete sender",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SenderEditorDialog(
    title: String,
    app: SupportedApp,
    initialName: String,
    initialExactMatch: Boolean,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var exactMatch by remember(initialExactMatch) { mutableStateOf(initialExactMatch) }

    val placeholder = when (app) {
        SupportedApp.WHATSAPP -> "Subah Saraf"
        SupportedApp.MESSENGER -> "John Business"
        SupportedApp.INSTAGRAM -> "@subah_saraf"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Sender Name or Username") },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sender_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exact Match Only",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (exactMatch) {
                                "Requires full sender match (case-insensitive, @ tolerant)"
                            } else {
                                "Flexible word-boundary matching (avoids accidental partial hits)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = exactMatch,
                        onCheckedChange = { exactMatch = it },
                        modifier = Modifier.testTag("sender_exact_match_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, exactMatch) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("sender_dialog_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
