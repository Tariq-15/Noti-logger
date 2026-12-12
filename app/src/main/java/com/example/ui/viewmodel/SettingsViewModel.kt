package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.model.MatchMode
import com.example.model.SupportedApp
import com.example.model.ThemeMode
import com.example.service.LiveCaptureBus
import com.example.service.NotificationPermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository
    private val preferences = app.preferences

    val monitoringEnabled: StateFlow<Boolean> = preferences.monitoringEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.SYSTEM
    )

    val defaultMatchMode: StateFlow<MatchMode> = preferences.defaultMatchMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MatchMode.FLEXIBLE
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

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setMonitoringEnabled(enabled)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setDefaultMatchMode(mode: MatchMode) {
        viewModelScope.launch {
            preferences.setDefaultMatchMode(mode)
        }
    }

    fun clearAllLogs(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearAllLogs()
            onComplete()
        }
    }

    fun clearLogsForApp(supportedApp: SupportedApp, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearLogsForApp(supportedApp)
            onComplete()
        }
    }
}
