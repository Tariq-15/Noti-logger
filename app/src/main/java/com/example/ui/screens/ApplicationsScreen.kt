package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.SupportedApp
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PlatformAvatar
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.platformColorsFor
import com.example.ui.viewmodel.HierarchyConversationNode
import com.example.ui.viewmodel.LogsViewModel
import com.example.util.DateTimeUtils

/**
 * Applications Screen:
 * Presents the strict 5-Level Hierarchy:
 * LEVEL 1: APPLICATION -> LEVEL 2: GROUP / CONVERSATION -> LEVEL 3: SENDER -> LEVEL 4: MESSAGES -> LEVEL 5: DATE AND TIME
 */
@Composable
fun ApplicationsScreen(
    viewModel: LogsViewModel,
    onOpenAppLogs: (SupportedApp) -> Unit,
    onOpenConversation: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedApp by remember { mutableStateOf(SupportedApp.WHATSAPP) }
    val hierarchy by viewModel.observeHierarchyForApp(selectedApp)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val expandedConversationIds = remember { mutableStateMapOf<Long, Boolean>() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Applications",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "App → Group/Conversation → Sender → Messages → Date & Time",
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
                val selected = selectedApp == app
                Tab(
                    selected = selected,
                    onClick = { selectedApp = app },
                    modifier = Modifier.testTag("apps_tab_${app.name.lowercase()}"),
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformAvatar(app = app, size = 24.dp)
                            Text(
                                text = app.displayName,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                )
            }
        }

        // Level 1 App Header Card
        val colors = platformColorsFor(selectedApp)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                PlatformAvatar(app = selectedApp, size = 42.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedApp.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${hierarchy.size} conversations · ${hierarchy.sumOf { it.totalMessages }} messages",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { onOpenAppLogs(selectedApp) },
                    modifier = Modifier.testTag("view_full_app_logs_button")
                ) {
                    Text("Full Logs", color = colors.accent)
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent
                    )
                }
            }
        }

        if (hierarchy.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.AccountTree,
                title = "No ${selectedApp.displayName} logs yet",
                subtitle = "Captured conversations and senders for ${selectedApp.displayName} will be structured here automatically."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(hierarchy, key = { it.conversationId }) { node ->
                    val isExpanded = expandedConversationIds[node.conversationId] ?: true
                    HierarchyConversationCard(
                        app = selectedApp,
                        node = node,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedConversationIds[node.conversationId] = !isExpanded
                        },
                        onOpenConversation = { onOpenConversation(node.conversationId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HierarchyConversationCard(
    app: SupportedApp,
    node: HierarchyConversationNode,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenConversation: () -> Unit
) {
    val platformColors = platformColorsFor(app)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Level 2: Group or Conversation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(platformColors.container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forum,
                        contentDescription = null,
                        tint = platformColors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.conversationName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${node.senders.size} sender(s) · ${node.totalMessages} message(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Level 3: Sender
                    node.senders.forEach { senderNode ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = platformColors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = senderNode.senderName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = platformColors.accent
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${senderNode.messages.size} msg",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Level 4 & 5: Messages + Date and Time
                                senderNode.messages.take(5).forEachIndexed { idx, msg ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 6.dp),
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = msg.messageContent,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${DateTimeUtils.formatDate(msg.originalTimestamp)} · ${DateTimeUtils.formatTime(msg.originalTimestamp)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = onOpenConversation,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Open Conversation Thread")
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null
                        )
                    }
                }
            }
        }
    }
}
