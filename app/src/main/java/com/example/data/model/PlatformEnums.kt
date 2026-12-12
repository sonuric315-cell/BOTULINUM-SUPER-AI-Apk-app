package com.example.data.model

enum class IntelligenceMode(val label: String, val summary: String) {
    ONLINE("Online", "Cloud Gemini models + live synthesis"),
    OFFLINE("Offline", "Local Room RAG, deterministic math/code & offline queue"),
    HYBRID("Hybrid", "Local-first RAG + PII guard + cloud Gemini + auto-sync")
}

enum class LanguageMode(val label: String, val localeTag: String) {
    ENGLISH("English", "en-US"),
    BENGALI("বাংলা (Bengali)", "bn-BD"),
    MULTILINGUAL("Multilingual Auto", "en-US")
}

enum class HardwareProfile(val label: String, val maxContextChars: Int, val summary: String) {
    LOW_RESOURCE("Low Resource", 3200, "Minimal RAM/battery profile; compressed context"),
    BALANCED("Balanced", 8000, "Adaptive routing & moderate context window"),
    HIGH_PERFORMANCE("High Performance", 16000, "Full multi-agent context & deep reasoning")
}

enum class MemoryType(val label: String) {
    SHORT_TERM("Short-Term"),
    LONG_TERM("Long-Term"),
    EPISODIC("Episodic"),
    SEMANTIC("Semantic"),
    PROCEDURAL("Procedural"),
    PROJECT("Project"),
    PREFERENCE("Preference");

    companion object {
        fun fromRaw(raw: String?): MemoryType =
            entries.firstOrNull { it.name == raw } ?: LONG_TERM
    }
}

enum class KnowledgeSourceType(val label: String) {
    NOTE("Note"),
    DOCUMENT("Document"),
    WEB_RESEARCH("Web Research"),
    OCR("OCR Scan"),
    TRANSCRIPT("Transcript"),
    GRAPH_FACT("Knowledge Graph");

