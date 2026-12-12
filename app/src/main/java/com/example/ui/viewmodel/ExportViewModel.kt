package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SubahCatcherApp
import com.example.export.LogExporter
import com.example.model.ExportFormat
import com.example.model.SupportedApp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

sealed class ExportScope(val label: String) {
    data object AllLogs : ExportScope("All Applications")
    data class AppOnly(val app: SupportedApp) : ExportScope(app.displayName)
    data class GroupOnly(val conversationId: Long, val groupName: String) : ExportScope(groupName)
    data class SenderOnly(val senderName: String, val app: SupportedApp? = null) :
        ExportScope(if (app != null) "${app.shortName}_$senderName" else senderName)
}

data class PendingExportPayload(
    val fileName: String,
    val content: String,
    val format: ExportFormat,
    val recordCount: Int
)

class ExportViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SubahCatcherApp
    private val repository = app.repository

    private val _exportMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val exportMessages: SharedFlow<String> = _exportMessages.asSharedFlow()

    fun prepareExport(
        scope: ExportScope,
        format: ExportFormat,
        onReady: (PendingExportPayload) -> Unit
    ) {
        viewModelScope.launch {
            val records = when (scope) {
                ExportScope.AllLogs -> repository.getExportMessages()
                is ExportScope.AppOnly -> repository.getExportMessages(app = scope.app)
                is ExportScope.GroupOnly -> repository.getExportMessages(conversationId = scope.conversationId)
                is ExportScope.SenderOnly -> repository.getExportMessages(app = scope.app, senderName = scope.senderName)
            }
            if (records.isEmpty()) {
                _exportMessages.tryEmit("No captured messages found for ${scope.label}")
                return@launch
            }
            val content = LogExporter.formatContent(records, format)
            val fileName = LogExporter.buildDefaultFileName(scope.label, format)
            onReady(
                PendingExportPayload(
                    fileName = fileName,
                    content = content,
                    format = format,
                    recordCount = records.size
                )
            )
        }
    }

    fun writeExportToUri(uri: Uri, payload: PendingExportPayload) {
        viewModelScope.launch {
            LogExporter.writeToUri(getApplication(), uri, payload.content)
                .onSuccess {
                    _exportMessages.tryEmit("Exported ${payload.recordCount} messages to ${payload.fileName}")
                }
                .onFailure { err ->
                    _exportMessages.tryEmit("Export failed: ${err.message ?: "Unknown error"}")
                }
        }
    }

    fun buildShareIntent(payload: PendingExportPayload, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            LogExporter.createShareIntent(
                context = getApplication(),
                fileName = payload.fileName,
                content = payload.content,
                format = payload.format
            ).onSuccess { intent ->
                onIntentReady(intent)
            }.onFailure { err ->
                _exportMessages.tryEmit("Unable to share export: ${err.message ?: "Unknown error"}")
            }
        }
    }
}
