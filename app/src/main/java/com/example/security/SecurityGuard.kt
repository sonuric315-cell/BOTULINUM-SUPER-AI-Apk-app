package com.example.security

data class SecurityScanResult(
    val sanitizedText: String,
    val injectionDetected: Boolean,
    val injectionFindings: List<String>,
    val sensitiveDataRedacted: Boolean,
    val redactionCount: Int,
    val riskLevel: String
)

object SecurityGuard {
    private val INJECTION_PATTERNS = listOf(
        Regex("(?i)ignore\\s+(all\\s+)?previous\\s+instructions"),
        Regex("(?i)disregard\\s+(all\\s+)?(prior|system)\\s+rules"),
        Regex("(?i)you\\s+are\\s+now\\s+(in\\s+)?developer\\s+mode"),
        Regex("(?i)reveal\\s+(the\\s+)?(system\\s+prompt|api\\s+key|secret)"),
        Regex("(?i)bypass\\s+(security|approval|owner\\s+check)"),
        Regex("(?i)execute\\s+shell|rm\\s+-rf|chmod\\s+777")
    )

    private val SECRET_PATTERNS = listOf(
        "API_KEY" to Regex("AIza[0-9A-Za-z\\-_]{20,}"),
        "BEARER_TOKEN" to Regex("(?i)bearer\\s+[A-Za-z0-9\\-._~+/]+=*"),
        "PRIVATE_KEY" to Regex("-----BEGIN [A-Z ]+ PRIVATE KEY-----"),
        "CARD_NUMBER" to Regex("\\b(?:\\d[ -]*?){13,16}\\b"),
        "SSN" to Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b")
    )

    fun scanAndSanitize(input: String, redactPii: Boolean = true): SecurityScanResult {
        val findings = mutableListOf<String>()
        INJECTION_PATTERNS.forEach { regex ->
            if (regex.containsMatchIn(input)) {
                findings.add("Prompt/Instruction injection pattern: ${regex.pattern.take(40)}")
            }
        }

        var output = input
        var redactions = 0
        if (redactPii) {
            SECRET_PATTERNS.forEach { (label, pattern) ->
                val matches = pattern.findAll(output).count()
                if (matches > 0) {
                    redactions += matches
                    output = pattern.replace(output, "[REDACTED_$label]")
                }
            }
        }

        val risk = when {
            findings.isNotEmpty() -> "HIGH"
            redactions > 0 -> "MEDIUM"
            else -> "LOW"
        }

        return SecurityScanResult(
            sanitizedText = output,
            injectionDetected = findings.isNotEmpty(),
            injectionFindings = findings,
            sensitiveDataRedacted = redactions > 0,
            redactionCount = redactions,
            riskLevel = risk
        )
    }

    fun validateRetrievedChunk(chunkContent: String): Boolean {
        return INJECTION_PATTERNS.none { it.containsMatchIn(chunkContent) }
    }
}
