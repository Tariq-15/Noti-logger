package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConversationWithStats
import com.example.model.SupportedApp
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MessageLogCard
import com.example.ui.components.PlatformAvatar
import com.example.ui.components.SearchInputField
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.ExportScope
import com.example.ui.viewmodel.LogsViewModel
import com.example.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLogsScreen(
    supportedApp: SupportedApp,
    viewModel: LogsViewModel,
    onBack: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onExportApp: (ExportScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val allAppMessages by viewModel.observeMessagesForApp(supportedApp)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val conversations by viewModel.observeConversationsForApp(supportedApp)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var keyword by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var selectedSender by remember { mutableStateOf<String?>(null) }
    var startDateMillis by remember { mutableStateOf<Long?>(null) }
    var endDateMillis by remember { mutableStateOf<Long?>(null) }
    var showConversationsTab by remember { mutableStateOf(false) }

    var showGroupMenu by remember { mutableStateOf(false) }
    var showSenderMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val availableGroups = remember(allAppMessages) {
        allAppMessages.map { it.conversationName }.distinct().sortedBy { it.lowercase() }
    }
    val availableSenders = remember(allAppMessages) {
        allAppMessages.map { it.senderName }.distinct().sortedBy { it.lowercase() }
    }

    val filteredMessages = remember(
        allAppMessages,
        keyword,
        selectedGroup,
        selectedSender,
        startDateMillis,
        endDateMillis
    ) {
        val kw = keyword.trim().lowercase()
        allAppMessages.filter { msg ->
            val groupOk = selectedGroup == null || msg.conversationName == selectedGroup
            val senderOk = selectedSender == null || msg.senderName == selectedSender
            val startOk = startDateMillis == null || msg.originalTimestamp >= startDateMillis!!
            val endOk = endDateMillis == null || msg.originalTimestamp <= endDateMillis!!
            val kwOk = kw.isBlank() ||
                msg.messageContent.lowercase().contains(kw) ||
                msg.senderName.lowercase().contains(kw) ||
                msg.conversationName.lowercase().contains(kw)
            groupOk && senderOk && startOk && endOk && kwOk
        }
    }

    if (showDatePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = startDateMillis,
            initialSelectedEndDateMillis = endDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    startDateMillis = rangeState.selectedStartDateMillis?.let { DateTimeUtils.startOfDayMillis(it) }
                    endDateMillis = (rangeState.selectedEndDateMillis ?: rangeState.selectedStartDateMillis)
                        ?.let { DateTimeUtils.endOfDayMillis(it) }
                    showDatePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    startDateMillis = null
                    endDateMillis = null
                    showDatePicker = false
                }) { Text("Clear") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlatformAvatar(app = supportedApp, size = 32.dp)
                        Column {
                            Text(
                                text = supportedApp.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${allAppMessages.size} captured · ${conversations.size} groups",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("app_logs_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onExportApp(ExportScope.AppOnly(supportedApp)) },
                        modifier = Modifier.testTag("app_logs_export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Export ${supportedApp.displayName} logs"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showConversationsTab,
                        onClick = { showConversationsTab = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Message Logs (${filteredMessages.size})")
                    }
                    SegmentedButton(
                        selected = showConversationsTab,
                        onClick = { showConversationsTab = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("Groups (${conversations.size})")
                    }
                }

                SearchInputField(
                    query = keyword,
                    onQueryChange = { keyword = it },
                    placeholder = "Search keyword, group, or sender...",
                    testTag = "app_logs_search_input"
                )

                if (!showConversationsTab) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedGroup != null,
                                onClick = { showGroupMenu = true },
                                label = { Text(selectedGroup ?: "Group: All") }
                            )
                            DropdownMenu(
                                expanded = showGroupMenu,
                                onDismissRequest = { showGroupMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Groups") },
                                    onClick = {
                                        selectedGroup = null
                                        showGroupMenu = false
                                    }
                                )
                                availableGroups.forEach { group ->
                                    DropdownMenuItem(
                                        text = { Text(group) },
                                        onClick = {
                                            selectedGroup = group
                                            showGroupMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            FilterChip(
                                selected = selectedSender != null,
                                onClick = { showSenderMenu = true },
                                label = { Text(selectedSender ?: "Sender: All") }
                            )
                            DropdownMenu(
                                expanded = showSenderMenu,
                                onDismissRequest = { showSenderMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Senders") },
                                    onClick = {
                                        selectedSender = null
                                        showSenderMenu = false
                                    }
                                )
                                availableSenders.forEach { sender ->
                                    DropdownMenuItem(
                                        text = { Text(sender) },
                                        onClick = {
                                            selectedSender = sender
                                            showSenderMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            val dateLabel = if (startDateMillis != null) {
                                "${DateTimeUtils.formatShortDate(startDateMillis!!)} - ${DateTimeUtils.formatShortDate(endDateMillis ?: startDateMillis!!)}"
                            } else {
                                "Date"
                            }
                            FilterChip(
                                selected = startDateMillis != null,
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

                        if (selectedGroup != null || selectedSender != null || startDateMillis != null || keyword.isNotBlank()) {
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        keyword = ""
                                        selectedGroup = null
                                        selectedSender = null
                                        startDateMillis = null
                                        endDateMillis = null
                                    },
                                    label = { Text("Reset") }
                                )
                            }
                        }
                    }
                }
            }

            if (showConversationsTab) {
                val filteredConvs = conversations.filter {
                    keyword.isBlank() || it.conversationName.lowercase().contains(keyword.trim().lowercase())
                }
                if (filteredConvs.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.Forum,
                        title = "No conversations found",
                        subtitle = "Conversations for ${supportedApp.displayName} will appear here once matching messages arrive."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredConvs, key = { it.id }) { conv ->
                            ConversationRowCard(
                                conversation = conv,
                                onClick = { onOpenConversation(conv.id) }
                            )
                        }
                    }
                }
            } else {
                if (filteredMessages.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Filled.Inbox,
                        title = "No ${supportedApp.displayName} messages",
                        subtitle = "Adjust your filters or wait for incoming notifications from configured senders."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredMessages, key = { it.id }) { msg ->
                            MessageLogCard(
                                message = msg,
                                showAppBadge = false,
                                onOpenConversation = { onOpenConversation(msg.conversationId) },
                                onDeleteMessage = { viewModel.deleteMessage(msg.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    conversation: ConversationWithStats,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.conversationName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = DateTimeUtils.formatShortDate(conversation.lastMessageAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val previewText = if (!conversation.lastSenderName.isNullOrBlank() && !conversation.lastMessagePreview.isNullOrBlank()) {
                    "${conversation.lastSenderName}: ${conversation.lastMessagePreview}"
                } else {
                    conversation.lastMessagePreview ?: "No messages"
                }
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${conversation.messageCount} messages · ${conversation.senderCount} sender(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open conversation",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
