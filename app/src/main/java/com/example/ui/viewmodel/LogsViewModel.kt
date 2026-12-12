package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.data.local.entity.CapturedMessageEntity
import com.example.model.ConversationWithStats
import com.example.model.SupportedApp
import com.example.util.DateTimeUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LogsFilterState(
    val keyword: String = "",
    val appFilter: SupportedApp? = null,
    val senderFilter: String? = null,
    val groupFilter: String? = null,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null
) {
    val hasActiveFilters: Boolean
        get() = keyword.isNotBlank() ||
            appFilter != null ||
            senderFilter != null ||
            groupFilter != null ||
            startDateMillis != null ||
            endDateMillis != null
}

data class HierarchySenderNode(
    val senderName: String,
    val messages: List<CapturedMessageEntity>
)

data class HierarchyConversationNode(
    val conversationId: Long,
    val conversationName: String,
    val lastMessageAt: Long,
    val totalMessages: Int,
    val senders: List<HierarchySenderNode>
)

class LogsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository

    private val _filterState = MutableStateFlow(LogsFilterState())
    val filterState: StateFlow<LogsFilterState> = _filterState.asStateFlow()

    val allMessages: StateFlow<List<CapturedMessageEntity>> = repository.observeAllMessages()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredMessages: StateFlow<List<CapturedMessageEntity>> = combine(
        allMessages,
        _filterState
    ) { messages, filter ->
        applyFilters(messages, filter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val availableSenders: StateFlow<List<String>> = combine(
        allMessages,
        _filterState
    ) { messages, filter ->
        messages
            .filter { filter.appFilter == null || it.packageName == filter.appFilter.packageName }
            .map { it.senderName }
            .distinct()
            .sortedBy { it.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val availableGroups: StateFlow<List<String>> = combine(
        allMessages,
        _filterState
    ) { messages, filter ->
        messages
            .filter { filter.appFilter == null || it.packageName == filter.appFilter.packageName }
            .map { it.conversationName }
            .distinct()
            .sortedBy { it.lowercase() }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun observeConversationsForApp(supportedApp: SupportedApp): Flow<List<ConversationWithStats>> =
        repository.observeConversationsForApp(supportedApp)

    fun observeHierarchyForApp(supportedApp: SupportedApp): Flow<List<HierarchyConversationNode>> {
        return repository.observeMessagesForApp(supportedApp).map { messages ->
            messages
                .groupBy { it.conversationId to it.conversationName }
                .map { (convPair, convMessages) ->
                    val senderNodes = convMessages
                        .groupBy { it.senderName }
                        .map { (senderName, senderMessages) ->
                            HierarchySenderNode(
                                senderName = senderName,
                                messages = senderMessages.sortedByDescending { it.originalTimestamp }
                            )
                        }
                        .sortedByDescending { it.messages.firstOrNull()?.originalTimestamp ?: 0L }

                    HierarchyConversationNode(
                        conversationId = convPair.first,
                        conversationName = convPair.second,
                        lastMessageAt = convMessages.maxOfOrNull { it.originalTimestamp } ?: 0L,
                        totalMessages = convMessages.size,
                        senders = senderNodes
                    )
                }
                .sortedByDescending { it.lastMessageAt }
        }
    }

    fun observeMessagesForApp(supportedApp: SupportedApp): Flow<List<CapturedMessageEntity>> =
        repository.observeMessagesForApp(supportedApp)

    fun updateKeyword(keyword: String) {
        _filterState.update { it.copy(keyword = keyword) }
    }

    fun setAppFilter(appFilter: SupportedApp?) {
        _filterState.update { it.copy(appFilter = appFilter, groupFilter = null, senderFilter = null) }
    }

    fun setSenderFilter(sender: String?) {
        _filterState.update { it.copy(senderFilter = sender) }
    }

    fun setGroupFilter(group: String?) {
        _filterState.update { it.copy(groupFilter = group) }
    }

    fun setDateRange(startMillis: Long?, endMillis: Long?) {
        _filterState.update {
            it.copy(
                startDateMillis = startMillis?.let { s -> DateTimeUtils.startOfDayMillis(s) },
                endDateMillis = endMillis?.let { e -> DateTimeUtils.endOfDayMillis(e) }
            )
        }
    }

    fun clearFilters() {
        _filterState.value = LogsFilterState()
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessageById(id)
        }
    }

    private fun applyFilters(
        messages: List<CapturedMessageEntity>,
        filter: LogsFilterState
    ): List<CapturedMessageEntity> {
        val kw = filter.keyword.trim().lowercase()
        return messages.filter { msg ->
            val appMatches = filter.appFilter == null || msg.packageName == filter.appFilter.packageName
            val senderMatches = filter.senderFilter == null || msg.senderName.equals(filter.senderFilter, ignoreCase = true)
            val groupMatches = filter.groupFilter == null || msg.conversationName.equals(filter.groupFilter, ignoreCase = true)
            val startMatches = filter.startDateMillis == null || msg.originalTimestamp >= filter.startDateMillis
            val endMatches = filter.endDateMillis == null || msg.originalTimestamp <= filter.endDateMillis
            val keywordMatches = kw.isBlank() ||
                msg.messageContent.lowercase().contains(kw) ||
                msg.senderName.lowercase().contains(kw) ||
                msg.conversationName.lowercase().contains(kw) ||
                msg.applicationName.lowercase().contains(kw)

            appMatches && senderMatches && groupMatches && startMatches && endMatches && keywordMatches
        }
    }
}
