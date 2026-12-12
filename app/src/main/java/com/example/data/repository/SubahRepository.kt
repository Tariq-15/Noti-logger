package com.example.data.repository

import com.example.data.local.SubahDatabase
import com.example.data.local.entity.CapturedMessageEntity
import com.example.data.local.entity.ConversationEntity
import com.example.data.local.entity.SenderEntity
import com.example.model.CaptureStatus
import com.example.model.ConversationWithStats
import com.example.model.DashboardSummary
import com.example.model.LiveCaptureEvent
import com.example.model.SupportedApp
import com.example.service.LiveCaptureBus
import com.example.service.ParsedNotificationMessage
import com.example.service.SenderMatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import java.util.Calendar
import java.util.UUID

sealed class SenderMutationResult {
    data object Success : SenderMutationResult()
    data object Duplicate : SenderMutationResult()
    data object BlankName : SenderMutationResult()
}

data class IngestionResult(
    val capturedCount: Int,
    val duplicateCount: Int,
    val unmatchedCount: Int
)

class SubahRepository(private val database: SubahDatabase) {

    private val appDao = database.appDao()
    private val senderDao = database.senderDao()
    private val conversationDao = database.conversationDao()
    private val messageDao = database.capturedMessageDao()
    private val ingestionMutex = Mutex()

    suspend fun ensureSupportedAppsSeeded() {
        SubahDatabase.seedSupportedApps(appDao)
    }

    fun observeDashboardSummary(): Flow<DashboardSummary> {
        val startOfDayMillis = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return combine(
            messageDao.getTotalMessageCount(),
            messageDao.getMessageCountForApp(SupportedApp.WHATSAPP.packageName),
            messageDao.getMessageCountForApp(SupportedApp.MESSENGER.packageName),
            messageDao.getMessageCountForApp(SupportedApp.INSTAGRAM.packageName),
            conversationDao.getTotalConversationCount(),
            messageDao.getTodayMessageCount(startOfDayMillis),
            messageDao.getLatestMessage()
        ) { values ->
            DashboardSummary(
                totalMessages = values[0] as Int,
                whatsappMessages = values[1] as Int,
                messengerMessages = values[2] as Int,
                instagramMessages = values[3] as Int,
                totalConversations = values[4] as Int,
                todayMessages = values[5] as Int,
                latestMessage = values[6] as CapturedMessageEntity?
            )
        }
    }

    // Senders
    fun observeAllSenders(): Flow<List<SenderEntity>> = senderDao.getAllSenders()

    fun observeSendersForApp(app: SupportedApp): Flow<List<SenderEntity>> =
        senderDao.getSendersForApp(app.packageName)

    suspend fun addSender(
        app: SupportedApp,
        rawName: String,
        exactMatch: Boolean,
        isEnabled: Boolean = true
    ): SenderMutationResult {
        val trimmed = rawName.trim()
        if (trimmed.isBlank()) return SenderMutationResult.BlankName

        ensureSupportedAppsSeeded()
        val normalized = SenderMatcher.stripAtPrefix(trimmed)
        val existing = senderDao.findByPackageAndNormalizedName(app.packageName, normalized)
        if (existing != null) return SenderMutationResult.Duplicate

        val now = System.currentTimeMillis()
        val id = senderDao.insertSender(
            SenderEntity(
                packageName = app.packageName,
                senderName = trimmed,
                normalizedName = normalized,
                isEnabled = isEnabled,
                exactMatch = exactMatch,
                createdAt = now,
                updatedAt = now
            )
        )
        return if (id > 0L) SenderMutationResult.Success else SenderMutationResult.Duplicate
    }

