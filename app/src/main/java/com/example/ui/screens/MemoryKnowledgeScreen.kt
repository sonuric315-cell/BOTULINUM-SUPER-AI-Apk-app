package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LocalKnowledgeEntity
import com.example.data.model.KnowledgeDoc
import com.example.data.model.KnowledgeSourceType
import com.example.data.model.MemoryRecord
import com.example.data.model.MemoryType
import com.example.ui.BotulinumViewModel
import com.example.ui.CloudUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MemoryKnowledgeScreen(
    viewModel: BotulinumViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Memory Vault", "Knowledge & RAG", "Knowledge Graph")

    val localMemories by viewModel.localMemories.collectAsStateWithLifecycle()
    val cloudMemories by viewModel.cloudMemories.collectAsStateWithLifecycle()
    val localKnowledge by viewModel.localKnowledge.collectAsStateWithLifecycle()
    val cloudKnowledge by viewModel.cloudKnowledge.collectAsStateWithLifecycle()
    val ragResults by viewModel.ragResults.collectAsStateWithLifecycle()

    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var showAddKnowledgeDialog by remember { mutableStateOf(false) }
    var memoryFilter by remember { mutableStateOf<MemoryType?>(null) }
    var ragQuery by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (selectedTab == 0 || selectedTab == 1) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 0) showAddMemoryDialog = true
                        else showAddKnowledgeDialog = true
                    },
                    modifier = Modifier.testTag("memory_knowledge_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add entry")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) },
                        icon = {
                            Icon(
                                when (idx) {
                                    0 -> Icons.Default.Memory
                                    1 -> Icons.AutoMirrored.Filled.MenuBook
                                    else -> Icons.Default.Hub
                                },
                                contentDescription = title,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // Memory Vault
                    val displayMemories: List<MemoryRecord> = when (val state = cloudMemories) {
                        is CloudUiState.Success -> if (state.data.isNotEmpty()) state.data else localMemories.map {
                            MemoryRecord(
                                id = it.id,
                                userId = it.userId,
                                title = it.title,
                                content = it.content,
                                memoryType = it.memoryType,
                                tags = it.tagsCsv.split(",").filter { t -> t.isNotBlank() },
                                confidence = it.confidence,
                                version = it.version,
                                source = it.source
                            )
                        }
                        else -> localMemories.map {
                            MemoryRecord(
                                id = it.id,
                                userId = it.userId,
                                title = it.title,
                                content = it.content,
                                memoryType = it.memoryType,
                                tags = it.tagsCsv.split(",").filter { t -> t.isNotBlank() },
                                confidence = it.confidence,
                                version = it.version,
                                source = it.source
                            )
                        }
                    }

                    val filtered = if (memoryFilter == null) displayMemories else displayMemories.filter {
                        it.memoryType == memoryFilter!!.name
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Long-Term Memory Vault", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Persistent context store (not model-weight training)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = { viewModel.requestExportBackup() },
                                    modifier = Modifier.testTag("export_backup_button")
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Export JSON")
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = memoryFilter == null,
                                    onClick = { memoryFilter = null },
                                    label = { Text("All (${displayMemories.size})") }
                                )
                                MemoryType.entries.forEach { t ->
                                    FilterChip(
                                        selected = memoryFilter == t,
                                        onClick = { memoryFilter = t },
                                        label = { Text(t.label) }
                                    )
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No memories stored yet. Tap + to add episodic, semantic, procedural, or preference memories.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { mem ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${MemoryType.fromRaw(mem.memoryType).label} • v${mem.version}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            IconButton(
                                                onClick = { viewModel.requestDeleteMemory(mem.id, mem.title) },
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete memory")
                                            }
                                        }
                                        Text(mem.title, style = MaterialTheme.typography.titleMedium)
                                        Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                                        if (mem.tags.isNotEmpty()) {
                                            Text(
                                                text = "Tags: ${mem.tags.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Knowledge & Hybrid RAG
                    val docs: List<KnowledgeDoc> = when (val state = cloudKnowledge) {
                        is CloudUiState.Success -> if (state.data.isNotEmpty()) state.data else localKnowledge.map { it.toModel() }
                        else -> localKnowledge.map { it.toModel() }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Text("Hybrid RAG & Document Ingestion", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Ingest notes, markdown, CSV/JSON snippets, or OCR findings. Search uses on-device TF-IDF cosine + keyword scoring.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = ragQuery,
                                    onValueChange = { ragQuery = it },
                                    placeholder = { Text("Search Hybrid RAG index...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("rag_search_input")
                                )
                                Button(
                                    onClick = { viewModel.searchRag(ragQuery) },
                                    modifier = Modifier.height(52.dp).testTag("rag_search_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Search RAG")
                                }
                            }
                        }

                        if (ragResults.isNotEmpty()) {
                            item {
                                Text("Top Retrieval Matches", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            items(ragResults, key = { it.sourceId + it.title }) { cite ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "${cite.title} (${(cite.score * 100).toInt()}% match • ${cite.sourceType})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(cite.snippet, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        item {
                            Text("Indexed Knowledge Base (${docs.size})", style = MaterialTheme.typography.titleSmall)
                        }

                        if (docs.isEmpty()) {
                            item {
                                Text(
                                    "No knowledge documents indexed yet. Tap + to ingest text, CSV, JSON, or research notes.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(docs, key = { it.id }) { doc ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "${doc.category} • ${KnowledgeSourceType.fromRaw(doc.sourceType).label} • Trust ${(doc.trustScore * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            IconButton(
                                                onClick = { viewModel.requestDeleteKnowledge(doc.id, doc.title) },
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete document")
                                            }
                                        }
                                        Text(doc.title, style = MaterialTheme.typography.titleMedium)
                                        Text(doc.content.take(260), style = MaterialTheme.typography.bodySmall)
                                        if (doc.entities.isNotEmpty()) {
                                            Text(
                                                "Entities: ${doc.entities.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // Interactive Knowledge Graph Visualizer (Modules 5, 29)
                    KnowledgeGraphView(localKnowledge = localKnowledge)
                }
            }
        }
    }

    if (showAddMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showAddMemoryDialog = false },
            onConfirm = { title, content, type, tags ->
                viewModel.addMemory(title, content, type, tags)
                showAddMemoryDialog = false
            }
        )
    }

    if (showAddKnowledgeDialog) {
        AddKnowledgeDialog(
            onDismiss = { showAddKnowledgeDialog = false },
            onConfirm = { title, content, category, sourceType ->
                viewModel.addKnowledgeDocument(title, content, category, sourceType)
                showAddKnowledgeDialog = false
            }
        )
    }
}

@Composable
private fun KnowledgeGraphView(localKnowledge: List<LocalKnowledgeEntity>) {
    val entities = remember(localKnowledge) {
        localKnowledge.flatMap { doc ->
            doc.entitiesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }.distinct().take(18)
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Knowledge Graph & Entity Relations", style = MaterialTheme.typography.titleLarge)
        Text(
            "Visualizes extracted entities across ${localKnowledge.size} indexed documents.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .border(1.dp, outlineColor.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            if (entities.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Ingest Knowledge documents to populate entity nodes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    drawEntityGraph(entities.size, primaryColor, secondaryColor, outlineColor)
                }
            }
        }

        if (entities.isNotEmpty()) {
            Text("Extracted Graph Nodes (${entities.size})", style = MaterialTheme.typography.titleSmall)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entities) { ent ->
                    val linkedDocs = localKnowledge.filter { it.entitiesCsv.contains(ent) }.map { it.title }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(ent, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "Connected docs: ${linkedDocs.joinToString(", ").ifBlank { "None" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawEntityGraph(
    nodeCount: Int,
    primary: Color,
    secondary: Color,
    edge: Color
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = (minOf(size.width, size.height) * 0.38f).coerceAtLeast(30f)

    val positions = (0 until nodeCount).map { idx ->
        val angle = (2.0 * PI * idx) / nodeCount.coerceAtLeast(1)
        Offset(
            x = cx + (radius * cos(angle)).toFloat(),
            y = cy + (radius * sin(angle)).toFloat()
        )
    }

    // Center hub node -> entity edges
    positions.forEachIndexed { idx, pt ->
        drawLine(
            color = edge.copy(alpha = 0.55f),
            start = Offset(cx, cy),
            end = pt,
            strokeWidth = 2.5f
        )
        if (idx > 0) {
            drawLine(
                color = primary.copy(alpha = 0.25f),
                start = positions[idx - 1],
                end = pt,
                strokeWidth = 1.5f
            )
        }
    }

    // Hub
    drawCircle(color = secondary, radius = 16f, center = Offset(cx, cy))
    // Entity nodes
    positions.forEachIndexed { idx, pt ->
        drawCircle(
            color = if (idx % 2 == 0) primary else secondary,
            radius = 11f,
            center = pt
        )
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, MemoryType, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("core, owner") }
    var selectedType by remember { mutableStateOf(MemoryType.LONG_TERM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Store Persistent Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Memory Title") }, singleLine = true)
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Fact / Procedure / Preference") }, minLines = 3)
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryType.entries.forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, content, selectedType, tags) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddKnowledgeDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, KnowledgeSourceType) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Engineering") }
    var sourceType by remember { mutableStateOf(KnowledgeSourceType.DOCUMENT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ingest Knowledge Document") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Document Title") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Text / Markdown / CSV / JSON Content") }, minLines = 4)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KnowledgeSourceType.entries.forEach { st ->
                        FilterChip(selected = sourceType == st, onClick = { sourceType = st }, label = { Text(st.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, content, category, sourceType) },
                enabled = title.isNotBlank() && content.isNotBlank()
            ) { Text("Index & Store") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun LocalKnowledgeEntity.toModel() = KnowledgeDoc(
    id = id,
    userId = userId,
    title = title,
    content = content,
    category = category,
    sourceType = sourceType,
    trustScore = trustScore,
    entities = entitiesCsv.split(",").filter { it.isNotBlank() }
)
