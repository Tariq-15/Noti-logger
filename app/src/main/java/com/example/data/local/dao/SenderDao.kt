package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SenderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SenderDao {
    @Query("SELECT * FROM configured_senders ORDER BY packageName ASC, senderName COLLATE NOCASE ASC")
    fun getAllSenders(): Flow<List<SenderEntity>>

    @Query("SELECT * FROM configured_senders WHERE packageName = :packageName ORDER BY senderName COLLATE NOCASE ASC")
    fun getSendersForApp(packageName: String): Flow<List<SenderEntity>>

    @Query("SELECT * FROM configured_senders WHERE packageName = :packageName AND isEnabled = 1")
    suspend fun getEnabledSendersForApp(packageName: String): List<SenderEntity>

    @Query("SELECT * FROM configured_senders WHERE packageName = :packageName AND normalizedName = :normalizedName LIMIT 1")
    suspend fun findByPackageAndNormalizedName(packageName: String, normalizedName: String): SenderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSender(sender: SenderEntity): Long

    @Update
    suspend fun updateSender(sender: SenderEntity)

    @Delete
    suspend fun deleteSender(sender: SenderEntity)

    @Query("DELETE FROM configured_senders WHERE id = :id")
    suspend fun deleteSenderById(id: Long)

    @Query("UPDATE configured_senders SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSenderEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE configured_senders SET exactMatch = :exactMatch, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSenderExactMatch(id: Long, exactMatch: Boolean, updatedAt: Long)
}
