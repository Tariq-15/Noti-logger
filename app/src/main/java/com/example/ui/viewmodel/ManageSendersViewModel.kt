package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.data.local.entity.SenderEntity
import com.example.data.repository.SenderMutationResult
import com.example.model.MatchMode
import com.example.model.SupportedApp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ManageSendersViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository

    private val _selectedApp = MutableStateFlow(SupportedApp.WHATSAPP)
    val selectedApp: StateFlow<SupportedApp> = _selectedApp.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val defaultMatchMode: StateFlow<MatchMode> = app.preferences.defaultMatchMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MatchMode.FLEXIBLE
    )

    private val allSenders: StateFlow<List<SenderEntity>> = repository.observeAllSenders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val senderCountsByApp: StateFlow<Map<SupportedApp, Int>> = allSenders
        .map { senders ->
            SupportedApp.entries.associateWith { supportedApp ->
                senders.count { it.packageName == supportedApp.packageName }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SupportedApp.entries.associateWith { 0 }
        )

    val filteredSenders: StateFlow<List<SenderEntity>> = combine(
        allSenders,
        _selectedApp,
        _searchQuery
    ) { senders, appFilter, query ->
        val trimmed = query.trim().lowercase()
        senders.filter { sender ->
            sender.packageName == appFilter.packageName &&
                (trimmed.isBlank() || sender.senderName.lowercase().contains(trimmed))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    fun selectApp(supportedApp: SupportedApp) {
        _selectedApp.value = supportedApp
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun addSender(
        supportedApp: SupportedApp,
        rawName: String,
        exactMatch: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            when (repository.addSender(supportedApp, rawName, exactMatch)) {
                SenderMutationResult.Success -> {
                    _feedback.tryEmit("Added \"${rawName.trim()}\" to ${supportedApp.displayName}")
                    onSuccess()
                }
                SenderMutationResult.Duplicate -> {
                    _feedback.tryEmit("Sender already exists for ${supportedApp.displayName}")
                }
                SenderMutationResult.BlankName -> {
                    _feedback.tryEmit("Please enter a sender name or username")
                }
            }
        }
    }

    fun updateSender(
        sender: SenderEntity,
        newName: String,
        exactMatch: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            when (repository.updateSender(sender, newName, exactMatch)) {
                SenderMutationResult.Success -> {
                    _feedback.tryEmit("Updated sender rule")
                    onSuccess()
                }
                SenderMutationResult.Duplicate -> {
                    _feedback.tryEmit("Another sender with this name already exists")
                }
                SenderMutationResult.BlankName -> {
                    _feedback.tryEmit("Sender name cannot be empty")
                }
            }
        }
    }

    fun toggleEnabled(sender: SenderEntity) {
        viewModelScope.launch {
            repository.setSenderEnabled(sender.id, !sender.isEnabled)
        }
    }

    fun toggleExactMatch(sender: SenderEntity) {
        viewModelScope.launch {
            repository.setSenderExactMatch(sender.id, !sender.exactMatch)
        }
    }

    fun deleteSender(sender: SenderEntity) {
        viewModelScope.launch {
            repository.deleteSender(sender)
            _feedback.tryEmit("Removed \"${sender.senderName}\"")
        }
    }
}
