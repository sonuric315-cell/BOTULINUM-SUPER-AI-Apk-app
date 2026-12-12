package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.local.AiUsageMetricEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.FeedbackRecordEntity
import com.example.data.local.LocalDao
import com.example.data.local.LocalKnowledgeEntity
import com.example.data.local.LocalMemoryEntity
import com.example.data.local.OfflineQueueEntity
import com.example.data.model.AuditLogRecord
import com.example.data.model.ConversationRecord
import com.example.data.model.IntelligenceMode
import com.example.data.model.KnowledgeDoc
import com.example.data.model.KnowledgeSourceType
import com.example.data.model.MemoryRecord
import com.example.data.model.MemoryType
import com.example.data.model.OwnerProfile
import com.example.data.model.TaskPriority
import com.example.data.model.TaskRecord
import com.example.data.model.TaskStatus
import com.example.data.model.TriggerType
import com.example.data.model.WorkflowRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class BotulinumRepository(
    private val db: FirebaseFirestore,
    private val localDao: LocalDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, localDao: LocalDao) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Owner must be signed in with Google before accessing cloud storage.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeSubcollection(
        uid: String,
        collectionName: String
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOwnerProfile(uid: String): Flow<OwnerProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            userRoot(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            OwnerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(uid: String): Flow<List<MemoryRecord>> =
        observeSubcollection(uid, "memories")

    fun observeKnowledge(uid: String): Flow<List<KnowledgeDoc>> =
        observeSubcollection(uid, "knowledge")

    fun observeTasks(uid: String): Flow<List<TaskRecord>> =
        observeSubcollection(uid, "tasks")

    fun observeWorkflows(uid: String): Flow<List<WorkflowRecord>> =
        observeSubcollection(uid, "workflows")

    fun observeAuditLogs(uid: String): Flow<List<AuditLogRecord>> =
        observeSubcollection(uid, "auditLogs")

    fun observeConversations(uid: String): Flow<List<ConversationRecord>> =
        observeSubcollection(uid, "conversations")

    fun observeLocalMemories(uid: String): Flow<List<LocalMemoryEntity>> =
        localDao.observeMemories(uid)

    fun observeLocalKnowledge(uid: String): Flow<List<LocalKnowledgeEntity>> =
        localDao.observeKnowledge(uid)

    fun observeOfflineQueue(uid: String): Flow<List<OfflineQueueEntity>> =
        localDao.observeOfflineQueue(uid)

    fun observeFeedback(uid: String): Flow<List<FeedbackRecordEntity>> =
        localDao.observeFeedback(uid)

    fun observeChatMessages(uid: String, sessionId: String): Flow<List<ChatMessageEntity>> =
        localDao.observeChatSession(uid, sessionId)

    fun observeUsageMetrics(uid: String): Flow<List<AiUsageMetricEntity>> =
        localDao.observeUsageMetrics(uid)

    suspend fun ensureOwnerProfile(
        deviceId: String,
        mode: IntelligenceMode,
        languageName: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val user = auth.currentUser ?: error("Not authenticated")
            val uid = user.uid
            docPath = "users/$uid"
            val docRef = userRoot(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val profile = OwnerProfile(
                    userId = uid,
                    email = user.email.orEmpty(),
                    displayName = user.displayName ?: "Owner",
                    boundDeviceId = deviceId,
                    boundDeviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    intelligenceMode = mode.name,
                    preferredLanguage = languageName
                )
                docRef.set(profile.toCreateMap()).await()
                logAudit(
                    category = "AUTH",
                    action = "Owner profile & device bound",
                    actor = "Security Agent",
                    riskLevel = "LOW",
                    status = "LOGGED",
                    details = "Device ${profile.boundDeviceName} ($deviceId) registered."
                )
            } else {
                docRef.update(
                    mapOf(
                        "boundDeviceId" to deviceId,
                        "boundDeviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120),
                        "intelligenceMode" to mode.name,
                        "preferredLanguage" to languageName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cacheMemoriesLocally(uid: String, items: List<MemoryRecord>) {
        localDao.upsertMemories(
            items.map {
                LocalMemoryEntity(
                    id = it.id,
                    userId = uid,
                    title = it.title,
                    content = it.content,
                    memoryType = it.memoryType,
                    tagsCsv = it.tags.joinToString(","),
                    confidence = it.confidence,
                    version = it.version,
                    source = it.source,
                    updatedAtMillis = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    synced = true
                )
            }
        )
    }

    suspend fun cacheKnowledgeLocally(uid: String, items: List<KnowledgeDoc>) {
        localDao.upsertKnowledgeList(
            items.map {
                LocalKnowledgeEntity(
                    id = it.id,
                    userId = uid,
                    title = it.title,
                    content = it.content,
                    category = it.category,
                    sourceType = it.sourceType,
                    trustScore = it.trustScore,
                    entitiesCsv = it.entities.joinToString(","),
                    updatedAtMillis = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                    synced = true
                )
            }
        )
    }

    suspend fun addMemory(
        title: String,
        content: String,
        memoryType: MemoryType,
        tags: List<String>,
        confidence: Double,
        source: String,
        mode: IntelligenceMode
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeTitle = title.trim().take(160)
        val safeContent = content.trim().take(8000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty()) { "Title and content are required." }

        // Deduplication check against local cache
        val existing = localDao.getMemoriesSnapshot(uid).firstOrNull {
            it.title.equals(safeTitle, ignoreCase = true) && it.content.equals(safeContent, ignoreCase = true)
        }
        if (existing != null) {
            return Result.failure(IllegalStateException("Duplicate memory already exists (v${existing.version})."))
        }

        val docId = "mem_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val localEntity = LocalMemoryEntity(
            id = docId,
            userId = uid,
            title = safeTitle,
            content = safeContent,
            memoryType = memoryType.name,
            tagsCsv = tags.joinToString(","),
            confidence = confidence.coerceIn(0.0, 1.0),
            version = 1L,
            source = source.ifBlank { "owner" }.take(120),
            updatedAtMillis = System.currentTimeMillis(),
            synced = mode != IntelligenceMode.OFFLINE
        )

        if (mode == IntelligenceMode.OFFLINE) {
            localDao.upsertMemory(localEntity)
            val payload = JSONObject().apply {
                put("docId", docId)
                put("title", localEntity.title)
                put("content", localEntity.content)
                put("memoryType", localEntity.memoryType)
                put("tags", JSONArray(tags))
                put("confidence", localEntity.confidence)
                put("source", localEntity.source)
            }
            localDao.enqueueOfflineJob(
                OfflineQueueEntity(
                    userId = uid,
                    operationType = "ADD_MEMORY",
                    title = safeTitle,
                    payloadJson = payload.toString(),
                    status = "QUEUED"
                )
            )
            return Result.success("Saved locally & queued for cloud sync.")
        }

        val docPath = "users/$uid/memories/$docId"
        return try {
            val record = MemoryRecord(
                userId = uid,
                title = safeTitle,
                content = safeContent,
                memoryType = memoryType.name,
                tags = tags,
                confidence = confidence,
                version = 1L,
                source = source
            )
            userRoot(uid).collection("memories").document(docId).set(record.toCreateMap()).await()
            localDao.upsertMemory(localEntity.copy(synced = true))
            logAudit("MEMORY", "Memory stored: $safeTitle", "Memory Agent", "LOW", "LOGGED", "Type=${memoryType.name}")
            Result.success("Memory saved and synced to cloud.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            localDao.upsertMemory(localEntity.copy(synced = false))
            Result.failure(e)
        }
    }

    suspend fun updateMemory(memory: MemoryRecord, newTitle: String, newContent: String): Result<Unit> {
        var docPath = "users/unknown/memories/${memory.id}"
        return try {
            val uid = requireUserId()
            require(memory.id.isNotBlank()) { "Memory ID cannot be blank" }
            docPath = "users/$uid/memories/${memory.id}"
            val nextVersion = (memory.version + 1L).coerceAtMost(100000L)
            userRoot(uid).collection("memories").document(memory.id).update(
                mapOf(
                    "title" to newTitle.trim().take(160),
                    "content" to newContent.trim().take(8000),
                    "version" to nextVersion,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit("MEMORY", "Memory corrected (v$nextVersion)", "Memory Agent", "LOW", "LOGGED", newTitle.take(100))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/unknown/memories/$memoryId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/memories/$memoryId"
            userRoot(uid).collection("memories").document(memoryId).delete().await()
            localDao.deleteMemory(memoryId)
            logAudit("MEMORY", "Owner-approved memory deletion", "Memory Agent", "MEDIUM", "APPROVED", "Deleted $memoryId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addKnowledgeDoc(
        title: String,
        content: String,
        category: String,
        sourceType: KnowledgeSourceType,
        trustScore: Double,
        entities: List<String>,
        mode: IntelligenceMode
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeTitle = title.trim().take(200)
        val safeContent = content.trim().take(20000)
        require(safeTitle.isNotEmpty() && safeContent.isNotEmpty()) { "Title and content are required." }

        val docId = "know_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val localEntity = LocalKnowledgeEntity(
            id = docId,
            userId = uid,
            title = safeTitle,
            content = safeContent,
            category = category.ifBlank { "General" }.take(80),
            sourceType = sourceType.name,
            trustScore = trustScore.coerceIn(0.0, 1.0),
            entitiesCsv = entities.joinToString(","),
            updatedAtMillis = System.currentTimeMillis(),
            synced = mode != IntelligenceMode.OFFLINE
        )

        if (mode == IntelligenceMode.OFFLINE) {
            localDao.upsertKnowledge(localEntity)
            val payload = JSONObject().apply {
                put("docId", docId)
                put("title", localEntity.title)
                put("content", localEntity.content)
                put("category", localEntity.category)
                put("sourceType", localEntity.sourceType)
                put("trustScore", localEntity.trustScore)
                put("entities", JSONArray(entities))
            }
            localDao.enqueueOfflineJob(
                OfflineQueueEntity(
                    userId = uid,
                    operationType = "ADD_KNOWLEDGE",
                    title = safeTitle,
                    payloadJson = payload.toString(),
                    status = "QUEUED"
                )
            )
            return Result.success("Indexed locally in Room RAG & queued for cloud sync.")
        }

        val docPath = "users/$uid/knowledge/$docId"
        return try {
            val doc = KnowledgeDoc(
                userId = uid,
                title = safeTitle,
                content = safeContent,
                category = category,
                sourceType = sourceType.name,
                trustScore = trustScore,
                entities = entities
            )
            userRoot(uid).collection("knowledge").document(docId).set(doc.toCreateMap()).await()
            localDao.upsertKnowledge(localEntity.copy(synced = true))
            Result.success("Knowledge indexed locally and synced.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            localDao.upsertKnowledge(localEntity.copy(synced = false))
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledgeDoc(docId: String): Result<Unit> {
        var docPath = "users/unknown/knowledge/$docId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/knowledge/$docId"
            userRoot(uid).collection("knowledge").document(docId).delete().await()
            localDao.deleteKnowledge(docId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTask(
        title: String,
        description: String,
        priority: TaskPriority,
        assignedAgent: String,
        projectTag: String
    ): Result<Unit> {
        var docPath = "users/unknown/tasks"
        return try {
            val uid = requireUserId()
            val docId = "task_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            docPath = "users/$uid/tasks/$docId"
            val task = TaskRecord(
                userId = uid,
                title = title,
                description = description,
                status = TaskStatus.PENDING.name,
                priority = priority.name,
                assignedAgent = assignedAgent,
                projectTag = projectTag
            )
            userRoot(uid).collection("tasks").document(docId).set(task.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(task: TaskRecord, newStatus: TaskStatus): Result<Unit> {
        var docPath = "users/unknown/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "Task ID cannot be blank" }
            val current = TaskStatus.fromRaw(task.status)
            if (current.isTerminal) {
                return Result.failure(IllegalStateException("Task is already ${current.label} (locked)."))
            }
            docPath = "users/$uid/tasks/${task.id}"
            userRoot(uid).collection("tasks").document(task.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var docPath = "users/unknown/tasks/$taskId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/tasks/$taskId"
            userRoot(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addWorkflow(
        name: String,
        description: String,
        triggerType: TriggerType,
        stepsSummary: String,
        requiresApproval: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown/workflows"
        return try {
            val uid = requireUserId()
            val docId = "wf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            docPath = "users/$uid/workflows/$docId"
            val wf = WorkflowRecord(
                userId = uid,
                name = name,
                description = description,
                triggerType = triggerType.name,
                stepsSummary = stepsSummary,
                requiresApproval = requiresApproval,
                enabled = true
            )
            userRoot(uid).collection("workflows").document(docId).set(wf.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleWorkflow(workflow: WorkflowRecord): Result<Unit> {
        var docPath = "users/unknown/workflows/${workflow.id}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/workflows/${workflow.id}"
            userRoot(uid).collection("workflows").document(workflow.id).update(
                mapOf(
                    "enabled" to !workflow.enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveConversationSummary(
        title: String,
        projectTag: String,
        summary: String,
        messageCount: Long,
        mode: IntelligenceMode
    ): Result<Unit> {
        var docPath = "users/unknown/conversations"
        return try {
            val uid = requireUserId()
            val docId = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            docPath = "users/$uid/conversations/$docId"
            val record = ConversationRecord(
                userId = uid,
                title = title,
                projectTag = projectTag,
                summary = summary,
                messageCount = messageCount,
                lastMode = mode.name
            )
            userRoot(uid).collection("conversations").document(docId).set(record.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logAudit(
        category: String,
        action: String,
        actor: String,
        riskLevel: String,
        status: String,
        details: String
    ): Result<Unit> {
        var docPath = "users/unknown/auditLogs"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val docId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            docPath = "users/$uid/auditLogs/$docId"
            val record = AuditLogRecord(
                userId = uid,
                category = category,
                action = action,
                actor = actor,
                riskLevel = riskLevel,
                status = status,
                details = details
            )
            userRoot(uid).collection("auditLogs").document(docId).set(record.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncOfflineQueue(): Result<Int> {
        return try {
            val uid = requireUserId()
            val pending = localDao.getPendingQueue(uid)
            var syncedCount = 0
            for (job in pending) {
                val json = JSONObject(job.payloadJson)
                when (job.operationType) {
                    "ADD_MEMORY" -> {
                        val docId = json.getString("docId")
                        val tagsArr = json.optJSONArray("tags") ?: JSONArray()
                        val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }
                        val record = MemoryRecord(
                            userId = uid,
                            title = json.getString("title"),
                            content = json.getString("content"),
                            memoryType = json.getString("memoryType"),
                            tags = tags,
                            confidence = json.optDouble("confidence", 0.9),
                            version = 1L,
                            source = json.optString("source", "offline_sync")
                        )
                        userRoot(uid).collection("memories").document(docId).set(record.toCreateMap()).await()
                        localDao.updateQueueStatus(job.id, "SYNCED")
                        syncedCount++
                    }
                    "ADD_KNOWLEDGE" -> {
                        val docId = json.getString("docId")
                        val entArr = json.optJSONArray("entities") ?: JSONArray()
                        val entities = (0 until entArr.length()).map { entArr.getString(it) }
                        val doc = KnowledgeDoc(
                            userId = uid,
                            title = json.getString("title"),
                            content = json.getString("content"),
                            category = json.optString("category", "General"),
                            sourceType = json.optString("sourceType", KnowledgeSourceType.NOTE.name),
                            trustScore = json.optDouble("trustScore", 0.85),
                            entities = entities
                        )
                        userRoot(uid).collection("knowledge").document(docId).set(doc.toCreateMap()).await()
                        localDao.updateQueueStatus(job.id, "SYNCED")
                        syncedCount++
                    }
                }
            }
            if (syncedCount > 0) {
                logAudit("SYNC", "Synchronized $syncedCount offline items", "Sync Engine", "LOW", "LOGGED", "Offline queue cleared.")
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/sync")
            Result.failure(e)
        }
    }

    suspend fun recordFeedback(
        uid: String,
        promptText: String,
        responseSnippet: String,
        rating: String,
        correction: String
    ) {
        val hint = if (correction.isNotBlank()) {
            "When answering similar queries, honor owner correction: ${correction.take(180)}"
        } else if (rating == "INCORRECT") {
            "Avoid unverified claims on topic: ${promptText.take(80)}"
        } else {
            ""
        }
        localDao.insertFeedback(
            FeedbackRecordEntity(
                userId = uid,
                promptText = promptText.take(300),
                responseSnippet = responseSnippet.take(300),
                rating = rating,
                ownerCorrection = correction.take(500),
                activeRuleHint = hint
            )
        )
    }

    suspend fun insertChatTurn(
        uid: String,
        sessionId: String,
        role: String,
        agentName: String,
        modelUsed: String,
        modeUsed: String,
        text: String,
        confidenceNote: String = "",
        citationsCsv: String = ""
    ) {
        localDao.insertChatMessage(
            ChatMessageEntity(
                userId = uid,
                sessionId = sessionId,
                role = role,
                agentName = agentName,
                modelUsed = modelUsed,
                modeUsed = modeUsed,
                text = text,
                confidenceNote = confidenceNote,
                citationsCsv = citationsCsv
            )
        )
    }

    suspend fun clearLocalChatSession(uid: String, sessionId: String) {
        localDao.clearChatSession(uid, sessionId)
    }

    suspend fun searchLocalChats(uid: String, query: String): List<ChatMessageEntity> =
        localDao.searchChats(uid, query)

    suspend fun recordUsageMetric(
        uid: String,
        modelId: String,
        mode: String,
        latencyMs: Long,
        estimatedTokens: Long,
        usedFallback: Boolean,
        succeeded: Boolean
    ) {
        localDao.insertUsageMetric(
            AiUsageMetricEntity(
                userId = uid,
                modelId = modelId,
                mode = mode,
                latencyMs = latencyMs,
                estimatedTokens = estimatedTokens,
                usedFallback = usedFallback,
                succeeded = succeeded
            )
        )
    }

    suspend fun exportOwnerBackupJson(uid: String): String {
        val memories = localDao.getMemoriesSnapshot(uid)
        val knowledge = localDao.getKnowledgeSnapshot(uid)
        val feedback = localDao.getRecentCorrectionHints(uid)
        val root = JSONObject().apply {
            put("platform", "BOTULINUM SUPER AI")
            put("exportedAtMillis", System.currentTimeMillis())
            put("ownerUid", uid)
            put("memories", JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("title", m.title)
                        put("content", m.content)
                        put("memoryType", m.memoryType)
                        put("tags", m.tagsCsv)
                        put("confidence", m.confidence)
                        put("version", m.version)
                        put("source", m.source)
                    })
                }
            })
            put("knowledge", JSONArray().apply {
                knowledge.forEach { k ->
                    put(JSONObject().apply {
                        put("id", k.id)
                        put("title", k.title)
                        put("content", k.content)
                        put("category", k.category)
                        put("sourceType", k.sourceType)
                        put("trustScore", k.trustScore)
                        put("entities", k.entitiesCsv)
                    })
                }
            })
            put("learningFeedbackCount", feedback.size)
        }
        return root.toString(2)
    }

    suspend fun restoreOwnerBackupJson(uid: String, rawJson: String, mode: IntelligenceMode): Result<String> {
        return try {
            val root = JSONObject(rawJson)
            require(root.optString("platform") == "BOTULINUM SUPER AI") {
                "Invalid backup format: missing BOTULINUM SUPER AI header."
            }
            var restoredMem = 0
            var restoredKnow = 0
            var skippedUnsafe = 0

            val memArr = root.optJSONArray("memories") ?: JSONArray()
            for (i in 0 until memArr.length()) {
                val obj = memArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(160)
                val content = obj.optString("content").trim().take(8000)
                if (title.isEmpty() || content.isEmpty()) continue
                if (!com.example.security.SecurityGuard.validateRetrievedChunk(content)) {
                    skippedUnsafe++
                    continue
                }
                val id = obj.optString("id").ifBlank { "mem_rest_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
                val mType = MemoryType.fromRaw(obj.optString("memoryType"))
                val tagsCsv = obj.optString("tags")
                val confidence = obj.optDouble("confidence", 0.9).coerceIn(0.0, 1.0)
                val version = obj.optLong("version", 1L).coerceAtLeast(1L)
                val source = obj.optString("source", "backup_restore").take(120)

                localDao.upsertMemory(
                    LocalMemoryEntity(
                        id = id,
                        userId = uid,
                        title = title,
                        content = content,
                        memoryType = mType.name,
                        tagsCsv = tagsCsv,
                        confidence = confidence,
                        version = version,
                        source = source,
                        updatedAtMillis = System.currentTimeMillis(),
                        synced = mode != IntelligenceMode.OFFLINE
                    )
                )
                if (mode != IntelligenceMode.OFFLINE && auth.currentUser?.uid == uid) {
                    val record = MemoryRecord(
                        userId = uid,
                        title = title,
                        content = content,
                        memoryType = mType.name,
                        tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                        confidence = confidence,
                        version = version,
                        source = source
                    )
                    runCatching {
                        userRoot(uid).collection("memories").document(id).set(record.toCreateMap()).await()
                    }
                }
                restoredMem++
            }

            val knowArr = root.optJSONArray("knowledge") ?: JSONArray()
            for (i in 0 until knowArr.length()) {
                val obj = knowArr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim().take(200)
                val content = obj.optString("content").trim().take(20000)
                if (title.isEmpty() || content.isEmpty()) continue
                if (!com.example.security.SecurityGuard.validateRetrievedChunk(content)) {
                    skippedUnsafe++
                    continue
                }
                val id = obj.optString("id").ifBlank { "doc_rest_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
                val category = obj.optString("category", "Restored").take(80)
                val srcType = KnowledgeSourceType.fromRaw(obj.optString("sourceType"))
                val trust = obj.optDouble("trustScore", 0.85).coerceIn(0.0, 1.0)
                val entitiesCsv = obj.optString("entities")

                localDao.upsertKnowledge(
                    LocalKnowledgeEntity(
                        id = id,
                        userId = uid,
                        title = title,
                        content = content,
                        category = category,
                        sourceType = srcType.name,
                        trustScore = trust,
                        entitiesCsv = entitiesCsv,
                        updatedAtMillis = System.currentTimeMillis(),
                        synced = mode != IntelligenceMode.OFFLINE
                    )
                )
                if (mode != IntelligenceMode.OFFLINE && auth.currentUser?.uid == uid) {
                    val doc = KnowledgeDoc(
                        userId = uid,
                        title = title,
                        content = content,
                        category = category,
                        sourceType = srcType.name,
                        trustScore = trust,
                        entities = entitiesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(20)
                    )
                    runCatching {
                        userRoot(uid).collection("knowledge").document(id).set(doc.toCreateMap()).await()
                    }
                }
                restoredKnow++
            }

            logAudit(
                "MEMORY",
                "Restored owner backup",
                "Memory Agent",
                "HIGH",
                "APPROVED",
                "Memories=$restoredMem, Knowledge=$restoredKnow, Blocked=$skippedUnsafe"
            )
            Result.success("Restored $restoredMem memories & $restoredKnow knowledge docs (blocked $skippedUnsafe unsafe items).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
