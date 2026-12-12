package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AppDao
import com.example.data.local.dao.CapturedMessageDao
import com.example.data.local.dao.ConversationDao
import com.example.data.local.dao.SenderDao
import com.example.data.local.entity.AppEntity
import com.example.data.local.entity.CapturedMessageEntity
import com.example.data.local.entity.ConversationEntity
import com.example.data.local.entity.SenderEntity
import com.example.model.SupportedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        AppEntity::class,
        SenderEntity::class,
        ConversationEntity::class,
        CapturedMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SubahDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao
    abstract fun senderDao(): SenderDao
    abstract fun conversationDao(): ConversationDao
    abstract fun capturedMessageDao(): CapturedMessageDao

    companion object {
        @Volatile
        private var INSTANCE: SubahDatabase? = null

        fun getInstance(context: Context): SubahDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): SubahDatabase {
            return Room.databaseBuilder(
                context,
                SubahDatabase::class.java,
                "subah_catcher.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            INSTANCE?.let { seedSupportedApps(it.appDao()) }
                        }
                    }
                })
                .build()
        }

        suspend fun seedSupportedApps(appDao: AppDao) {
            appDao.insertApps(
                SupportedApp.entries.map { app ->
                    AppEntity(
                        packageName = app.packageName,
                        appName = app.displayName,
                        isSupported = true
                    )
                }
            )
        }
    }
}