    suspend fun updateSender(
        sender: SenderEntity,
        newName: String,
        exactMatch: Boolean
    ): SenderMutationResult {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return SenderMutationResult.BlankName
        val normalized = SenderMatcher.stripAtPrefix(trimmed)
        val existing = senderDao.findByPackageAndNormalizedName(sender.packageName, normalized)
        if (existing != null && existing.id != sender.id) {
            return SenderMutationResult.Duplicate
        }
        senderDao.updateSender(
            sender.copy(
                senderName = trimmed,
                normalizedName = normalized,
                exactMatch = exactMatch,
                updatedAt = System.currentTimeMillis()
            )
        )
        return SenderMutationResult.Success
    }

    suspend fun setSenderEnabled(id: Long, enabled: Boolean) {
        senderDao.setSenderEnabled(id, enabled, System.currentTimeMillis())
    }

    suspend fun setSenderExactMatch(id: Long, exactMatch: Boolean) {
        senderDao.setSenderExactMatch(id, exactMatch, System.currentTimeMillis())
    }

    suspend fun deleteSender(sender: SenderEntity) {
        senderDao.deleteSender(sender)
    }

    // Conversations
    fun observeConversationsForApp(app: SupportedApp): Flow<List<ConversationWithStats>> =
        conversationDao.getConversationsWithStatsForApp(app.packageName)

    fun observeAllConversations(): Flow<List<ConversationEntity>> =
        conversationDao.getAllConversations()

    fun observeConversation(conversationId: Long): Flow<ConversationEntity?> =
        conversationDao.getConversationById(conversationId)

    // Messages
    fun observeAllMessages(): Flow<List<CapturedMessageEntity>> = messageDao.getAllMessages()

    fun observeMessagesForApp(app: SupportedApp): Flow<List<CapturedMessageEntity>> =
        messageDao.getMessagesForApp(app.packageName)

    fun observeMessagesForConversation(conversationId: Long): Flow<List<CapturedMessageEntity>> =
        messageDao.getMessagesForConversation(conversationId)

    suspend fun deleteMessageById(id: Long) {
        messageDao.deleteMessageById(id)
    }

    suspend fun clearAllLogs() {
        messageDao.deleteAllMessages()
        conversationDao.deleteAllConversations()
    }

    suspend fun clearLogsForApp(app: SupportedApp) {
        messageDao.deleteMessagesForApp(app.packageName)
        conversationDao.deleteConversationsForApp(app.packageName)
    }

    // Export Snapshots
    suspend fun getExportMessages(
        app: SupportedApp? = null,
        conversationId: Long? = null,
        senderName: String? = null
    ): List<CapturedMessageEntity> {
        return when {
            conversationId != null -> messageDao.getMessagesSnapshotForConversation(conversationId)
            app != null && !senderName.isNullOrBlank() ->
                messageDao.getMessagesSnapshotForAppAndSender(app.packageName, senderName)
            app != null -> messageDao.getMessagesSnapshotForApp(app.packageName)
            !senderName.isNullOrBlank() -> messageDao.getMessagesSnapshotForSender(senderName)
            else -> messageDao.getMessagesSnapshotAll()
        }
    }

    suspend fun getConversationByIdOnce(conversationId: Long): ConversationEntity? =
        conversationDao.getConversationByIdOnce(conversationId)

