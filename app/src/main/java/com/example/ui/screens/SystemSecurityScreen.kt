package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LanguageMode
import com.example.ui.BotulinumViewModel
import com.example.ui.CloudUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SystemSecurityScreen(
    viewModel: BotulinumViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val ownerProfile by viewModel.ownerProfile.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val benchmarkReport by viewModel.benchmarkReport.collectAsStateWithLifecycle()
    val benchmarkRunning by viewModel.benchmarkRunning.collectAsStateWithLifecycle()
    val offlineQueue by viewModel.offlineQueue.collectAsStateWithLifecycle()
    val usageMetrics by viewModel.usageMetrics.collectAsStateWithLifecycle()
    val feedbackRecords by viewModel.feedbackRecords.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.cloudAuditLogs.collectAsStateWithLifecycle()
    val notificationHistory by viewModel.notificationHistory.collectAsStateWithLifecycle()

    var settingsQuery by remember { mutableStateOf("") }
    var showHandoverDocs by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            viewModel.requestRestoreBackup(raw)
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val q = settingsQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean =
        q.isEmpty() || keywords.any { it.lowercase().contains(q) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search settings") },
                label = { Text("Search Settings, Security, Hardware, Restore, Logs...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("system_settings_search")
            )
        }

        // 1. Single-Owner Security & Emergency Controls
        if (matches("security", "owner", "pii", "export", "restore", "backup", "lockdown", "sign out")) {
            item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Security, contentDescription = "Owner Security", tint = MaterialTheme.colorScheme.primary)
                        Text("Single-Owner Security & Zero-Trust Vault", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Owner Email: ${ownerProfile?.email?.ifBlank { prefs.boundOwnerEmail } ?: prefs.boundOwnerEmail}\n" +
                            "UID: ${viewModel.currentUserId.take(16)}...\n" +
                            "Device Binding: ${prefs.deviceId.ifBlank { "Pending" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Redact PII & API Keys", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Scrubs emails, tokens, and phone numbers before cloud calls.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoRedactPii,
                            onCheckedChange = { viewModel.setAutoRedactPii(it) },
                            modifier = Modifier.testTag("pii_redaction_switch")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { viewModel.requestExportBackup() },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Export backup", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = "Restore backup", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Restore JSON")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Sign Out")
                        }
                        Button(
                            onClick = { viewModel.triggerEmergencyOfflineLockdown() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.weight(1.4f).height(48.dp).testTag("emergency_lockdown_button")
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = "Lockdown", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Safe Lockdown")
                        }
                    }
                }
            }
        }
        }

        // 2. Offline Sync Queue
        item {
            val pendingItems = offlineQueue.filter { it.status == "QUEUED" }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CloudSync, contentDescription = "Sync Queue", tint = MaterialTheme.colorScheme.secondary)
                            Text("Offline Sync Queue (${pendingItems.size} pending)", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { viewModel.syncOfflineQueueNow() },
                            enabled = pendingItems.isNotEmpty() && telemetry.networkAvailable,
                            modifier = Modifier.height(44.dp).testTag("sync_queue_button")
                        ) {
                            Text("Sync Now")
                        }
                    }
                    if (pendingItems.isEmpty()) {
                        Text(
                            "All local writes are synchronized with Cloud Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        pendingItems.take(5).forEach { q ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${q.operationType}: ${q.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text(q.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Hardware Telemetry & Micro-Benchmarking
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Memory, contentDescription = "Hardware Telemetry", tint = MaterialTheme.colorScheme.primary)
                            Text("Hardware-Aware Engine", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(
                            onClick = { viewModel.refreshTelemetry() },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh hardware telemetry")
                        }
                    }

                    Text(
                        text = "Device: ${telemetry.deviceModel} (${telemetry.abi}, ${telemetry.cpuCores} cores)\n" +
                            "RAM: ${telemetry.availableRamMb} MB free / ${telemetry.totalRamMb} MB total\n" +
                            "Storage: ${String.format(Locale.US, "%.1f / %.1f GB free", telemetry.freeStorageGb, telemetry.totalStorageGb)}\n" +
                            "Battery: ${telemetry.batteryPercent}% ${if (telemetry.isCharging) "(Charging)" else "(Discharging)"} • Thermal: ${telemetry.thermalStatusLabel}\n" +
                            "Network: ${if (telemetry.networkAvailable) "Online" else "Offline"} • Profile: ${telemetry.recommendedProfile.label}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = telemetry.recommendedModelNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Button(
                        onClick = { viewModel.runBenchmark() },
                        enabled = !benchmarkRunning,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_benchmark_button")
                    ) {
                        if (benchmarkRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.size(8.dp))
                            Text("Running CPU / RAM / I/O Benchmark...")
                        } else {
                            Icon(Icons.Default.Speed, contentDescription = "Benchmark", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Run Device Micro-Benchmark")
                        }
                    }

                    benchmarkReport?.let { rep ->
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "CPU: %,d ops/s (%d ms)\nRAM Copy: %.1f MB/s  |  Cache Write: %d ms\nCalibrated Profile: %s",
                                    rep.cpuScoreOpsPerSec, rep.cpuElapsedMs, rep.ramThroughputMbPerSec, rep.storageWriteMs, rep.recommendedProfile.label
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Cost, Token & Latency Governance
        item {
            val totalTokens = usageMetrics.sumOf { it.estimatedTokens }
            val avgLatency = if (usageMetrics.isNotEmpty()) usageMetrics.map { it.latencyMs }.average().roundToInt() else 0
            val fallbackCount = usageMetrics.count { it.usedFallback }
            val recent = usageMetrics.take(12).reversed()

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = "Usage Governance", tint = MaterialTheme.colorScheme.tertiary)
                        Text("Cost, Token & Latency Governance", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Requests: ${usageMetrics.size}  |  Est. Tokens: $totalTokens / ${prefs.dailyTokenBudget}\n" +
                            "Avg Latency: ${avgLatency}ms  |  Flash-Lite Failovers: $fallbackCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (recent.isNotEmpty()) {
                        val maxLat = (recent.maxOfOrNull { it.latencyMs } ?: 1000L).coerceAtLeast(100L).toFloat()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stepX = size.width / recent.size.coerceAtLeast(1)
                                val barW = (stepX * 0.62f).coerceAtLeast(8f)
                                recent.forEachIndexed { idx, item ->
                                    val ratio = (item.latencyMs / maxLat).coerceIn(0.08f, 1f)
                                    val barH = size.height * ratio
                                    val left = idx * stepX + (stepX - barW) / 2f
                                    val color = when {
                                        !item.succeeded -> errorColor
                                        item.usedFallback -> tertiaryColor
                                        else -> primaryColor
                                    }
                                    drawRect(
                                        color = color,
                                        topLeft = Offset(left, size.height - barH),
                                        size = Size(barW, barH)
                                    )
                                }
                            }
                        }
                    }

                    Text("Daily Token Budget Cap: ${prefs.dailyTokenBudget}", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.dailyTokenBudget.toFloat().coerceIn(25_000f, 1_000_000f),
                        onValueChange = { viewModel.setDailyTokenBudget(it.toLong()) },
                        valueRange = 25_000f..1_000_000f
                    )
                }
            }
        }

        // 5. Language, Theme, Accessibility & Self-Learning Transparency
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Language, Accessibility & Personalization", style = MaterialTheme.typography.titleMedium)

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageMode.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.preferredLanguage == lang,
                                onClick = { viewModel.setPreferredLanguage(lang) },
                                label = { Text(lang.label) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Obsidian Dark Theme", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.darkTheme, onCheckedChange = { viewModel.setDarkTheme(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("High-Contrast Accessibility", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.highContrast, onCheckedChange = { viewModel.setHighContrast(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Quiet Hours (Low Alert Mode)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.quietHoursEnabled, onCheckedChange = { viewModel.setQuietHours(it) })
                    }

                    Text("UI Text Scale: ${(prefs.textScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.textScale.coerceIn(0.85f, 1.35f),
                        onValueChange = { viewModel.setTextScale(it) },
                        valueRange = 0.85f..1.35f
                    )

                    HorizontalDivider()
                    Text(
                        text = "Adaptive Feedback Log (${feedbackRecords.size} entries): Feedback updates local prompt rules & retrieval hints only; on-device Android does not retrain base LLM weights.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5b. Notification History (Module 80)
        if (matches("notification", "alert", "quiet", "history")) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notification History", tint = MaterialTheme.colorScheme.primary)
                            Text("Notification History (${notificationHistory.size})", style = MaterialTheme.typography.titleMedium)
                        }
                        if (notificationHistory.isEmpty()) {
                            Text("No system notifications recorded in this session.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            notificationHistory.take(6).forEach { n ->
                                Text(
                                    text = "[${n.severity}${if (n.suppressedByQuietHours) " • Quiet" else ""}] ${n.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (n.severity == "CRITICAL" || n.severity == "ERROR") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5c. Developer, Feature Flags & Architecture Handover Console (Modules 77, 78, 93)
        if (matches("developer", "debug", "circuit", "feature flag", "documentation", "architecture", "supply chain")) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Build, contentDescription = "Developer Console", tint = MaterialTheme.colorScheme.secondary)
                            Text("Developer, Feature Flags & Handover Docs", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Debug Diagnostic Telemetry Mode", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = prefs.debugModeEnabled, onCheckedChange = { viewModel.setDebugMode(it) })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Circuit Breaker (25s->35s Flash-Lite Failover)", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = prefs.circuitBreakerEnabled, onCheckedChange = { viewModel.setCircuitBreaker(it) })
                        }
                        TextButton(onClick = { showHandoverDocs = !showHandoverDocs }) {
                            Text(if (showHandoverDocs) "Hide Architecture & Handover Guide" else "View Architecture, Recovery & Limitations Guide")
                        }
                        AnimatedVisibility(visible = showHandoverDocs) {
                            Surface(
                                color = MaterialTheme.colorScheme.background,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Architecture: Clean MVVM (Kotlin + Jetpack Compose M3) split into ai/, security/, data/, domain/, ui/.\n" +
                                        "Storage & Zero-Trust: Dual Room SQLite + Firestore named database isolated under /users/{uid} with App Check attestation and Credential Manager Google Sign-In.\n" +
                                        "Supply Chain: Gradle libs.versions.toml pinning, zero hardcoded API keys, zero broad storage permissions, and zero dynamic code loading (.dex/.jar/.so).\n" +
                                        "Recovery: Export JSON backups before upgrades; use Restore JSON or Sync Queue to recover local + cloud state.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Immutable Security & Execution Audit Trail
        item {
            Text("Immutable Security & Execution Audit Log", style = MaterialTheme.typography.titleMedium)
        }

        when (val state = auditLogsState) {
            CloudUiState.Loading -> item { Text("Loading audit trail...", style = MaterialTheme.typography.bodySmall) }
            is CloudUiState.Error -> item {
                Text("Audit log sync error: ${state.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            is CloudUiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        Text("No audit entries recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(state.data, key = { it.id }) { log ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(
                                        "${log.riskLevel} • ${log.status}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (log.riskLevel in listOf("HIGH", "CRITICAL")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text("${log.category} • ${log.actor}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                if (log.details.isNotBlank()) {
                                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
