package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalMemoryEntity::class,
        LocalKnowledgeEntity::class,
        OfflineQueueEntity::class,
        FeedbackRecordEntity::class,
        ChatMessageEntity::class,
        AiUsageMetricEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BotulinumDatabase : RoomDatabase() {
    abstract fun localDao(): LocalDao

    companion object {
        @Volatile
        private var INSTANCE: BotulinumDatabase? = null

        fun getInstance(context: Context): BotulinumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BotulinumDatabase::class.java,
                    "botulinum_super_ai.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
