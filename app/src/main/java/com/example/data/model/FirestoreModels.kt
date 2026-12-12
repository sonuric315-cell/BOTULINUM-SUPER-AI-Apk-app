package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class OwnerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val boundDeviceId: String = "",
    val boundDeviceName: String = "",
    val intelligenceMode: String = IntelligenceMode.HYBRID.name,
    val preferredLanguage: String = LanguageMode.ENGLISH.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "email" to email.take(200),
        "displayName" to displayName.ifBlank { "Owner" }.take(100),
        "boundDeviceId" to boundDeviceId.take(128),
        "boundDeviceName" to boundDeviceName.ifBlank { "Android Device" }.take(120),
        "intelligenceMode" to intelligenceMode,
        "preferredLanguage" to preferredLanguage,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MemoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val memoryType: String = MemoryType.LONG_TERM.name,
    val tags: List<String> = emptyList(),
    val confidence: Double = 0.9,
    val version: Long = 1L,
    val source: String = "owner",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim().take(160),
        "content" to content.trim().take(8000),
        "memoryType" to MemoryType.fromRaw(memoryType).name,
        "tags" to tags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(10),
        "confidence" to confidence.coerceIn(0.0, 1.0),
        "version" to version.coerceIn(1L, 100000L),
        "source" to source.ifBlank { "owner" }.take(120),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class KnowledgeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "General",
    val sourceType: String = KnowledgeSourceType.NOTE.name,
    val trustScore: Double = 0.85,
    val entities: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim().take(200),
        "content" to content.trim().take(20000),
        "category" to category.ifBlank { "General" }.take(80),
        "sourceType" to KnowledgeSourceType.fromRaw(sourceType).name,
        "trustScore" to trustScore.coerceIn(0.0, 1.0),
        "entities" to entities.map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(20),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TaskRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val status: String = TaskStatus.PENDING.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val assignedAgent: String = AgentRole.COORDINATOR.displayName,
    val projectTag: String = "Core",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim().take(200),
        "description" to description.trim().take(4000),
        "status" to TaskStatus.fromRaw(status).name,
        "priority" to TaskPriority.fromRaw(priority).name,
        "assignedAgent" to assignedAgent.ifBlank { AgentRole.COORDINATOR.displayName }.take(80),
        "projectTag" to projectTag.take(100),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class WorkflowRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val triggerType: String = TriggerType.MANUAL.name,
    val stepsSummary: String = "",
    val requiresApproval: Boolean = true,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name.trim().take(160),
        "description" to description.trim().take(2000),
        "triggerType" to TriggerType.fromRaw(triggerType).name,
        "stepsSummary" to stepsSummary.ifBlank { "Coordinator -> Verify" }.take(4000),
        "requiresApproval" to requiresApproval,
        "enabled" to enabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "SYSTEM",
    val action: String = "",
    val actor: String = "System",
    val riskLevel: String = "LOW",
    val status: String = "LOGGED",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "category" to category.take(32),
        "action" to action.trim().ifBlank { "Event" }.take(200),
        "actor" to actor.trim().ifBlank { "System" }.take(100),
        "riskLevel" to riskLevel.take(16),
        "status" to status.take(24),
        "details" to details.trim().take(2000),
        "createdAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ConversationRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val projectTag: String = "General",
    val summary: String = "",
    val messageCount: Long = 0L,
    val lastMode: String = IntelligenceMode.HYBRID.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.trim().ifBlank { "Session" }.take(200),
        "projectTag" to projectTag.take(100),
        "summary" to summary.trim().take(4000),
        "messageCount" to messageCount.coerceIn(0L, 100000L),
        "lastMode" to lastMode,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
