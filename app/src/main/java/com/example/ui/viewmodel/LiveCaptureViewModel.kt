package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.model.CaptureStatus
import com.example.model.LiveCaptureEvent
import com.example.model.SupportedApp
import com.example.service.LiveCaptureBus
import com.example.service.NotificationPermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LiveCaptureViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository
    private val preferences = app.preferences

    private val _liveBuffer = MutableStateFlow<List<LiveCaptureEvent>>(emptyList())

    val listenerConnected: StateFlow<Boolean> = LiveCaptureBus.listenerConnected
    val lastHeartbeatTime: StateFlow<Long?> = LiveCaptureBus.lastHeartbeatTime

    val monitoringEnabled: StateFlow<Boolean> = preferences.monitoringEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    private val _hasNotificationAccess = MutableStateFlow(
        NotificationPermissionHelper.isNotificationServiceEnabled(application)
    )
    val hasNotificationAccess: StateFlow<Boolean> = _hasNotificationAccess.asStateFlow()

    val recentCapturedMessages = repository.observeAllMessages()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val liveFeed: StateFlow<List<LiveCaptureEvent>> = combine(
        _liveBuffer,
        recentCapturedMessages
    ) { live, dbMessages ->
        if (live.isNotEmpty()) {
            live
        } else {
            dbMessages.take(25).mapNotNull { entity ->
                val supportedApp = SupportedApp.fromPackageName(entity.packageName) ?: return@mapNotNull null
                LiveCaptureEvent(
                    id = "db-${entity.id}",
                    supportedApp = supportedApp,
                    senderName = entity.senderName,
                    conversationName = entity.conversationName,
                    messagePreview = entity.messageContent,
                    captureTimestamp = entity.captureTimestamp,
                    originalTimestamp = entity.originalTimestamp,
                    status = CaptureStatus.CAPTURED,
                    matchedRule = entity.matchedRuleName
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    init {
        viewModelScope.launch {
            LiveCaptureBus.events.collect { event ->
                _liveBuffer.value = (listOf(event) + _liveBuffer.value).take(50)
            }
        }
    }

    fun refreshPermissionStatus() {
        _hasNotificationAccess.value =
            NotificationPermissionHelper.isNotificationServiceEnabled(getApplication())
    }
}
