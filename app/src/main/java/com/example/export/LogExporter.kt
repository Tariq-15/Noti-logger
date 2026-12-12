package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.entity.CapturedMessageEntity
import com.example.model.ExportFormat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LogExporter {

    private val dateFormatter: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    private val timeFormatter: SimpleDateFormat
        get() = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())

    fun formatContent(messages: List<CapturedMessageEntity>, format: ExportFormat): String {
        return when (format) {
            ExportFormat.CSV -> formatAsCsv(messages)
            ExportFormat.TXT -> formatAsTxt(messages)
        }
    }

    fun formatAsCsv(messages: List<CapturedMessageEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("ID,Application,Group/Conversation,Sender,Message,Date,Time,OriginalTimestamp,CaptureTimestamp")
        for (msg in messages) {
            val dateStr = dateFormatter.format(Date(msg.originalTimestamp))
            val timeStr = timeFormatter.format(Date(msg.originalTimestamp))
            sb.append(msg.id).append(',')
                .append(csvEscape(msg.applicationName)).append(',')
                .append(csvEscape(msg.conversationName)).append(',')
                .append(csvEscape(msg.senderName)).append(',')
                .append(csvEscape(msg.messageContent)).append(',')
                .append(csvEscape(dateStr)).append(',')
                .append(csvEscape(timeStr)).append(',')
                .append(msg.originalTimestamp).append(',')
                .append(msg.captureTimestamp)
                .appendLine()
        }
        return sb.toString()
    }

    fun formatAsTxt(messages: List<CapturedMessageEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("SUBAH CATCHER — CAPTURED MESSAGE LOGS")
        sb.appendLine("Generated: ${dateFormatter.format(Date())} ${timeFormatter.format(Date())}")
        sb.appendLine("Total Records: ${messages.size}")
        sb.appendLine("=".repeat(60))
        sb.appendLine()

        if (messages.isEmpty()) {
            sb.appendLine("No captured messages match the selected export scope.")
            return sb.toString()
        }

        for ((index, msg) in messages.withIndex()) {
            val dateStr = dateFormatter.format(Date(msg.originalTimestamp))
            val timeStr = timeFormatter.format(Date(msg.originalTimestamp))
            sb.appendLine("[#${index + 1}] ${msg.applicationName}")
            sb.appendLine("Conversation : ${msg.conversationName}")
            sb.appendLine("Sender       : ${msg.senderName}")
            sb.appendLine("Date & Time  : $dateStr at $timeStr")
            sb.appendLine("Message      : ${msg.messageContent}")
            sb.appendLine("-".repeat(60))
        }
        return sb.toString()
    }

    fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Unable to open output destination.")
    }

    fun createShareIntent(
        context: Context,
        fileName: String,
        content: String,
        format: ExportFormat
    ): Result<Intent> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Subah Catcher Export - $fileName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildDefaultFileName(scopeLabel: String, format: ExportFormat): String {
        val safeScope = scopeLabel.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "logs" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "subah_catcher_${safeScope}_$stamp.${format.extension}"
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\r\n", "\n").replace("\r", "\n")
        return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
