package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CapturedMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CapturedMessageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: CapturedMessageEntity): Long

    @Query("SELECT * FROM captured_messages ORDER BY originalTimestamp DESC, id DESC")
    fun getAllMessages(): Flow<List<CapturedMessageEntity>>

    @Query("SELECT * FROM captured_messages WHERE packageName = :packageName ORDER BY originalTimestamp DESC, id DESC")
    fun getMessagesForApp(packageName: String): Flow<List<CapturedMessageEntity>>

    @Query("SELECT * FROM captured_messages WHERE conversationId = :conversationId ORDER BY originalTimestamp DESC, id DESC")
    fun getMessagesForConversation(conversationId: Long): Flow<List<CapturedMessageEntity>>

    @Query("SELECT COUNT(*) FROM captured_messages")
    fun getTotalMessageCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM captured_messages WHERE packageName = :packageName")
    fun getMessageCountForApp(packageName: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM captured_messages WHERE originalTimestamp >= :startOfDayMillis")
    fun getTodayMessageCount(startOfDayMillis: Long): Flow<Int>

    @Query("SELECT * FROM captured_messages ORDER BY originalTimestamp DESC, id DESC LIMIT 1")
    fun getLatestMessage(): Flow<CapturedMessageEntity?>

    @Query("DELETE FROM captured_messages WHERE id = :id")
    suspend fun deleteMessageById(id: Long)

    @Query("DELETE FROM captured_messages WHERE packageName = :packageName")
    suspend fun deleteMessagesForApp(packageName: String)

    @Query("DELETE FROM captured_messages")
    suspend fun deleteAllMessages()

    @Query("SELECT * FROM captured_messages ORDER BY originalTimestamp DESC, id DESC")
    suspend fun getMessagesSnapshotAll(): List<CapturedMessageEntity>

    @Query("SELECT * FROM captured_messages WHERE packageName = :packageName ORDER BY originalTimestamp DESC, id DESC")
    suspend fun getMessagesSnapshotForApp(packageName: String): List<CapturedMessageEntity>

    @Query("SELECT * FROM captured_messages WHERE conversationId = :conversationId ORDER BY originalTimestamp DESC, id DESC")
    suspend fun getMessagesSnapshotForConversation(conversationId: Long): List<CapturedMessageEntity>

    @Query("SELECT * FROM captured_messages WHERE senderName = :senderName ORDER BY originalTimestamp DESC, id DESC")
    suspend fun getMessagesSnapshotForSender(senderName: String): List<CapturedMessageEntity>

    @Query("SELECT * FROM captured_messages WHERE packageName = :packageName AND senderName = :senderName ORDER BY originalTimestamp DESC, id DESC")
    suspend fun getMessagesSnapshotForAppAndSender(packageName: String, senderName: String): List<CapturedMessageEntity>
}
