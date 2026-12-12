package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.model.AgentRole
import com.example.data.model.AiModelOption
import com.example.data.model.IntelligenceMode
import com.example.data.model.MemoryType
import com.example.ui.BotulinumViewModel
import com.example.ui.ChatStreamState
import java.util.Locale

@Composable
fun CommandCenterScreen(
    viewModel: BotulinumViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedAgent by viewModel.selectedAgent.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val streamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val orchestrationPlan by viewModel.orchestrationPlan.collectAsStateWithLifecycle()
    val planLoading by viewModel.planLoading.collectAsStateWithLifecycle()
    val lastScan by viewModel.lastSecurityScan.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showPlanner by remember { mutableStateOf(false) }
    var plannerGoal by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    // Lazy TextToSpeech initialization on first Speak click so startup frame never blocks on TTS IPC
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var pendingSpeech by remember { mutableStateOf<Pair<String, Locale>?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            ttsInstance?.stop()
            ttsInstance?.shutdown()
            ttsInstance = null
        }
    }
    val speakText: (String, Long) -> Unit = { text, msgId ->
        val locale = Locale.forLanguageTag(prefs.preferredLanguage.localeTag)
        val snippet = text.take(1500)
        val currentTts = ttsInstance
        if (currentTts == null) {
            pendingSpeech = snippet to locale
            ttsInstance = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (status == TextToSpeech.SUCCESS) {
                    val queued = pendingSpeech
                    pendingSpeech = null
                    if (queued != null) {
                        ttsInstance?.language = queued.second
                        ttsInstance?.speak(queued.first, TextToSpeech.QUEUE_FLUSH, null, "msg_$msgId")
                    }
                }
            }
        } else if (ttsReady) {
            currentTts.language = locale
            currentTts.speak(snippet, TextToSpeech.QUEUE_FLUSH, null, "msg_$msgId")
        }
    }

    // Zero-permission Photo Picker for Multimodal Vision Q&A & OCR (Module 35)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            attachedBitmap = runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                // Downscale to stay well below 20MB inline limit
                val maxDim = 1024
                if (bmp.width > maxDim || bmp.height > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / bmp.width, maxDim.toFloat() / bmp.height)
                    Bitmap.createScaledBitmap(bmp, (bmp.width * ratio).toInt(), (bmp.height * ratio).toInt(), true)
                } else bmp
            }.getOrNull()
        }
    }

    // Speech-to-Text Launcher (Module 34)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull().orEmpty()
        if (spoken.isNotBlank()) {
            inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            voiceStatus = null
        } else {
            voiceStatus = "No speech recognized."
        }
    }

    val launchVoiceInput = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.preferredLanguage.localeTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak command to ${selectedAgent.displayName}")
        }
        runCatching { speechLauncher.launch(intent) }.onFailure {
            voiceStatus = "Voice recognizer unavailable on this device."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchVoiceInput()
        else voiceStatus = "Microphone permission denied. Enable it in Settings to use Voice STT."
    }

    LaunchedEffect(chatMessages.size, streamState) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.size - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Hero Command Header with Mode Switch & Model Selector
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            AsyncImage(
                model = remember(context) {
                    ImageRequest.Builder(context)
                        .data(R.drawable.img_hero_core_1797049665102)
                        .crossfade(true)
                        .build()
                },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.24f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MASTER CONTROL CENTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Botulinum Super AI",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Model Selector Pill
                    Box {
                        val activeModel = AiModelOption.entries.firstOrNull { it.modelId == prefs.activeModelId }
                            ?: AiModelOption.GEMINI_4_HYDROGEN
                        AssistChip(
                            onClick = { showModelMenu = true },
                            label = {
                                Text(
                                    text = activeModel.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "Select AI Model",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("model_selector_chip")
                        )
                        DropdownMenu(
                            expanded = showModelMenu,
                            onDismissRequest = { showModelMenu = false }
                        ) {
                            AiModelOption.entries.filter { it != AiModelOption.GEMINI_NANO_BANANA_2_1 }.forEach { model ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text("${model.displayName} (${model.tier})", fontWeight = FontWeight.SemiBold)
                                            Text(model.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                    },
                                    onClick = {
                                        viewModel.setActiveModel(model.modelId)
                                        showModelMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Online / Offline / Hybrid Switch + Network Indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IntelligenceMode.entries.forEach { mode ->
                        val selected = prefs.intelligenceMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setIntelligenceMode(mode) },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelLarge) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                // 14-Agent Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AgentRole.entries.forEach { agent ->
                        val active = selectedAgent == agent
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.selectAgent(agent) },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.SmartToy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(agent.displayName.removeSuffix(" Agent")) },
                            modifier = Modifier.testTag("agent_chip_${agent.name.lowercase()}")
                        )
                    }
                }

                // Multi-Agent Autonomous Planner Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (telemetry.networkAvailable) "Net: Online • ${telemetry.recommendedProfile.label}"
                        else "Net: Offline • Local Room Engine",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (telemetry.networkAvailable) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { showPlanner = !showPlanner },
                            modifier = Modifier.testTag("toggle_planner_button")
                        ) {
                            Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Multi-Agent Plan")
                            Icon(
                                if (showPlanner) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (chatMessages.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.clearChatSession() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat session")
                            }
                        }
                    }
                }
            }
        }

        // Expandable Autonomous Multi-Agent Goal Decomposer (Modules 2, 10, 11)
        AnimatedVisibility(visible = showPlanner) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Autonomous Goal Decomposition (Structured JSON)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = plannerGoal,
                            onValueChange = { plannerGoal = it },
                            placeholder = { Text("Enter complex project goal...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("planner_goal_input")
                        )
                        Button(
                            onClick = { viewModel.runMultiAgentPlan(plannerGoal) },
                            enabled = !planLoading && plannerGoal.isNotBlank(),
                            modifier = Modifier.height(52.dp).testTag("run_planner_button")
                        ) {
                            if (planLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Decompose")
                        }
                    }
                    orchestrationPlan?.let { plan ->
                        Text(
                            "Intent: ${plan.intent} • Confidence ${(plan.confidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        plan.subtasks.forEachIndexed { idx, st ->
                            Text(
                                "${idx + 1}. [${st.agent}] (${st.riskLevel}): ${st.objective}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(plan.synthesis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(
                            onClick = { viewModel.convertPlanToTasks(plan) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Delegate Subtasks to Agent Task Queue")
                        }
                    }
                }
            }
        }

        // Security Guard Scan Indicator
        lastScan?.takeIf { it.sensitiveDataRedacted || it.injectionDetected }?.let { scan ->
            Surface(
                color = if (scan.injectionDetected) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (scan.injectionDetected) "Security Agent: Blocked prompt injection attempt."
                    else "Privacy Guard: Redacted ${scan.redactionCount} sensitive credential(s) before egress.",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (scan.injectionDetected) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // Conversation Stream
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (chatMessages.isEmpty() && streamState is ChatStreamState.Idle) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "${selectedAgent.displayName} Ready",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Scope: ${selectedAgent.scope}\nPermissions: ${selectedAgent.allowedPermissions.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "Analyze my system architecture & security risks",
                                    "Summarize what is stored in my memory",
                                    "Write a clean Kotlin coroutine retry helper",
                                    "Explain quantum Fourier transform simply"
                                ).forEach { starter ->
                                    AssistChip(
                                        onClick = { inputText = starter },
                                        label = { Text(starter, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(chatMessages, key = { it.id }) { msg ->
                val prevPrompt = chatMessages.lastOrNull { it.id < msg.id && it.role == "USER" }?.text.orEmpty()
                ChatBubbleCard(
                    message = msg,
                    onSpeak = {
                        speakText(msg.text, msg.id)
                    },
                    onSaveMemory = {
                        viewModel.saveChatResponseAsMemory(
                            title = prevPrompt.ifBlank { "Captured Insight" }.take(80),
                            content = msg.text,
                            type = MemoryType.LONG_TERM
                        )
                    },
                    onHelpful = {
                        viewModel.submitFeedback(prevPrompt, msg.text, "HELPFUL")
                    },
                    onIncorrect = {
                        viewModel.submitFeedback(prevPrompt, msg.text, "INCORRECT", "Owner flagged inaccuracy for future prompt refinement.")
                    }
                )
            }

            when (val s = streamState) {
                is ChatStreamState.Thinking -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("${selectedAgent.displayName} reasoning...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ChatStreamState.Streaming -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${s.modelId}${if (s.usedFallback) " (Failover)" else ""} • Streaming",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(text = s.partialText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                is ChatStreamState.Error -> item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = s.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                ChatStreamState.Idle -> Unit
            }
        }

        // Attached Image Preview + Voice Status
        if (voiceStatus != null) {
            Text(
                text = voiceStatus.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        attachedBitmap?.let { bmp ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Attached multimodal image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Text("Image attached for Gemini Vision Q&A / OCR", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Remove attached image")
                }
            }
        }

        // Composer Bar
        Surface(
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("attach_image_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Attach image for Vision analysis")
                }

                IconButton(
                    onClick = {
                        val hasAudio = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) launchVoiceInput()
                        else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_input_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice speech input")
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            if (prefs.intelligenceMode == IntelligenceMode.OFFLINE) "Ask Offline RAG / Math..."
                            else "Command ${selectedAgent.displayName.removeSuffix(" Agent")}..."
                        )
                    },
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_prompt_input")
                )

                IconButton(
                    onClick = {
                        val txt = inputText
                        val img = attachedBitmap
                        inputText = ""
                        attachedBitmap = null
                        viewModel.sendChatMessage(txt, img)
                    },
                    enabled = (inputText.isNotBlank() || attachedBitmap != null) &&
                        streamState !is ChatStreamState.Thinking &&
                        streamState !is ChatStreamState.Streaming,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("send_chat_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send prompt",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    message: ChatMessageEntity,
    onSpeak: () -> Unit,
    onSaveMemory: () -> Unit,
    onHelpful: () -> Unit,
    onIncorrect: () -> Unit
) {
    val isUser = message.role == "USER"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth(if (isUser) 0.86f else 0.96f)
                .border(
                    1.dp,
                    if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    RoundedCornerShape(16.dp)
                )
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "OWNER (${message.modeUsed})" else "${message.agentName} • ${message.modelUsed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!isUser) {
                    if (message.confidenceNote.isNotBlank()) {
                        Text(
                            text = message.confidenceNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (message.citationsCsv.isNotBlank()) {
                        Text(
                            text = "Sources: ${message.citationsCsv.replace("|", ", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onSpeak, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak response", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onSaveMemory, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Capture to Long-Term Memory", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onHelpful, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ThumbUp, contentDescription = "Mark helpful", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onIncorrect, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ThumbDown, contentDescription = "Report mistake for prompt learning", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
