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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.CapturedMessageEntity
import com.example.model.SupportedApp
import com.example.ui.components.AppBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SearchInputField
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.platformColorsFor
import com.example.ui.viewmodel.ConversationDetailViewModel
import com.example.ui.viewmodel.ExportScope
import com.example.util.DateTimeUtils

private sealed class ConversationTimelineItem {
    data class DateSeparator(val header: String) : ConversationTimelineItem()
    data class MessageRow(val message: CapturedMessageEntity) : ConversationTimelineItem()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationDetailScreen(
    viewModel: ConversationDetailViewModel,
    onBack: () -> Unit,
    onExportGroup: (ExportScope) -> Unit,
    modifier: Modifier = Modifier
) {
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val senders by viewModel.sendersInConversation.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedSender by viewModel.selectedSender.collectAsStateWithLifecycle()
    val sortNewestFirst by viewModel.sortNewestFirst.collectAsStateWithLifecycle()

    val app = SupportedApp.fromPackageName(conversation?.packageName) ?: SupportedApp.WHATSAPP
    val convTitle = conversation?.conversationName ?: "Unknown Conversation"

    val timelineItems = remember(messages) {
        buildList {
            var currentHeader: String? = null
            for (msg in messages) {
                val header = DateTimeUtils.formatDateHeader(msg.originalTimestamp)
                if (header != currentHeader) {
                    add(ConversationTimelineItem.DateSeparator(header))
                    currentHeader = header
                }
                add(ConversationTimelineItem.MessageRow(msg))
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = convTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppBadge(app = app)
                            Text(
                                text = "${messages.size} message(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("conv_detail_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleSortOrder() },
                        modifier = Modifier.testTag("conv_detail_sort")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = if (sortNewestFirst) "Sorted newest first" else "Sorted oldest first"
                        )
                    }
                    conversation?.let { conv ->
                        IconButton(
                            onClick = { onExportGroup(ExportScope.GroupOnly(conv.id, conv.conversationName)) },
                            modifier = Modifier.testTag("conv_detail_export")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Export group logs"
                            )
                        }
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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchInputField(
                    query = searchQuery,
                    onQueryChange = viewModel::updateSearchQuery,
                    placeholder = "Search messages in $convTitle...",
                    testTag = "conv_detail_search_input"
                )

                if (senders.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSender == null,
                                onClick = { viewModel.selectSender(null) },
                                label = { Text("All Senders") }
                            )
                        }
                        items(senders) { sender ->
                            FilterChip(
                                selected = selectedSender == sender,
                                onClick = {
                                    viewModel.selectSender(if (selectedSender == sender) null else sender)
                                },
                                label = { Text(sender) }
                            )
                        }
                    }
                }
            }

            if (timelineItems.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Forum,
                    title = "No matching messages",
                    subtitle = "No captured messages match your search in this conversation."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = timelineItems,
                        key = { item ->
                            when (item) {
                                is ConversationTimelineItem.DateSeparator -> "hdr_${item.header}"
                                is ConversationTimelineItem.MessageRow -> "msg_${item.message.id}"
                            }
                        }
                    ) { item ->
                        when (item) {
                            is ConversationTimelineItem.DateSeparator -> {
                                DateSeparatorRow(label = item.header)
                            }
                            is ConversationTimelineItem.MessageRow -> {
                                ConversationBubbleCard(
                                    app = app,
                                    message = item.message
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateSeparatorRow(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline
        )
    }
}

@Composable
private fun ConversationBubbleCard(
    app: SupportedApp,
    message: CapturedMessageEntity
) {
    val platformColors = platformColorsFor(app)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = platformColors.accent
                )
                Text(
                    text = DateTimeUtils.formatTime(message.originalTimestamp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.messageContent,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${DateTimeUtils.formatDate(message.originalTimestamp)} · Rule: ${message.matchedRuleName}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
