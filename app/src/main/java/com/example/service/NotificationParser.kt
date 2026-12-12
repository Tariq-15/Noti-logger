package com.example.service

import android.app.Notification
import android.app.Person
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import com.example.model.SupportedApp

data class ParsedNotificationMessage(
    val supportedApp: SupportedApp,
    val senderName: String,
    val conversationName: String,
    val messageContent: String,
    val originalTimestamp: Long,
    val notificationIdentifier: String?
)

object NotificationParser {

    private val GROUP_COUNT_REGEX = Regex("""^(.*)\s+\(\d+\s+messages?\):\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val COLON_PREFIX_REGEX = Regex("""^([^:]{1,60}):\s+(.+)$""")
    private val AT_GROUP_REGEX = Regex("""^(.+?)\s+@\s+(.+)$""")

    fun parse(sbn: StatusBarNotification): List<ParsedNotificationMessage> {
        val supportedApp = SupportedApp.fromPackageName(sbn.packageName) ?: return emptyList()
        val notification = sbn.notification ?: return emptyList()
        return parseNotification(
            supportedApp = supportedApp,
            notification = notification,
            postTime = sbn.postTime,
            notificationKey = sbn.key
        )
    }

    fun parseNotification(
        supportedApp: SupportedApp,
        notification: Notification,
        postTime: Long,
        notificationKey: String? = null
    ): List<ParsedNotificationMessage> {
        val extras = notification.extras ?: Bundle.EMPTY

        // Skip ongoing silent status notifications unless they carry actual messages
        val isSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val messagingStyleItems = extractMessagingStyleMessages(supportedApp, extras, postTime, notificationKey)
        if (messagingStyleItems.isNotEmpty()) {
            return messagingStyleItems
        }

        if (isSummary) {
            return emptyList()
        }

        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBigTitle = extras.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.trim().orEmpty()
        val rawConvTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val rawBigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val isGroupExtra = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)

        val effectiveTitle = rawTitle.ifBlank { rawBigTitle }
        val effectiveBody = rawBigText.ifBlank { rawText }

        if (effectiveTitle.isBlank() && effectiveBody.isBlank() && rawConvTitle.isBlank()) {
            return emptyList()
        }

        // Ignore generic Android/App summary lines like "5 new messages from 2 chats"
        if (isGenericSummaryText(effectiveBody) && rawConvTitle.isBlank() && effectiveTitle == supportedApp.displayName) {
            return emptyList()
        }

        val (senderName, conversationName, messageContent) = when (supportedApp) {
            SupportedApp.WHATSAPP -> parseWhatsAppFallback(
                title = effectiveTitle,
                convTitle = rawConvTitle,
                subText = rawSubText,
                body = effectiveBody,
                isGroup = isGroupExtra
            )
            SupportedApp.MESSENGER -> parseMessengerFallback(
                title = effectiveTitle,
                convTitle = rawConvTitle,
                subText = rawSubText,
                body = effectiveBody,
                isGroup = isGroupExtra
            )
            SupportedApp.INSTAGRAM -> parseInstagramFallback(
                title = effectiveTitle,
                convTitle = rawConvTitle,
                subText = rawSubText,
                body = effectiveBody,
                isGroup = isGroupExtra
            )
        }

        val timestamp = if (notification.`when` > 0L) notification.`when` else postTime
        return listOf(
            ParsedNotificationMessage(
                supportedApp = supportedApp,
                senderName = senderName.ifBlank { "Unknown Sender" },
                conversationName = conversationName.ifBlank { "Unknown Conversation" },
                messageContent = messageContent.ifBlank { "[Message content hidden or preview unavailable]" },
                originalTimestamp = timestamp,
                notificationIdentifier = notificationKey
            )
        )
    }

    private fun extractMessagingStyleMessages(
        supportedApp: SupportedApp,
        extras: Bundle,
        fallbackPostTime: Long,
        notificationKey: String?
    ): List<ParsedNotificationMessage> {
        @Suppress("DEPRECATION")
        val rawMessages: Array<Parcelable>? = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (rawMessages.isNullOrEmpty()) return emptyList()

        val convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim().orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)

        val result = mutableListOf<ParsedNotificationMessage>()
        for (item in rawMessages) {
            val bundle = item as? Bundle ?: continue
            val text = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
            val time = bundle.getLong("time", fallbackPostTime).takeIf { it > 0L } ?: fallbackPostTime

            var sender: String? = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val person = bundle.getParcelable<Person>("sender_person")
                sender = person?.name?.toString()?.trim()
            }
            if (sender.isNullOrBlank()) {
                sender = bundle.getCharSequence("sender")?.toString()?.trim()
            }
            if (sender.isNullOrBlank()) {
                sender = title.ifBlank { "Unknown Sender" }
            }

            val resolvedConversation = resolveConversationName(
                supportedApp = supportedApp,
                explicitConvTitle = convTitle,
                fallbackTitle = title,
                senderName = sender,
                isGroup = isGroup
            )

            result.add(
                ParsedNotificationMessage(
                    supportedApp = supportedApp,
                    senderName = sender,
                    conversationName = resolvedConversation,
                    messageContent = text.ifBlank { "[Media or hidden message preview]" },
                    originalTimestamp = time,
                    notificationIdentifier = notificationKey
                )
            )
        }
        return result
    }

    private fun parseWhatsAppFallback(
        title: String,
        convTitle: String,
        subText: String,
        body: String,
        isGroup: Boolean
    ): Triple<String, String, String> {
        // Pattern 1: "Gold Trading Group (3 messages): Subah Saraf"
        GROUP_COUNT_REGEX.matchEntire(title)?.let { match ->
            val group = match.groupValues[1].trim()
            val sender = match.groupValues[2].trim()
            return Triple(sender, group, body)
        }

        // Pattern 2: "Subah Saraf @ Gold Trading Group"
        AT_GROUP_REGEX.matchEntire(title)?.let { match ->
            val sender = match.groupValues[1].trim()
            val group = match.groupValues[2].trim()
            return Triple(sender, group, body)
        }

        // Pattern 3: "Gold Trading Group: Subah Saraf"
        if (convTitle.isBlank()) {
            COLON_PREFIX_REGEX.matchEntire(title)?.let { match ->
                val group = match.groupValues[1].trim()
                val sender = match.groupValues[2].trim()
                return Triple(sender, group, body)
            }
        }

        // Pattern 4: Explicit conversation title + sender in title or body prefix
        if (convTitle.isNotBlank() && !convTitle.equals(title, ignoreCase = true)) {
            val sender = title.ifBlank { extractLeadingSender(body) ?: "Unknown Sender" }
            val cleanedBody = if (title.isBlank()) stripLeadingSender(body, sender) else body
            return Triple(sender, convTitle, cleanedBody)
        }

        // Pattern 5: Group flag or convTitle == title, check body for "Sender: message"
        if (isGroup || convTitle.isNotBlank()) {
            val bodySender = extractLeadingSender(body)
            if (bodySender != null) {
                val group = convTitle.ifBlank { title.ifBlank { "Unknown Conversation" } }
                return Triple(bodySender, group, stripLeadingSender(body, bodySender))
            }
        }

        // Direct 1-on-1 message
        val sender = title.ifBlank { subText.ifBlank { "Unknown Sender" } }
        val conversation = resolveConversationName(
            supportedApp = SupportedApp.WHATSAPP,
            explicitConvTitle = convTitle,
            fallbackTitle = title,
            senderName = sender,
            isGroup = isGroup
        )
        return Triple(sender, conversation, body)
    }

    private fun parseMessengerFallback(
        title: String,
        convTitle: String,
        subText: String,
        body: String,
        isGroup: Boolean
    ): Triple<String, String, String> {
        COLON_PREFIX_REGEX.matchEntire(title)?.let { match ->
            val group = match.groupValues[1].trim()
            val sender = match.groupValues[2].trim()
            return Triple(sender, group, body)
        }

        if (convTitle.isNotBlank() && !convTitle.equals(title, ignoreCase = true)) {
            return Triple(title.ifBlank { "Unknown Sender" }, convTitle, body)
        }

        if (isGroup || convTitle.isNotBlank()) {
            val bodySender = extractLeadingSender(body)
            if (bodySender != null) {
                val group = convTitle.ifBlank { title.ifBlank { "Unknown Conversation" } }
                return Triple(bodySender, group, stripLeadingSender(body, bodySender))
            }
        }

        val sender = title.ifBlank { subText.ifBlank { "Unknown Sender" } }
        val conversation = resolveConversationName(
            supportedApp = SupportedApp.MESSENGER,
            explicitConvTitle = convTitle,
            fallbackTitle = title,
            senderName = sender,
            isGroup = isGroup
        )
        return Triple(sender, conversation, body)
    }

    private fun parseInstagramFallback(
        title: String,
        convTitle: String,
        subText: String,
        body: String,
        isGroup: Boolean
    ): Triple<String, String, String> {
        // Instagram group style: "Group Name: @username" or body "@username: message"
        COLON_PREFIX_REGEX.matchEntire(title)?.let { match ->
            val group = match.groupValues[1].trim()
            val sender = match.groupValues[2].trim()
            return Triple(sender, group, body)
        }

        if (convTitle.isNotBlank() && !convTitle.equals(title, ignoreCase = true)) {
            return Triple(title.ifBlank { "Unknown Sender" }, convTitle, body)
        }

        // Body prefix like "@business_account: New inquiry" or "business_account sent you a message"
        val bodySender = extractLeadingSender(body)
        if (isGroup && bodySender != null) {
            val group = convTitle.ifBlank { title.ifBlank { "Unknown Conversation" } }
            return Triple(bodySender, group, stripLeadingSender(body, bodySender))
        }

        // If title is "Instagram" or blank, try extracting handle from body
        val sender = if (title.isNotBlank() && !title.equals("Instagram", ignoreCase = true)) {
            title
        } else {
            bodySender ?: subText.ifBlank { "Unknown Sender" }
        }

        val cleanBody = if (title.equals("Instagram", ignoreCase = true) && bodySender != null) {
            stripLeadingSender(body, bodySender)
        } else {
            body
        }

        val conversation = resolveConversationName(
            supportedApp = SupportedApp.INSTAGRAM,
            explicitConvTitle = convTitle,
            fallbackTitle = if (title.equals("Instagram", ignoreCase = true)) "" else title,
            senderName = sender,
            isGroup = isGroup
        )
        return Triple(sender, conversation, cleanBody)
    }

    private fun resolveConversationName(
        supportedApp: SupportedApp,
        explicitConvTitle: String,
        fallbackTitle: String,
        senderName: String,
        isGroup: Boolean
    ): String {
        if (explicitConvTitle.isNotBlank()) return explicitConvTitle
        if (isGroup) {
            return fallbackTitle.ifBlank { "Unknown Conversation" }
        }
        return when {
            senderName.isNotBlank() && senderName != "Unknown Sender" -> {
                if (supportedApp == SupportedApp.INSTAGRAM) {
                    "Direct · $senderName"
                } else {
                    "Direct · $senderName"
                }
            }
            fallbackTitle.isNotBlank() -> fallbackTitle
            else -> "Unknown Conversation"
        }
    }

    private fun extractLeadingSender(body: String): String? {
        val match = COLON_PREFIX_REGEX.matchEntire(body) ?: return null
        val candidate = match.groupValues[1].trim()
        // Avoid treating URLs or timestamps like "10:30 AM" as sender names
        if (candidate.equals("http", ignoreCase = true) ||
            candidate.equals("https", ignoreCase = true) ||
            candidate.all { it.isDigit() }
        ) {
            return null
        }
        return candidate
    }

    private fun stripLeadingSender(body: String, sender: String): String {
        val prefix = "$sender:"
        return if (body.startsWith(prefix, ignoreCase = true)) {
            body.substring(prefix.length).trim()
        } else {
            body
        }
    }

    private fun isGenericSummaryText(text: String): Boolean {
        val lower = text.lowercase()
        return lower.matches(Regex("""^\d+\s+new\s+messages?(\s+from\s+\d+\s+chats?)?$""")) ||
            lower == "checking for new messages" ||
            lower == "whatsapp web is currently active"
    }
}
