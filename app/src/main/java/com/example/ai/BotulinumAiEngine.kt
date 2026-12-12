package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.LocalDao
import com.example.data.model.AgentRole
import com.example.data.model.AiModelOption
import com.example.data.model.LanguageMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "BotulinumAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class OrchestrationSubtask(
    val agent: String,
    val objective: String,
    val riskLevel: String
)

data class OrchestrationPlan(
    val intent: String,
    val confidence: Double,
    val subtasks: List<OrchestrationSubtask>,
    val synthesis: String
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

sealed interface StreamChunkEvent {
    data class Delta(val accumulatedText: String, val modelId: String, val usedFallback: Boolean) : StreamChunkEvent
    data class Complete(val fullText: String, val modelId: String, val usedFallback: Boolean, val latencyMs: Long) : StreamChunkEvent
}

class BotulinumAiEngine(private val localDao: LocalDao) {

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt?.let { content { text(it) } }
    )

    private val fallbackModel by lazy {
        createModel(AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, ThinkingLevel.MINIMAL)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_NANO_BANANA_2_1.modelId,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun resolvePrimaryModel(modelId: String, systemPrompt: String?): GenerativeModel {
        return when (modelId) {
            AiModelOption.GEMINI_3_5_FLASH_LITE.modelId ->
                createModel(AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, ThinkingLevel.MINIMAL, systemPrompt)
            AiModelOption.GEMINI_3_8_FLASH.modelId ->
                createModel(AiModelOption.GEMINI_3_8_FLASH.modelId, ThinkingLevel.LOW, systemPrompt)
            AiModelOption.GEMINI_4_ARGON.modelId ->
                createModel(AiModelOption.GEMINI_4_ARGON.modelId, ThinkingLevel.MEDIUM, systemPrompt)
            else ->
                createModel(AiModelOption.GEMINI_4_HYDROGEN.modelId, ThinkingLevel.LOW, systemPrompt)
        }
    }

    private fun resolvePairedFallback(systemPrompt: String?): GenerativeModel =
        createModel(AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, ThinkingLevel.MINIMAL, systemPrompt)

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, Boolean) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to Flash-Lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    suspend fun buildAdaptiveSystemPrompt(
        uid: String,
        agent: AgentRole,
        languageMode: LanguageMode,
        ragCitations: List<RagCitation>,
        maxContextChars: Int
    ): String {
        val feedbackHints = localDao.getRecentCorrectionHints(uid)
            .mapNotNull { it.activeRuleHint.takeIf { h -> h.isNotBlank() } }
            .distinct()
            .take(5)

        val sb = StringBuilder()
        sb.appendLine(agent.systemPromptPrefix)
        sb.appendLine("Security Boundaries: Allowed permissions = ${agent.allowedPermissions.joinToString(", ")}. Never claim memory updates are model-weight training. Never fabricate citations.")
        when (languageMode) {
            LanguageMode.BENGALI -> sb.appendLine("Respond in natural, clear Bengali (বাংলা) unless code requires English identifiers.")
            LanguageMode.MULTILINGUAL -> sb.appendLine("Automatically detect the owner's language (English, Bengali, or other) and reply in the same language.")
            LanguageMode.ENGLISH -> sb.appendLine("Respond clearly in English unless asked to translate.")
        }

        if (feedbackHints.isNotEmpty()) {
            sb.appendLine("\nOwner Feedback & Prompt Refinements (Context-level learning, not weight training):")
            feedbackHints.forEach { sb.appendLine("- $it") }
        }

        if (ragCitations.isNotEmpty()) {
            sb.appendLine("\nVerified Owner Knowledge & Memory Context (cite by title when used):")
            var budget = maxContextChars
            ragCitations.forEach { c ->
                val line = "[${c.title} | ${c.sourceType}]: ${c.snippet}"
                if (budget - line.length > 0) {
                    sb.appendLine(line)
                    budget -= line.length
                }
            }
        }
        return sb.toString()
    }

    fun streamChatTurn(
        history: List<Content>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        modelId: String,
        systemPrompt: String
    ): Flow<StreamChunkEvent> = flow {
        val started = System.currentTimeMillis()
        val primary = resolvePrimaryModel(modelId, systemPrompt)
        val fallback = resolvePairedFallback(systemPrompt)

        val fullResult = runWithFallback(primary, fallback) { model, usedFallback ->
            val activeModelId = if (usedFallback) AiModelOption.GEMINI_3_5_FLASH_LITE.modelId else modelId
            val buffer = StringBuilder()
            if (imageBitmap != null) {
                val multiPrompt = content {
                    image(imageBitmap)
                    text(userPrompt)
                }
                model.generateContentStream(multiPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString(), activeModelId, usedFallback))
                    }
                }
            } else {
                val chat = model.startChat(history = history)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString(), activeModelId, usedFallback))
                    }
                }
            }
            Triple(buffer.toString(), activeModelId, usedFallback)
        }

        val elapsed = System.currentTimeMillis() - started
        emit(
            StreamChunkEvent.Complete(
                fullText = fullResult.first,
                modelId = fullResult.second,
                usedFallback = fullResult.third,
                latencyMs = elapsed
            )
        )
    }

    suspend fun runCoordinatorPlan(goal: String, modelId: String): OrchestrationPlan {
        val planSchema = Schema.obj(
            properties = mapOf(
                "intent" to Schema.string(description = "Detected primary owner intent"),
                "confidence" to Schema.double(description = "Confidence estimate 0.0 to 1.0"),
                "subtasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "agent" to Schema.string(description = "Assigned specialized agent name"),
                            "objective" to Schema.string(description = "Concrete step objective"),
                            "riskLevel" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"))
                        )
                    ),
                    description = "2 to 4 decomposed subtasks"
                ),
                "synthesis" to Schema.string(description = "Verification and execution plan summary")
            )
        )

        fun buildConfig(level: ThinkingLevel) = generationConfig {
            responseMimeType = "application/json"
            responseSchema = planSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }

        val primaryModelName = if (modelId == AiModelOption.GEMINI_4_ARGON.modelId) {
            AiModelOption.GEMINI_4_ARGON.modelId
        } else {
            AiModelOption.GEMINI_4_HYDROGEN.modelId
        }

        val primary = Firebase.ai.generativeModel(
            modelName = primaryModelName,
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = AiModelOption.GEMINI_3_5_FLASH_LITE.modelId,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )

        val jsonStr = runWithFallback(primary, fallback) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(
                "Decompose this owner goal into multi-agent subtasks using Research Agent, Reasoning Agent, Coding Agent, Memory Agent, Security Agent, Planning Agent, or Testing Agent: $goal"
            ).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }

        val obj = JSONObject(jsonStr)
        val arr = obj.getJSONArray("subtasks")
        val subtasks = (0 until arr.length()).map { i ->
            val item = arr.getJSONObject(i)
            OrchestrationSubtask(
                agent = item.getString("agent"),
                objective = item.getString("objective"),
                riskLevel = item.optString("riskLevel", "LOW")
            )
        }
        return OrchestrationPlan(
            intent = obj.getString("intent"),
            confidence = obj.optDouble("confidence", 0.85).coerceIn(0.0, 1.0),
            subtasks = subtasks,
            synthesis = obj.getString("synthesis")
        )
    }

    suspend fun generateCodingOutput(
        taskType: String,
        language: String,
        inputCodeOrSpec: String,
        modelId: String
    ): String {
        val system = AgentRole.CODING.systemPromptPrefix
        val primary = resolvePrimaryModel(modelId, system)
        val fallback = resolvePairedFallback(system)
        val prompt = "Task: $taskType\nTarget Language/Stack: $language\n\nInput / Specification:\n$inputCodeOrSpec"
        return runWithFallback(primary, fallback) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
    }

    suspend fun generateQuizQuestion(topic: String): QuizQuestion {
        val quizSchema = Schema.obj(
            properties = mapOf(
                "question" to Schema.string(description = "Clear practice question"),
                "options" to Schema.array(items = Schema.string(), description = "Exactly 4 answer options"),
                "correctIndex" to Schema.integer(description = "Zero-based index 0..3"),
                "explanation" to Schema.string(description = "Why the answer is correct")
            )
        )
        fun cfg(level: ThinkingLevel) = generationConfig {
            responseMimeType = "application/json"
            responseSchema = quizSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
        val primary = Firebase.ai.generativeModel(AiModelOption.GEMINI_4_HYDROGEN.modelId, cfg(ThinkingLevel.LOW))
        val fallback = Firebase.ai.generativeModel(AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, cfg(ThinkingLevel.MINIMAL))
        val jsonStr = runWithFallback(primary, fallback) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream("Generate one challenging multiple-choice study question about: $topic").collect {
                buf.append(it.text.orEmpty())
            }
            buf.toString()
        }
        val obj = JSONObject(jsonStr)
        val optsArr = obj.getJSONArray("options")
        val opts = (0 until optsArr.length()).map { optsArr.getString(it) }
        return QuizQuestion(
            question = obj.getString("question"),
            options = opts,
            correctIndex = obj.getInt("correctIndex").coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
            explanation = obj.getString("explanation")
        )
    }

    enum class ProductivityArtifactKind(val label: String, val instructionsPrompt: String) {
        DOCUMENT_REPORT("PDF Report / Letter", "Draft a well-structured, clean plain-text/markdown executive report or formal letter ready for PDF export."),
        SLIDE_DECK("Presentation Slides", "Create a structured slide deck outline with numbered Slide Titles, concise bullet points, chart/visual suggestions, and Speaker Notes."),
        EMAIL_DRAFT("Email Draft / Reply", "Draft a clear, professional email including Subject line, greeting, concise body, and clear call-to-action."),
        FORM_SURVEY("Form & Survey", "Generate a structured questionnaire/survey with sections, question types (Short Text, Multiple Choice, Scale 1-5), and validation rules.")
    }

    suspend fun generateProductivityArtifact(
        kind: ProductivityArtifactKind,
        title: String,
        brief: String,
        modelId: String
    ): String {
        val system = "${AgentRole.COORDINATOR.systemPromptPrefix}\nMode: ${kind.label}. ${kind.instructionsPrompt}"
        val primary = resolvePrimaryModel(modelId, system)
        val fallback = resolvePairedFallback(system)
        val prompt = "Title/Subject: $title\n\nOwner Brief & Requirements:\n$brief"
        return runWithFallback(primary, fallback) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
    }

    suspend fun generateLearningPlan(
        topic: String,
        level: String,
        modelId: String
    ): String {
        val system = "You are a Personal AI Tutor. Create structured, practical study & spaced-revision plans with milestones, core concepts, and practice exercises."
        val primary = resolvePrimaryModel(modelId, system)
        val fallback = resolvePairedFallback(system)
        val prompt = "Create a personalized learning & revision plan for '$topic' at level '$level'."
        return runWithFallback(primary, fallback) { model, _ ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
    }

    suspend fun generateImageWithNanoBanana(prompt: String, inputBitmap: Bitmap? = null): Bitmap? {
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (inputBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(prompt)
                    }
                )
            } else {
                imageModel.generateContent(prompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<com.google.firebase.ai.type.ImagePart>()
                ?.firstOrNull()?.image
        }
    }
}
