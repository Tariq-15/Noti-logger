package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.model.DashboardSummary
import com.example.service.LiveCaptureBus
import com.example.service.NotificationPermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository
    private val preferences = app.preferences

    val summary: StateFlow<DashboardSummary> = repository.observeDashboardSummary()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardSummary()
        )

    val enabledSenderCount: StateFlow<Int> = repository.observeAllSenders()
        .map { list -> list.count { it.isEnabled } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val totalSenderCount: StateFlow<Int> = repository.observeAllSenders()
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val monitoringEnabled: StateFlow<Boolean> = preferences.monitoringEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val listenerConnected: StateFlow<Boolean> = LiveCaptureBus.listenerConnected

    private val _hasNotificationAccess = MutableStateFlow(
        NotificationPermissionHelper.isNotificationServiceEnabled(application)
    )
    val hasNotificationAccess: StateFlow<Boolean> = _hasNotificationAccess.asStateFlow()

    fun refreshPermissionStatus() {
        _hasNotificationAccess.value =
            NotificationPermissionHelper.isNotificationServiceEnabled(getApplication())
    }
}