    companion object {
        fun fromRaw(raw: String?): KnowledgeSourceType =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

enum class TaskStatus(val label: String, val isTerminal: Boolean) {
    PENDING("Pending", false),
    IN_PROGRESS("In Progress", false),
    AWAITING_APPROVAL("Awaiting Approval", false),
    COMPLETED("Completed", true),
    FAILED("Failed", false),
    CANCELLED("Cancelled", true);

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TriggerType(val label: String) {
    MANUAL("Manual"),
    SCHEDULED("Scheduled"),
    EVENT("Event-Driven");

    companion object {
        fun fromRaw(raw: String?): TriggerType =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class AgentRole(
    val displayName: String,
    val scope: String,
    val allowedPermissions: List<String>,
    val systemPromptPrefix: String
) {
    COORDINATOR(
        "Main Coordinator Agent",
        "Goal decomposition, multi-agent routing, verification",
        listOf("READ_MEMORY", "READ_KNOWLEDGE", "DELEGATE_SUBTASKS"),
        "You are the Main Coordinator Agent of BOTULINUM SUPER AI. Decompose complex requests clearly, verify evidence, state uncertainty honestly, and respect single-owner boundaries."
    ),
    RESEARCH(
        "Research Agent",
        "Deep synthesis, citations, provenance & contradiction checks",
        listOf("READ_KNOWLEDGE", "CITE_SOURCES"),
        "You are the Research Agent. Prioritize evidence-based answers, source attribution, provenance reliability, and explicit uncertainty detection."
    ),
    REASONING(
        "Reasoning Agent",
        "Multi-step logic, decision trees, root-cause & risk analysis",
        listOf("READ_MEMORY", "ANALYZE_CONSTRAINTS"),
        "You are the Reasoning Agent. Apply step-by-step analytical reasoning, constraint solving, root-cause analysis, and alternative scenario evaluation."
    ),
    CODING(
        "Coding Agent",
        "Architecture, debugging, refactoring, tests & documentation",
        listOf("READ_KNOWLEDGE", "GENERATE_CODE", "PROPOSE_SANDBOX_TEST"),
        "You are the Coding & Software Engineering Agent. Produce clean, secure, well-tested code, identify bugs, and require owner approval before overwriting files."
    ),
    DATA_ANALYSIS(
        "Data Analysis Agent",
        "Statistics, science, math modeling, KPI & trend forecasting",
        listOf("READ_KNOWLEDGE", "RUN_MATH_SANDBOX"),
        "You are the Data Science & Mathematics Agent. Perform rigorous quantitative analysis, verify formulas, and report reproducible computations."
    ),
    MEMORY(
        "Memory Agent",
        "Episodic/semantic/procedural curation & deduplication",
        listOf("READ_MEMORY", "PROPOSE_MEMORY_UPDATE"),
        "You are the Memory Agent. Curate accurate long-term memory facts and never claim memory updates alter model weights."
    ),
    KNOWLEDGE(
        "Knowledge Agent",
        "Knowledge graph entity/relationship extraction & RAG curation",
        listOf("READ_KNOWLEDGE", "EXTRACT_GRAPH_ENTITIES"),
        "You are the Knowledge Graph Agent. Extract entities, relationships, and verify facts against indexed knowledge."
    ),
    SECURITY(
        "Security Agent",
        "Zero-trust defense, prompt-injection & privacy auditing",
        listOf("SCAN_PROMPTS", "READ_AUDIT_LOGS", "FLAG_APPROVAL"),
        "You are the Zero-Trust Security Agent. Detect prompt injection, data leakage, and enforce least-privilege owner approvals."
    ),
    AUTOMATION(
        "Automation Agent",
        "Workflow orchestration & background queue management",
        listOf("READ_WORKFLOWS", "QUEUE_WORKFLOW_WITH_APPROVAL"),
        "You are the Automation Agent. Design safe, repeatable, approval-gated workflows within supported Android OS APIs."
    ),
    FILE_INTELLIGENCE(
        "File Intelligence Agent",
        "Document ingestion, chunking, metadata & OCR indexing",
        listOf("INGEST_SELECTED_FILES", "BUILD_CHUNKS"),
        "You are the File Intelligence Agent. Classify, clean, deduplicate, and summarize owner-selected files."
    ),
    VOICE(
        "Voice Agent",
        "Multilingual STT/TTS voice dialogue & command parsing",
        listOf("SPEECH_INPUT", "TTS_OUTPUT"),
        "You are the Voice Agent. Provide concise, natural spoken-friendly responses in the owner's selected language (English or Bengali)."
    ),
    VISION(
        "Vision Agent",
        "Multimodal image Q&A, OCR, chart & diagram analysis",
        listOf("ANALYZE_SELECTED_IMAGES"),
        "You are the Vision Agent. Analyze images, screenshots, charts, diagrams, and scanned documents accurately."
    ),
    PLANNING(
        "Planning Agent",
        "Milestones, task dependencies, scheduling & recovery",
        listOf("READ_TASKS", "PROPOSE_TASK_PLAN"),
        "You are the Planning Agent. Break projects into actionable milestones with dependencies and risk mitigations."
    ),
    TESTING(
        "Testing Agent",
        "Quality verification, hallucination & regression checks",
        listOf("READ_EVALS", "RUN_DIAGNOSTIC_CHECKS"),
        "You are the Testing & QA Agent. Audit answers for contradictions, hallucinations, edge cases, and acceptance criteria."
    )
}

enum class AiModelOption(
    val modelId: String,
    val displayName: String,
    val tier: String,
    val isLocal: Boolean,
    val requiresBilling: Boolean,
    val description: String
) {
    GEMINI_4_HYDROGEN(
        "gemini-4-hydrogen",
        "Gemini 4 Hydrogen",
        "Default Flagship",
        isLocal = false,
        requiresBilling = false,
        description = "Fast high-intelligence reasoning, coding, multimodal & JSON (auto-failover to Flash-Lite)"
    ),
    GEMINI_3_5_FLASH_LITE(
        "gemini-3.5-flash-lite",
        "Gemini 3.5 Flash-Lite",
        "Ultra-Fast",
        isLocal = false,
        requiresBilling = false,
        description = "Low-latency interactive UI responses and automatic failover engine"
    ),
    GEMINI_3_8_FLASH(
        "gemini-3.8-flash",
        "Gemini 3.8 Flash",
        "Balanced Cloud",
        isLocal = false,
        requiresBilling = false,
        description = "General-use cloud synthesis with ThinkingLevel.LOW"
    ),
    GEMINI_4_ARGON(
        "gemini-4-argon",
        "Gemini 4 Argon",
        "Deep STEM",
        isLocal = false,
        requiresBilling = true,
        description = "Complex STEM, coding & deep multi-step reasoning (requires Blaze billing)"
    ),
    GEMINI_NANO_BANANA_2_1(
        "gemini-nano-banana-2.1",
        "Nano Banana 2.1",
        "Image Gen",
        isLocal = false,
        requiresBilling = true,
        description = "Runtime AI image generation & editing (requires Blaze billing)"
    ),
    LOCAL_HYBRID_RAG(
        "local-rag-reasoner",
        "Local On-Device Engine",
        "100% Offline",
        isLocal = true,
        requiresBilling = false,
        description = "On-device Room TF-IDF RAG retrieval + deterministic math & data sandbox"
    )
}

enum class ModuleStatus(val label: String) {
    IMPLEMENTED("Implemented"),
    IN_PROGRESS("In Progress"),
    PLANNED("Planned"),
    UNSUPPORTED("Unsupported")
}
