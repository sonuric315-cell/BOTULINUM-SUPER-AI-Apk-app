package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.BotulinumAiEngine.ProductivityArtifactKind
import com.example.data.model.AgentRole
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.data.model.TriggerType
import com.example.ui.BotulinumViewModel
import com.example.ui.CloudUiState
import com.example.ui.ImageGenState
import java.util.Locale

@Composable
fun StudioWorkspaceScreen(
    viewModel: BotulinumViewModel,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Code & Tasks", "Math & Data", "Docs & Forms", "Creative AI", "AI Tutor")

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                    icon = {
                        Icon(
                            when (idx) {
                                0 -> Icons.Default.Code
                                1 -> Icons.Default.Calculate
                                2 -> Icons.Default.Description
                                3 -> Icons.Default.Image
                                else -> Icons.Default.School
                            },
                            contentDescription = label,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        when (selectedTab) {
            0 -> CodingAndWorkflowTab(viewModel)
            1 -> MathAndDataScienceTab(viewModel)
            2 -> DocsSlidesFormsTab(viewModel)
            3 -> CreativeMediaTab(viewModel)
            else -> TutorQuizTab(viewModel)
        }
    }
}

@Composable
private fun CodingAndWorkflowTab(viewModel: BotulinumViewModel) {
    val codingOutput by viewModel.codingOutput.collectAsStateWithLifecycle()
    val codingLoading by viewModel.codingLoading.collectAsStateWithLifecycle()
    val cloudTasks by viewModel.cloudTasks.collectAsStateWithLifecycle()
    val cloudWorkflows by viewModel.cloudWorkflows.collectAsStateWithLifecycle()

    var codeTask by remember { mutableStateOf("Generate & Review") }
    var codeLang by remember { mutableStateOf("Kotlin / Compose") }
    var codeInput by remember { mutableStateOf("") }

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskAgent by remember { mutableStateOf(AgentRole.CODING) }

    var wfName by remember { mutableStateOf("") }
    var wfSteps by remember { mutableStateOf("ResearchAgent -> MemoryAgent -> Summary") }
    var wfApproval by remember { mutableStateOf(true) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Coding & Software Engineering Engine", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Generate & Review", "Debug", "Refactor", "Unit Tests", "API / DB Design").forEach { t ->
                            FilterChip(selected = codeTask == t, onClick = { codeTask = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(
                        value = codeLang,
                        onValueChange = { codeLang = it },
                        label = { Text("Stack / Language") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it },
                        label = { Text("Specification or Code Snippet") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("coding_spec_input")
                    )
                    Button(
                        onClick = { viewModel.runCodingAssistant(codeTask, codeLang, codeInput) },
                        enabled = !codingLoading && codeInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_coding_agent_button")
                    ) {
                        if (codingLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Execute Coding Agent")
                    }
                    if (codingOutput.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = codingOutput,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Project & Agent Task Manager
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Project & Multi-Agent Task Queue", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newTaskTitle,
                            onValueChange = { newTaskTitle = it },
                            placeholder = { Text("Assign task to ${newTaskAgent.displayName.removeSuffix(" Agent")}...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("new_task_input")
                        )
                        Button(
                            onClick = {
                                viewModel.addTask(newTaskTitle, "Assigned via Studio", TaskPriority.MEDIUM, newTaskAgent, "Workspace")
                                newTaskTitle = ""
                            },
                            enabled = newTaskTitle.isNotBlank(),
                            modifier = Modifier.height(52.dp).testTag("add_task_button")
                        ) {
                            Icon(Icons.Default.AddTask, contentDescription = "Add task")
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AgentRole.COORDINATOR, AgentRole.CODING, AgentRole.RESEARCH, AgentRole.TESTING, AgentRole.DATA_ANALYSIS).forEach { a ->
                            FilterChip(selected = newTaskAgent == a, onClick = { newTaskAgent = a }, label = { Text(a.displayName.removeSuffix(" Agent")) })
                        }
                    }
                }
            }
        }

        when (val state = cloudTasks) {
            is CloudUiState.Success -> {
                items(state.data, key = { it.id }) { task ->
                    val status = TaskStatus.fromRaw(task.status)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${task.assignedAgent} • ${status.label} • ${task.priority}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!status.isTerminal) {
                                OutlinedButton(
                                    onClick = { viewModel.updateTaskStatus(task, TaskStatus.COMPLETED) },
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Complete task", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
            is CloudUiState.Error -> item {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            CloudUiState.Loading -> Unit
        }

        // Visual Workflow Builder
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Visual Workflow Builder & Automation", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = wfName, onValueChange = { wfName = it }, label = { Text("Workflow Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = wfSteps, onValueChange = { wfSteps = it }, label = { Text("Pipeline Nodes (NodeA -> NodeB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Require Owner Approval Before Run", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = wfApproval, onCheckedChange = { wfApproval = it })
                    }
                    Button(
                        onClick = {
                            viewModel.addWorkflow(wfName, "Owner automation pipeline", TriggerType.MANUAL, wfSteps, wfApproval)
                            wfName = ""
                        },
                        enabled = wfName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Create Workflow Node Pipeline") }
                }
            }
        }

        if (cloudWorkflows is CloudUiState.Success) {
            items((cloudWorkflows as CloudUiState.Success).data, key = { it.id }) { wf ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wf.name, style = MaterialTheme.typography.titleSmall)
                            Text(wf.stepsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { viewModel.executeWorkflow(wf) }, enabled = wf.enabled, modifier = Modifier.height(42.dp)) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Run workflow", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Run")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MathAndDataScienceTab(viewModel: BotulinumViewModel) {
    val context = LocalContext.current
    val mathResult by viewModel.sandboxMathResult.collectAsStateWithLifecycle()
    val dataSummary by viewModel.dataScienceSummary.collectAsStateWithLifecycle()
    val matrixProbResult by viewModel.matrixProbResult.collectAsStateWithLifecycle()

    var exprInput by remember { mutableStateOf("(3*x^2 + sin(x))") }
    var derivAtX by remember { mutableStateOf("2.0") }
    var seriesInput by remember { mutableStateOf("14.2, 18.5, 21.0, 19.8, 25.4, 29.1, 33.6") }
    var matA by remember { mutableStateOf("4") }
    var matB by remember { mutableStateOf("7") }
    var matC by remember { mutableStateOf("2") }
    var matD by remember { mutableStateOf("6") }
    var zInput by remember { mutableStateOf("1.96") }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Deterministic Math & Calculus Sandbox", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Executes purely offline in Play-Policy compliant Kotlin sandbox (no dynamic .dex loading).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exprInput,
                        onValueChange = { exprInput = it },
                        label = { Text("Expression (supports +, -, *, /, ^, sqrt, sin, cos, tan, ln, exp, pi, x)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sandbox_expr_input")
                    )
                    OutlinedTextField(
                        value = derivAtX,
                        onValueChange = { derivAtX = it },
                        label = { Text("Evaluate at x = (optional for d/dx)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.evaluateSandboxMath(exprInput, derivAtX) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_math_sandbox_button")
                    ) { Text("Compute Expression & Derivative") }

                    if (mathResult.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(mathResult, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data Science & Linear Regression Engine", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = seriesInput,
                        onValueChange = { seriesInput = it },
                        label = { Text("Numeric CSV / Time Series") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("data_series_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.analyzeDataSeries(seriesInput) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("analyze_series_button")
                        ) { Text("Analyze & Fit Trend") }
                        OutlinedButton(
                            onClick = {
                                val csv = "index,value\n" + seriesInput.split(Regex("[,\\s;\\n]+"))
                                    .filter { it.isNotBlank() }
                                    .mapIndexed { idx, v -> "$idx,$v" }
                                    .joinToString("\n")
                                viewModel.exportCsvSpreadsheet(context, "botulinum_series", csv)
                            },
                            modifier = Modifier.height(48.dp).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Export CSV", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("CSV")
                        }
                    }

                    dataSummary?.let { s ->
                        Text(
                            text = String.format(
                                Locale.US,
                                "n=%d  |  Mean=%.3f  |  Median=%.3f  |  StdDev=%.3f\nMin=%.3f  |  Max=%.3f  |  OLS Slope=%.4f",
                                s.count, s.mean, s.median, s.stdDev, s.min, s.max, s.linearSlope
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .padding(top = 8.dp)
                        ) {
                            val vals = s.values
                            val minV = s.min
                            val range = (s.max - minV).coerceAtLeast(1e-6)
                            val stepX = size.width / (vals.size - 1).coerceAtLeast(1)
                            val pts = vals.mapIndexed { i, v ->
                                val x = i * stepX
                                val y = size.height - (((v - minV) / range).toFloat() * (size.height * 0.85f) + 8f)
                                Offset(x, y)
                            }
                            for (i in 1 until pts.size) {
                                drawLine(primaryColor, pts[i - 1], pts[i], strokeWidth = 4f)
                            }
                            pts.forEach { drawCircle(secondaryColor, radius = 6f, center = it) }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Linear Algebra (2x2 Matrix) & Probability CDF", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = matA, onValueChange = { matA = it }, label = { Text("a") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = matB, onValueChange = { matB = it }, label = { Text("b") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = matC, onValueChange = { matC = it }, label = { Text("c") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = matD, onValueChange = { matD = it }, label = { Text("d") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = zInput, onValueChange = { zInput = it }, label = { Text("Standard Normal Z-Score") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.evaluateMatrixAndProbability(matA, matB, matC, matD, zInput) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Compute Determinant, Inverse & Φ(z)") }
                    if (matrixProbResult.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.background, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(matrixProbResult, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocsSlidesFormsTab(viewModel: BotulinumViewModel) {
    val context = LocalContext.current
    val draftContent by viewModel.docDraftContent.collectAsStateWithLifecycle()
    val loading by viewModel.docDraftLoading.collectAsStateWithLifecycle()

    var kind by remember { mutableStateOf(ProductivityArtifactKind.DOCUMENT_REPORT) }
    var docTitle by remember { mutableStateOf("Quarterly AI Architecture & Security Review") }
    var docBrief by remember { mutableStateOf("Summarize single-owner security posture, hybrid RAG readiness, and hardware optimizations.") }
    var emailRecipient by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Documents, Slides, Email & Forms Studio", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Create structured PDF reports, slide outlines, forms/surveys, or owner-approved email drafts. Native multi-page PDF exports directly via Android PdfDocument.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProductivityArtifactKind.entries.forEach { item ->
                            FilterChip(
                                selected = kind == item,
                                onClick = { kind = item },
                                label = { Text(item.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = docTitle,
                        onValueChange = { docTitle = it },
                        label = { Text("Title / Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("doc_title_input")
                    )
                    if (kind == ProductivityArtifactKind.EMAIL_DRAFT) {
                        OutlinedTextField(
                            value = emailRecipient,
                            onValueChange = { emailRecipient = it },
                            label = { Text("Recipient Email (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = docBrief,
                        onValueChange = { docBrief = it },
                        label = { Text("Brief / Requirements") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.generateProductivityDraft(kind, docTitle, docBrief) },
                        enabled = !loading && (docTitle.isNotBlank() || docBrief.isNotBlank()),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_doc_draft_button")
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Generate ${kind.label}")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { viewModel.updateDocDraftManual(it) },
                        label = { Text("Editable Document / Slide / Form / Email Body") },
                        minLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("doc_body_editor")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.exportPdfDocument(context, docTitle, draftContent) },
                            enabled = draftContent.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Export PDF", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Export PDF")
                        }
                        if (kind == ProductivityArtifactKind.EMAIL_DRAFT) {
                            OutlinedButton(
                                onClick = { viewModel.requestSendEmailDraft(context, emailRecipient, docTitle, draftContent) },
                                enabled = draftContent.isNotBlank(),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("send_email_gate_button")
                            ) {
                                Icon(Icons.Default.Email, contentDescription = "Send with Approval", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Send (Gate)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreativeMediaTab(viewModel: BotulinumViewModel) {
    val context = LocalContext.current
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("Isometric obsidian neural command center with cyan circuits") }
    var editSource by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            editSource = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
            }.getOrNull()
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Image Studio (Nano Banana 2.1)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Runtime text-to-image & image editing via gemini-nano-banana-2.1 (requires Firebase Blaze billing; video & music synthesis are in Phase 5 roadmap).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Image Prompt or Edit Instruction") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("image_gen_prompt")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text(if (editSource == null) "Pick Base Image" else "Base Image Ready") }
                        Button(
                            onClick = { viewModel.generateCreativeImage(prompt, editSource) },
                            enabled = prompt.isNotBlank() && imageGenState !is ImageGenState.Loading,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("generate_image_button")
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Synthesize")
                        }
                    }

                    when (val state = imageGenState) {
                        ImageGenState.Idle -> Text("Enter a prompt and tap Synthesize.", style = MaterialTheme.typography.bodySmall)
                        ImageGenState.Loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Generating image with Nano Banana 2.1 (may take 30-60s)...", style = MaterialTheme.typography.bodySmall)
                        }
                        is ImageGenState.Success -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Image(
                                bitmap = state.bitmap.asImageBitmap(),
                                contentDescription = state.prompt,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            OutlinedButton(
                                onClick = { viewModel.exportGeneratedImagePng(context, "botulinum_art", state.bitmap) },
                                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("export_png_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Export PNG", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Export / Share PNG Image")
                            }
                        }
                        is ImageGenState.Error -> Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(state.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorQuizTab(viewModel: BotulinumViewModel) {
    val quiz by viewModel.quizQuestion.collectAsStateWithLifecycle()
    val loading by viewModel.quizLoading.collectAsStateWithLifecycle()
    val learningPlan by viewModel.learningPlanText.collectAsStateWithLifecycle()
    val planLoading by viewModel.learningPlanLoading.collectAsStateWithLifecycle()
    val answered by viewModel.tutorTotalAnswered.collectAsStateWithLifecycle()
    val correct by viewModel.tutorTotalCorrect.collectAsStateWithLifecycle()

    var topic by remember { mutableStateOf("Zero-Trust Cryptography & RAG Architecture") }
    var level by remember { mutableStateOf("Intermediate") }
    var pickedIndex by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Personal AI Tutor & Learning Lab", style = MaterialTheme.typography.titleMedium)
                        Text("Score: $correct / $answered", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Study Subject or Skill") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = level,
                        onValueChange = { level = it },
                        label = { Text("Level (Beginner / Intermediate / Advanced)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pickedIndex = null
                                viewModel.generateStudyQuiz(topic)
                            },
                            enabled = !loading && topic.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Quiz Question")
                        }
                        OutlinedButton(
                            onClick = { viewModel.generateTutorLearningPlan(topic, level) },
                            enabled = !planLoading && topic.isNotBlank(),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            if (planLoading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Study Plan")
                        }
                    }
                }
            }
        }

        if (learningPlan.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Personalized Learning & Revision Plan", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(learningPlan, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        quiz?.let { q ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(q.question, style = MaterialTheme.typography.titleSmall)
                        q.options.forEachIndexed { idx, opt ->
                            val isSelected = pickedIndex == idx
                            val isCorrect = idx == q.correctIndex
                            val borderColor = when {
                                pickedIndex == null -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                isCorrect -> MaterialTheme.colorScheme.secondary
                                isSelected -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            }
                            Surface(
                                onClick = {
                                    if (pickedIndex == null) {
                                        pickedIndex = idx
                                        viewModel.recordTutorAnswer(idx == q.correctIndex)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.background,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                            ) {
                                Text("${'A' + idx}. $opt", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                            }
                        }
                        if (pickedIndex != null) {
                            Text(
                                text = if (pickedIndex == q.correctIndex) "Correct! ${q.explanation}" else "Incorrect. ${q.explanation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pickedIndex == q.correctIndex) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
