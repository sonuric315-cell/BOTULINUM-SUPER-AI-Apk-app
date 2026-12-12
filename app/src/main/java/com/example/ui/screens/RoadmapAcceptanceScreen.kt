package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ModuleStatus
import com.example.domain.ModuleCatalog
import com.example.domain.PlatformModuleSpec
import com.example.domain.WorkspaceRoute
import com.example.ui.BotulinumViewModel

@Composable
fun RoadmapAcceptanceScreen(
    viewModel: BotulinumViewModel,
    onNavigateWorkspace: (WorkspaceRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val acceptanceChecks by viewModel.acceptanceChecks.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ModuleStatus?>(null) }
    var sectionFilter by remember { mutableStateOf<String?>(null) }
    var expandedModuleNumber by remember { mutableStateOf<Int?>(1) }

    val allModules = ModuleCatalog.allModules
    val sections = remember(allModules) { allModules.map { it.section }.distinct() }
    val counts = remember(allModules) {
        ModuleStatus.entries.associateWith { status -> allModules.count { it.status == status } }
    }

    val filtered = remember(query, statusFilter, sectionFilter, allModules) {
        allModules.filter { m ->
            val matchesStatus = statusFilter == null || m.status == statusFilter
            val matchesSection = sectionFilter == null || m.section == sectionFilter
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                m.title.lowercase().contains(q) ||
                m.summary.lowercase().contains(q) ||
                m.section.lowercase().contains(q) ||
                m.number.toString() == q
            matchesStatus && matchesSection && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Live 16-Point Final Acceptance Verification Suite (Module 95)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = "Acceptance Suite", tint = MaterialTheme.colorScheme.primary)
                        Text("16-Point Final Acceptance & Verification Lab", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Verifies all 16 Final Acceptance criteria: build, owner UID lock, Online/Offline/Hybrid modes, memory, model failover, 14 agents, coding/math sandbox, PDF/CSV docs, voice/vision/media, permission gates, security tests, backup/restore & 95-module disclosures.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.runAcceptanceSuite() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("run_acceptance_suite_button")
                        ) {
                            Text("Run 16-Point Suite")
                        }
                        if (acceptanceChecks.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { viewModel.exportAcceptanceReportPdf(context) },
                                modifier = Modifier.height(48.dp).testTag("export_acceptance_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF Report", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("PDF")
                            }
                        }
                    }

                    if (acceptanceChecks.isNotEmpty()) {
                        val passedCount = acceptanceChecks.count { it.passed }
                        Text(
                            text = "Verification Score: $passedCount / ${acceptanceChecks.size} Passed",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (passedCount == acceptanceChecks.size) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                        )
                        acceptanceChecks.forEach { check ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = if (check.passed) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                    contentDescription = if (check.passed) "Passed" else "Attention",
                                    tint = if (check.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${check.id}. ${check.title}", style = MaterialTheme.typography.labelLarge)
                                    Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Honest 95-Module Status Summary & Filters
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("BOTULINUM SUPER AI — 95-Module Matrix", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Honest real-time engineering ledger with external API, model, hardware, server, cost, permission, and Play-Policy limitations for all 95 modules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("All (${allModules.size})") }
                        )
                        ModuleStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text("${st.label} (${counts[st] ?: 0})") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search modules") },
                        label = { Text("Search module #1..95, title, or capability") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("roadmap_search_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = sectionFilter == null,
                            onClick = { sectionFilter = null },
                            label = { Text("All Sections") }
                        )
                        sections.forEach { sec ->
                            FilterChip(
                                selected = sectionFilter == sec,
                                onClick = { sectionFilter = if (sectionFilter == sec) null else sec },
                                label = { Text(sec) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Module List
        items(filtered, key = { it.number }) { mod ->
            ModuleSpecCard(
                spec = mod,
                expanded = expandedModuleNumber == mod.number,
                onToggleExpand = {
                    expandedModuleNumber = if (expandedModuleNumber == mod.number) null else mod.number
                },
                onOpenWorkspace = { onNavigateWorkspace(mod.targetWorkspace) }
            )
        }
    }
}

@Composable
private fun ModuleSpecCard(
    spec: PlatformModuleSpec,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenWorkspace: () -> Unit
) {
    val badgeBg = when (spec.status) {
        ModuleStatus.IMPLEMENTED -> MaterialTheme.colorScheme.secondaryContainer
        ModuleStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer
        ModuleStatus.PLANNED -> MaterialTheme.colorScheme.tertiaryContainer
        ModuleStatus.UNSUPPORTED -> MaterialTheme.colorScheme.errorContainer
    }
    val badgeFg = when (spec.status) {
        ModuleStatus.IMPLEMENTED -> MaterialTheme.colorScheme.onSecondaryContainer
        ModuleStatus.IN_PROGRESS -> MaterialTheme.colorScheme.onPrimaryContainer
        ModuleStatus.PLANNED -> MaterialTheme.colorScheme.onTertiaryContainer
        ModuleStatus.UNSUPPORTED -> MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${spec.number} • ${spec.section}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = spec.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse module details" else "Expand module details"
                    )
                }
            }

            Text(
                text = spec.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DependencyLine("Required API", spec.requiredApi)
                    DependencyLine("Required Model", spec.requiredModel)
                    DependencyLine("Hardware", spec.requiredHardware)
                    DependencyLine("Server", spec.requiredServer)
                    DependencyLine("Cost Tier", spec.requiredCost)
                    DependencyLine("Permission", spec.requiredPermission)
                    DependencyLine("Limitation", spec.technicalLimitation)
                    DependencyLine("Roadmap Phase", spec.expectedPhase)
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onOpenWorkspace,
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Workspace", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Open ${spec.targetWorkspace.label}")
                    }
                }
            }
        }
    }
}

@Composable
private fun DependencyLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
