package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "captured_messages",
    foreignKeys = [
        ForeignKey(
            entity = AppEntity::class,
            parentColumns = ["packageName"],
            childColumns = ["packageName"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["packageName"]),
        Index(value = ["conversationId"]),
        Index(value = ["senderName"]),
        Index(value = ["originalTimestamp"]),
        Index(value = ["dedupeHash"], unique = true)
    ]
)
data class CapturedMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val packageName: String,
    val applicationName: String,
    val senderId: Long? = null,
    val senderName: String,
    val matchedRuleName: String,
    val conversationId: Long,
    val conversationName: String,
    val messageContent: String,
    val originalTimestamp: Long,
    val captureTimestamp: Long,
    val notificationIdentifier: String? = null,
    val dedupeHash: String
)
