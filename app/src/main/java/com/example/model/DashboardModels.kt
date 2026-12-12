package com.example.model

import com.example.data.local.entity.CapturedMessageEntity

data class DashboardSummary(
    val totalMessages: Int = 0,
    val whatsappMessages: Int = 0,
    val messengerMessages: Int = 0,
    val instagramMessages: Int = 0,
    val totalConversations: Int = 0,
    val todayMessages: Int = 0,
    val latestMessage: CapturedMessageEntity? = null
)

enum class CaptureStatus(val label: String) {
    CAPTURED("Captured"),
    DUPLICATE_SKIPPED("Duplicate Skipped"),
    IGNORED_NO_MATCH("No Sender Match")
}

data class LiveCaptureEvent(
    val id: String,
    val supportedApp: SupportedApp,
    val senderName: String,
    val conversationName: String,
    val messagePreview: String,
    val captureTimestamp: Long,
    val originalTimestamp: Long,
    val status: CaptureStatus,
    val matchedRule: String? = null
)

data class ConversationWithStats(
    val id: Long,
    val packageName: String,
    val conversationName: String,
    val lastMessageAt: Long,
    val messageCount: Int,
    val senderCount: Int,
    val lastMessagePreview: String?,
    val lastSenderName: String?
)