    /**
     * Thread-safe ingestion pipeline for parsed notifications.
     * Matches each parsed message against configured enabled senders for that specific app,
     * creates or resolves the conversation strictly scoped to that app, and saves with deduplication.
     */
    suspend fun ingestNotificationItems(
        items: List<ParsedNotificationMessage>,
        emitLiveEvents: Boolean = true
    ): IngestionResult = ingestionMutex.withLock {
        if (items.isEmpty()) return@withLock IngestionResult(0, 0, 0)
        ensureSupportedAppsSeeded()

        var captured = 0
        var duplicates = 0
        var unmatched = 0

        // Cache per-app enabled senders within this batch
        val sendersByPkg = mutableMapOf<String, List<SenderEntity>>()

        for (item in items) {
            val pkg = item.supportedApp.packageName
            val enabledSenders = sendersByPkg.getOrPut(pkg) {
                senderDao.getEnabledSendersForApp(pkg)
            }

            val matchedRule = SenderMatcher.findBestMatch(item.senderName, enabledSenders)
            if (matchedRule == null) {
                unmatched++
                continue
            }

            val convName = item.conversationName.ifBlank { "Unknown Conversation" }
            val convNormalized = SenderMatcher.normalizeName(convName)
            var conversation = conversationDao.findByPackageAndNormalizedName(pkg, convNormalized)
            if (conversation == null) {
                val insertedConvId = conversationDao.insertConversation(
                    ConversationEntity(
                        packageName = pkg,
                        conversationName = convName,
                        normalizedName = convNormalized,
                        lastMessageAt = item.originalTimestamp,
                        createdAt = System.currentTimeMillis()
                    )
                )
                conversation = if (insertedConvId > 0L) {
                    conversationDao.getConversationByIdOnce(insertedConvId)
                } else {
                    conversationDao.findByPackageAndNormalizedName(pkg, convNormalized)
                }
            }

            val resolvedConversation = conversation ?: continue
            val captureTime = System.currentTimeMillis()
            val dedupeHash = buildDedupeHash(
                packageName = pkg,
                conversationNormalized = convNormalized,
                senderNormalized = SenderMatcher.stripAtPrefix(item.senderName),
                messageContent = item.messageContent.trim(),
                originalTimestamp = item.originalTimestamp
            )

            val insertedMessageId = messageDao.insertMessage(
                CapturedMessageEntity(
                    packageName = pkg,
                    applicationName = item.supportedApp.displayName,
                    senderId = matchedRule.id,
                    senderName = item.senderName.trim(),
                    matchedRuleName = matchedRule.senderName,
                    conversationId = resolvedConversation.id,
                    conversationName = resolvedConversation.conversationName,
                    messageContent = item.messageContent.trim(),
                    originalTimestamp = item.originalTimestamp,
                    captureTimestamp = captureTime,
                    notificationIdentifier = item.notificationIdentifier,
                    dedupeHash = dedupeHash
                )
            )

            if (insertedMessageId > 0L) {
                captured++
                conversationDao.updateLastMessageAt(resolvedConversation.id, item.originalTimestamp)
                if (emitLiveEvents) {
                    LiveCaptureBus.emitEvent(
                        LiveCaptureEvent(
                            id = UUID.randomUUID().toString(),
                            supportedApp = item.supportedApp,
                            senderName = item.senderName.trim(),
                            conversationName = resolvedConversation.conversationName,
                            messagePreview = item.messageContent.trim(),
                            captureTimestamp = captureTime,
                            originalTimestamp = item.originalTimestamp,
                            status = CaptureStatus.CAPTURED,
                            matchedRule = matchedRule.senderName
                        )
                    )
                }
            } else {
                duplicates++
                if (emitLiveEvents) {
                    LiveCaptureBus.emitEvent(
                        LiveCaptureEvent(
                            id = UUID.randomUUID().toString(),
                            supportedApp = item.supportedApp,
                            senderName = item.senderName.trim(),
                            conversationName = resolvedConversation.conversationName,
                            messagePreview = item.messageContent.trim(),
                            captureTimestamp = captureTime,
                            originalTimestamp = item.originalTimestamp,
                            status = CaptureStatus.DUPLICATE_SKIPPED,
                            matchedRule = matchedRule.senderName
                        )
                    )
                }
            }
        }

        IngestionResult(capturedCount = captured, duplicateCount = duplicates, unmatchedCount = unmatched)
    }

    private fun buildDedupeHash(
        packageName: String,
        conversationNormalized: String,
        senderNormalized: String,
        messageContent: String,
        originalTimestamp: Long
    ): String {
        val raw = "$packageName|$conversationNormalized|$senderNormalized|$messageContent|$originalTimestamp"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
