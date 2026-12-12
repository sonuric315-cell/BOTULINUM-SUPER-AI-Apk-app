package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalDao {
    @Query("SELECT * FROM local_memories WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeMemories(userId: String): Flow<List<LocalMemoryEntity>>

    @Query("SELECT * FROM local_memories WHERE userId = :userId")
    suspend fun getMemoriesSnapshot(userId: String): List<LocalMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(item: LocalMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(items: List<LocalMemoryEntity>)

    @Query("DELETE FROM local_memories WHERE id = :id")
    suspend fun deleteMemory(id: String)

    @Query("SELECT * FROM local_knowledge WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeKnowledge(userId: String): Flow<List<LocalKnowledgeEntity>>

    @Query("SELECT * FROM local_knowledge WHERE userId = :userId")
    suspend fun getKnowledgeSnapshot(userId: String): List<LocalKnowledgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledge(item: LocalKnowledgeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKnowledgeList(items: List<LocalKnowledgeEntity>)

    @Query("DELETE FROM local_knowledge WHERE id = :id")
    suspend fun deleteKnowledge(id: String)

    @Query("SELECT * FROM offline_queue WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeOfflineQueue(userId: String): Flow<List<OfflineQueueEntity>>

    @Query("SELECT * FROM offline_queue WHERE userId = :userId AND status = 'QUEUED' ORDER BY createdAtMillis ASC")
    suspend fun getPendingQueue(userId: String): List<OfflineQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOfflineJob(job: OfflineQueueEntity)

    @Query("UPDATE offline_queue SET status = :status WHERE id = :id")
    suspend fun updateQueueStatus(id: Long, status: String)

    @Query("SELECT * FROM feedback_records WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT 50")
    fun observeFeedback(userId: String): Flow<List<FeedbackRecordEntity>>

    @Query("SELECT * FROM feedback_records WHERE userId = :userId AND rating != 'HELPFUL' ORDER BY createdAtMillis DESC LIMIT 8")
    suspend fun getRecentCorrectionHints(userId: String): List<FeedbackRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(item: FeedbackRecordEntity)

    @Query("SELECT * FROM chat_messages WHERE userId = :userId AND sessionId = :sessionId ORDER BY createdAtMillis ASC")
    fun observeChatSession(userId: String, sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE userId = :userId AND (text LIKE '%' || :query || '%' OR agentName LIKE '%' || :query || '%') ORDER BY createdAtMillis DESC LIMIT 40")
    suspend fun searchChats(userId: String, query: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE userId = :userId AND sessionId = :sessionId")
    suspend fun clearChatSession(userId: String, sessionId: String)

    @Query("SELECT * FROM ai_usage_metrics WHERE userId = :userId ORDER BY createdAtMillis DESC LIMIT 100")
    fun observeUsageMetrics(userId: String): Flow<List<AiUsageMetricEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsageMetric(metric: AiUsageMetricEntity)
}
