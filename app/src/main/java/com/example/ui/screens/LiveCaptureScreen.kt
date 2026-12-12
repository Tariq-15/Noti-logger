package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CaptureStatus
import com.example.model.LiveCaptureEvent
import com.example.service.NotificationPermissionHelper
import com.example.ui.components.AppBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PermissionRequiredBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.platformColorsFor
import com.example.ui.viewmodel.LiveCaptureViewModel
import com.example.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveCaptureScreen(
    viewModel: LiveCaptureViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val liveFeed by viewModel.liveFeed.collectAsStateWithLifecycle()
    val listenerConnected by viewModel.listenerConnected.collectAsStateWithLifecycle()
    val monitoringEnabled by viewModel.monitoringEnabled.collectAsStateWithLifecycle()
    val hasAccess by viewModel.hasNotificationAccess.collectAsStateWithLifecycle()
    val lastHeartbeat by viewModel.lastHeartbeatTime.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Live Capture",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Real-time notification capture stream",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("live_capture_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!hasAccess) {
                item {
                    PermissionRequiredBanner(
                        onGrantClick = {
                            context.startActivity(
                                NotificationPermissionHelper.createNotificationListenerSettingsIntent()
                            )
                        }
                    )
                }
            }

            item {
                LiveStatusCard(
                    hasAccess = hasAccess,
                    monitoringEnabled = monitoringEnabled,
                    listenerConnected = listenerConnected,
                    lastHeartbeat = lastHeartbeat
                )
            }

            if (liveFeed.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Filled.Sensors,
                        title = "Waiting for matching notifications",
                        subtitle = "Incoming notifications from WhatsApp, Facebook Messenger, or Instagram matching your configured senders will appear here immediately."
                    )
                }
            } else {
                items(liveFeed, key = { it.id }) { event ->
                    LiveCaptureEventCard(event = event)
                }
            }
        }
    }
}

@Composable
private fun LiveStatusCard(
    hasAccess: Boolean,
    monitoringEnabled: Boolean,
    listenerConnected: Boolean,
    lastHeartbeat: Long?
) {
    val active = hasAccess && monitoringEnabled
    val statusIcon = if (active) Icons.Filled.RadioButtonChecked else Icons.Filled.PauseCircle
    val statusColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !hasAccess -> "Permission Not Granted"
                        !monitoringEnabled -> "Monitoring Paused in Settings"
                        listenerConnected -> "Listener Bound & Monitoring Live"
                        else -> "Access Granted · Awaiting System Bind"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Listening: WhatsApp, Messenger, Instagram")
                        if (lastHeartbeat != null) {
                            append(" · Last pulse ${DateTimeUtils.formatTime(lastHeartbeat)}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LiveCaptureEventCard(event: LiveCaptureEvent) {
    val appColors = platformColorsFor(event.supportedApp)
    val statusContainer = when (event.status) {
        CaptureStatus.CAPTURED -> MaterialTheme.colorScheme.primaryContainer
        CaptureStatus.DUPLICATE_SKIPPED -> MaterialTheme.colorScheme.surfaceVariant
        CaptureStatus.IGNORED_NO_MATCH -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val statusContent = when (event.status) {
        CaptureStatus.CAPTURED -> MaterialTheme.colorScheme.onPrimaryContainer
        CaptureStatus.DUPLICATE_SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
        CaptureStatus.IGNORED_NO_MATCH -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppBadge(app = event.supportedApp)
                Surface(
                    color = statusContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = statusContent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = event.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusContent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = event.senderName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = appColors.accent
                )
                Text(
                    text = "in ${event.conversationName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = event.messagePreview,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Captured: ${DateTimeUtils.formatDateTime(event.captureTimestamp)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!event.matchedRule.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Rule: ${event.matchedRule}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
