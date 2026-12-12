package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_memories")
data class LocalMemoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val memoryType: String,
    val tagsCsv: String,
    val confidence: Double,
    val version: Long,
    val source: String,
    val updatedAtMillis: Long,
    val synced: Boolean
)

@Entity(tableName = "local_knowledge")
data class LocalKnowledgeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val category: String,
    val sourceType: String,
    val trustScore: Double,
    val entitiesCsv: String,
    val updatedAtMillis: Long,
    val synced: Boolean
)

@Entity(tableName = "offline_queue")
data class OfflineQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val operationType: String, // ADD_MEMORY, ADD_KNOWLEDGE, ADD_TASK, ADD_WORKFLOW
    val title: String,
    val payloadJson: String,
    val status: String, // QUEUED, SYNCED, FAILED
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "feedback_records")
data class FeedbackRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val promptText: String,
    val responseSnippet: String,
    val rating: String, // HELPFUL, INCORRECT, CORRECTION
    val ownerCorrection: String,
    val activeRuleHint: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val sessionId: String,
    val role: String, // USER, MODEL, SYSTEM
    val agentName: String,
    val modelUsed: String,
    val modeUsed: String,
    val text: String,
    val confidenceNote: String,
    val citationsCsv: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_usage_metrics")
data class AiUsageMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val modelId: String,
    val mode: String,
    val latencyMs: Long,
    val estimatedTokens: Long,
    val usedFallback: Boolean,
    val succeeded: Boolean,
    val createdAtMillis: Long = System.currentTimeMillis()
)
