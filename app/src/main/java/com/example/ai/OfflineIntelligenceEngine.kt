package com.example.ai

import com.example.data.local.LocalDao
import com.example.domain.SandboxEvaluator
import com.example.security.SecurityGuard
import kotlin.math.sqrt

data class RagCitation(
    val sourceId: String,
    val title: String,
    val sourceType: String,
    val snippet: String,
    val score: Double
)

class OfflineIntelligenceEngine(private val localDao: LocalDao) {

    suspend fun retrieveHybridContext(
        uid: String,
        query: String,
        topK: Int = 5
    ): List<RagCitation> {
        val memories = localDao.getMemoriesSnapshot(uid)
        val knowledge = localDao.getKnowledgeSnapshot(uid)
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return emptyList()

        val candidates = mutableListOf<RagCitation>()

        memories.forEach { mem ->
            if (SecurityGuard.validateRetrievedChunk(mem.content)) {
                val score = scoreText(query, queryTokens, "${mem.title} ${mem.content} ${mem.tagsCsv}")
                if (score > 0.05) {
                    candidates.add(
                        RagCitation(
                            sourceId = mem.id,
                            title = mem.title,
                            sourceType = "Memory (${mem.memoryType})",
                            snippet = mem.content.take(220),
                            score = score * mem.confidence
                        )
                    )
                }
            }
        }

        knowledge.forEach { doc ->
            if (SecurityGuard.validateRetrievedChunk(doc.content)) {
                val score = scoreText(query, queryTokens, "${doc.title} ${doc.content} ${doc.category} ${doc.entitiesCsv}")
                if (score > 0.05) {
                    candidates.add(
                        RagCitation(
                            sourceId = doc.id,
                            title = doc.title,
                            sourceType = "Knowledge (${doc.sourceType})",
                            snippet = doc.content.take(220),
                            score = score * doc.trustScore
                        )
                    )
                }
            }
        }

        return candidates.sortedByDescending { it.score }.take(topK)
    }

    suspend fun generateOfflineResponse(
        uid: String,
        prompt: String,
        agentName: String
    ): Pair<String, List<RagCitation>> {
        val citations = retrieveHybridContext(uid, prompt)

        // Check if the prompt contains a mathematical expression we can compute locally
        val mathCandidate = extractMathCandidate(prompt)
        val mathResult = if (mathCandidate != null) {
            SandboxEvaluator.evaluateExpression(mathCandidate)
        } else null

        val sb = StringBuilder()
        sb.appendLine("[OFFLINE LOCAL ENGINE — No external network call made]")
        sb.appendLine("Active Agent: $agentName")
        sb.appendLine()

        if (mathResult != null && mathResult.isSuccess) {
            sb.appendLine("Deterministic Sandbox Computation:")
            sb.appendLine("  Expression: $mathCandidate")
            sb.appendLine("  Result: ${mathResult.getOrNull()}")
            sb.appendLine()
        }

        if (citations.isNotEmpty()) {
            sb.appendLine("Retrieved Local Knowledge & Memory (${citations.size} verified matches):")
            citations.forEachIndexed { idx, c ->
                sb.appendLine("${idx + 1}. ${c.title} [${c.sourceType}, relevance ${(c.score * 100).toInt()}%]")
                sb.appendLine("   \"${c.snippet}...\"")
            }
            sb.appendLine()
            sb.appendLine("Offline Synthesis: Based on your local encrypted SQLite memory and indexed knowledge base, the highest-confidence context above addresses your query. Switch to Hybrid or Online mode for generative cloud reasoning with Gemini 4 Hydrogen.")
        } else {
            sb.appendLine("No matching records were found in local Room memory or knowledge base for \"$prompt\".")
            sb.appendLine()
            sb.appendLine("Available offline capabilities:")
            sb.appendLine("• Add notes, memories, or documents to index them for offline Hybrid RAG.")
            sb.appendLine("• Run deterministic math/statistics in the Coding & Data Sandbox.")
            sb.appendLine("• Queue tasks/memories locally for automatic sync upon switching to Hybrid/Online mode.")
        }

        return sb.toString().trim() to citations
    }

    private fun extractMathCandidate(input: String): String? {
        val trimmed = input.trim()
        val mathRegex = Regex("([0-9]+(?:\\.[0-9]+)?\\s*[+\\-*/^()]\\s*[0-9(]+[^a-zA-Z\\n]{0,40})")
        val match = mathRegex.find(trimmed)
        return match?.value?.trim()
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9\\u0980-\\u09FF]+"))
            .filter { it.length >= 2 }

    private fun scoreText(rawQuery: String, queryTokens: List<String>, target: String): Double {
        val targetLower = target.lowercase()
        val targetTokens = tokenize(target)
        if (targetTokens.isEmpty()) return 0.0

        val qCounts = queryTokens.groupingBy { it }.eachCount()
        val tCounts = targetTokens.groupingBy { it }.eachCount()

        var dot = 0.0
        var qMag = 0.0
        var tMag = 0.0

        qCounts.forEach { (term, qCount) ->
            qMag += (qCount * qCount)
            val tCount = tCounts[term] ?: 0
            dot += qCount * tCount
        }
        tCounts.values.forEach { tCount -> tMag += (tCount * tCount) }

        val cosine = if (qMag > 0 && tMag > 0) dot / (sqrt(qMag) * sqrt(tMag)) else 0.0
        val exactBonus = if (targetLower.contains(rawQuery.trim().lowercase()) && rawQuery.trim().length >= 3) 0.35 else 0.0
        return (cosine + exactBonus).coerceIn(0.0, 1.0)
    }
}
