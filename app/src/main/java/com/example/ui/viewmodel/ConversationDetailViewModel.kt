package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.data.local.entity.CapturedMessageEntity
import com.example.data.local.entity.ConversationEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConversationDetailViewModel(
    application: Application,
    private val conversationId: Long
) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSender = MutableStateFlow<String?>(null)
    val selectedSender: StateFlow<String?> = _selectedSender.asStateFlow()

    private val _sortNewestFirst = MutableStateFlow(true)
    val sortNewestFirst: StateFlow<Boolean> = _sortNewestFirst.asStateFlow()

    val conversation: StateFlow<ConversationEntity?> = repository.observeConversation(conversationId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val rawMessages: StateFlow<List<CapturedMessageEntity>> =
        repository.observeMessagesForConversation(conversationId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val sendersInConversation: StateFlow<List<String>> = combine(rawMessages, _searchQuery) { msgs, _ ->
        msgs.map { it.senderName }.distinct().sortedBy { it.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val messages: StateFlow<List<CapturedMessageEntity>> = combine(
        rawMessages,
        _searchQuery,
        _selectedSender,
        _sortNewestFirst
    ) { msgs, query, sender, newestFirst ->
        val q = query.trim().lowercase()
        val filtered = msgs.filter { msg ->
            val senderOk = sender == null || msg.senderName.equals(sender, ignoreCase = true)
            val queryOk = q.isBlank() ||
                msg.messageContent.lowercase().contains(q) ||
                msg.senderName.lowercase().contains(q)
            senderOk && queryOk
        }
        if (newestFirst) {
            filtered.sortedByDescending { it.originalTimestamp }
        } else {
            filtered.sortedBy { it.originalTimestamp }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSender(sender: String?) {
        _selectedSender.value = sender
    }

    fun toggleSortOrder() {
        _sortNewestFirst.value = !_sortNewestFirst.value
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessageById(id)
        }
    }
}
