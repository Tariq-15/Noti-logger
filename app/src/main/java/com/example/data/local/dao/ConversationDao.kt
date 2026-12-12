package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ConversationEntity
import com.example.model.ConversationWithStats
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE packageName = :packageName ORDER BY lastMessageAt DESC")
    fun getConversationsForApp(packageName: String): Flow<List<ConversationEntity>>

    @Query(
        """
        SELECT 
            c.id AS id,
            c.packageName AS packageName,
            c.conversationName AS conversationName,
            c.lastMessageAt AS lastMessageAt,
            COUNT(m.id) AS messageCount,
            COUNT(DISTINCT m.senderName) AS senderCount,
            (SELECT cm.messageContent FROM captured_messages cm WHERE cm.conversationId = c.id ORDER BY cm.originalTimestamp DESC, cm.id DESC LIMIT 1) AS lastMessagePreview,
            (SELECT cm.senderName FROM captured_messages cm WHERE cm.conversationId = c.id ORDER BY cm.originalTimestamp DESC, cm.id DESC LIMIT 1) AS lastSenderName
        FROM conversations c
        LEFT JOIN captured_messages m ON m.conversationId = c.id
        WHERE c.packageName = :packageName
        GROUP BY c.id
        ORDER BY c.lastMessageAt DESC
        """
    )
    fun getConversationsWithStatsForApp(packageName: String): Flow<List<ConversationWithStats>>

    @Query("SELECT * FROM conversations ORDER BY lastMessageAt DESC")
    fun getAllConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    fun getConversationById(id: Long): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationByIdOnce(id: Long): ConversationEntity?

    @Query("SELECT * FROM conversations WHERE packageName = :packageName AND normalizedName = :normalizedName LIMIT 1")
    suspend fun findByPackageAndNormalizedName(packageName: String, normalizedName: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversation(conversation: ConversationEntity): Long

    @Query("UPDATE conversations SET lastMessageAt = :lastMessageAt WHERE id = :conversationId AND :lastMessageAt > lastMessageAt")
    suspend fun updateLastMessageAt(conversationId: Long, lastMessageAt: Long)

    @Query("SELECT COUNT(*) FROM conversations")
    fun getTotalConversationCount(): Flow<Int>

    @Query("DELETE FROM conversations WHERE packageName = :packageName")
    suspend fun deleteConversationsForApp(packageName: String)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()
}
