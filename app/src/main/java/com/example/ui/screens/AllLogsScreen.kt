package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SupportedApp
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessageLogCard
import com.example.ui.components.SearchInputField
import com.example.ui.viewmodel.ExportScope
import com.example.ui.viewmodel.LogsViewModel
import com.example.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllLogsScreen(
    viewModel: LogsViewModel,
    onOpenConversation: (Long) -> Unit,
    onOpenExport: (ExportScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val filteredMessages by viewModel.filteredMessages.collectAsStateWithLifecycle()
    val availableSenders by viewModel.availableSenders.collectAsStateWithLifecycle()
    val availableGroups by viewModel.availableGroups.collectAsStateWithLifecycle()

    var showSenderMenu by remember { mutableStateOf(false) }
    var showGroupMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val dateRangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filterState.startDateMillis,
            initialSelectedEndDateMillis = filterState.endDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = dateRangeState.selectedStartDateMillis
                    val end = dateRangeState.selectedEndDateMillis ?: start
                    viewModel.setDateRange(start, end)
                    showDatePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setDateRange(null, null)
                    showDatePicker = false
                }) { Text("Clear") }
            }
        ) {
            DateRangePicker(state = dateRangeState, modifier = Modifier.height(420.dp))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "All Logs",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${filteredMessages.size} message(s) matching filters",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    val scope = when {
                        filterState.senderFilter != null ->
                            ExportScope.SenderOnly(filterState.senderFilter!!, filterState.appFilter)
                        filterState.appFilter != null ->
                            ExportScope.AppOnly(filterState.appFilter!!)
                        else -> ExportScope.AllLogs
                    }
                    onOpenExport(scope)
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("all_logs_export_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Export filtered logs"
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchInputField(
                query = filterState.keyword,
                onQueryChange = viewModel::updateKeyword,
                placeholder = "Search across apps, senders, groups, messages...",
                testTag = "global_search_input"
            )

            // Application Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterState.appFilter == null,
                        onClick = { viewModel.setAppFilter(null) },
                        label = { Text("All Apps") }
                    )
                }
                items(SupportedApp.entries) { app ->
                    FilterChip(
                        selected = filterState.appFilter == app,
                        onClick = {
                            viewModel.setAppFilter(if (filterState.appFilter == app) null else app)
                        },
                        label = { Text(app.shortName) }
                    )
                }
            }

            // Secondary Filter Chips: Sender, Group, Date Range
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterState.senderFilter != null,
                        onClick = { showSenderMenu = true },
                        label = { Text(filterState.senderFilter ?: "Sender: All") }
                    )
                    DropdownMenu(
                        expanded = showSenderMenu,
                        onDismissRequest = { showSenderMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Senders") },
                            onClick = {
                                viewModel.setSenderFilter(null)
                                showSenderMenu = false
                            }
                        )
                        availableSenders.forEach { sender ->
                            DropdownMenuItem(
                                text = { Text(sender) },
                                onClick = {
                                    viewModel.setSenderFilter(sender)
                                    showSenderMenu = false
                                }
                            )
                        }
                    }
                }

                item {
                    FilterChip(
                        selected = filterState.groupFilter != null,
                        onClick = { showGroupMenu = true },
                        label = { Text(filterState.groupFilter ?: "Group: All") }
                    )
                    DropdownMenu(
                        expanded = showGroupMenu,
                        onDismissRequest = { showGroupMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("All Groups") },
                            onClick = {
                                viewModel.setGroupFilter(null)
                                showGroupMenu = false
                            }
                        )
                        availableGroups.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group) },
                                onClick = {
                                    viewModel.setGroupFilter(group)
                                    showGroupMenu = false
                                }
                            )
                        }
                    }
                }

                item {
                    val dateLabel = if (filterState.startDateMillis != null) {
                        "${DateTimeUtils.formatShortDate(filterState.startDateMillis!!)} - ${DateTimeUtils.formatShortDate(filterState.endDateMillis ?: filterState.startDateMillis!!)}"
                    } else {
                        "Date Range"
                    }
                    FilterChip(
                        selected = filterState.startDateMillis != null,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null
                            )
                        },
                        label = { Text(dateLabel) }
                    )
                }

                if (filterState.hasActiveFilters) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.clearFilters() },
                            label = { Text("Clear Filters") }
                        )
                    }
                }
            }
        }

        if (filteredMessages.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.SearchOff,
                title = if (filterState.hasActiveFilters) "No matching logs" else "No logs captured yet",
                subtitle = if (filterState.hasActiveFilters) {
                    "Try clearing or adjusting your search query, app, sender, or date filters."
                } else {
                    "Once matching notifications arrive from WhatsApp, Messenger, or Instagram, they will appear here."
                },
                actionLabel = if (filterState.hasActiveFilters) "Clear Filters" else null,
                onAction = if (filterState.hasActiveFilters) {
                    { viewModel.clearFilters() }
                } else null
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredMessages, key = { it.id }) { msg ->
                    MessageLogCard(
                        message = msg,
                        showAppBadge = true,
                        onOpenConversation = { onOpenConversation(msg.conversationId) },
                        onDeleteMessage = { viewModel.deleteMessage(msg.id) }
                    )
                }
            }
        }
    }
}
