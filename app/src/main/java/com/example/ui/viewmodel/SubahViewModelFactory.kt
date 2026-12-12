package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class SubahViewModelFactory(
    private val application: Application,
    private val conversationId: Long = 0L
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(application) as T
            modelClass.isAssignableFrom(ManageSendersViewModel::class.java) ->
                ManageSendersViewModel(application) as T
            modelClass.isAssignableFrom(LogsViewModel::class.java) ->
                LogsViewModel(application) as T
            modelClass.isAssignableFrom(ConversationDetailViewModel::class.java) ->
                ConversationDetailViewModel(application, conversationId) as T
            modelClass.isAssignableFrom(LiveCaptureViewModel::class.java) ->
                LiveCaptureViewModel(application) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(application) as T
            modelClass.isAssignableFrom(ExportViewModel::class.java) ->
                ExportViewModel(application) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
