package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.PlatformPreferences
import com.example.data.local.PreferencesStore
import com.example.data.model.IntelligenceMode
import com.example.domain.WorkspaceRoute
import com.example.security.OwnerAccessDecision
import com.example.security.OwnerAccessPolicy
import com.example.security.authStateFlow
import com.example.security.configureAppCheck
import com.example.security.signOut
import com.example.ui.BotulinumViewModel
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.CommandCenterScreen
import com.example.ui.screens.MemoryKnowledgeScreen
import com.example.ui.screens.RoadmapAcceptanceScreen
import com.example.ui.screens.StudioWorkspaceScreen
import com.example.ui.screens.SystemSecurityScreen
import com.example.ui.screens.UnauthorizedOwnerLockScreen
import com.example.ui.screens.VaultTransitionScreen
import com.example.ui.theme.BotulinumTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val prefsStore = remember(context) { PreferencesStore(context.applicationContext) }
            val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val credentialManager = remember(context) { CredentialManager.create(context) }
            var suppressAutoSignIn by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(currentUser?.uid) {
                if (currentUser != null) {
                    suppressAutoSignIn = false
                }
            }

            val activePrefs = prefs ?: PlatformPreferences()

            BotulinumTheme(
                darkTheme = activePrefs.darkTheme,
                highContrast = activePrefs.highContrast,
                textScale = activePrefs.textScale
            ) {
                when (val decision = OwnerAccessPolicy.evaluate(currentUser?.uid, currentUser?.email, prefs)) {
                    OwnerAccessDecision.LoadingPreferences -> {
                        VaultTransitionScreen("Verifying Owner Vault...")
                    }
                    OwnerAccessDecision.Unauthenticated -> {
                        AuthGateScreen(
                            allowAutoSignIn = !suppressAutoSignIn,
                            onAuthSuccess = { suppressAutoSignIn = false }
                        )
                    }
                    is OwnerAccessDecision.NeedsInitialBinding -> {
                        LaunchedEffect(decision.uid) {
                            prefsStore.bindOwnerIfUnbound(decision.uid, decision.email)
                        }
                        VaultTransitionScreen("Binding Single-Owner Device Lock...")
                    }
                    is OwnerAccessDecision.UnauthorizedBlocked -> {
                        UnauthorizedOwnerLockScreen(
                            boundEmail = decision.boundOwnerEmail,
                            attemptedEmail = decision.attemptedEmail,
                            onSignOut = {
                                suppressAutoSignIn = true
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                    is OwnerAccessDecision.AuthorizedOwner -> {
                        key(decision.uid) {
                            val vm: BotulinumViewModel = viewModel(
                                key = decision.uid,
                                factory = BotulinumViewModel.provideFactory(context, decision.uid)
                            )
                            BotulinumPlatformShell(
                                viewModel = vm,
                                onSignOut = {
                                    suppressAutoSignIn = true
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BotulinumPlatformShell(
    viewModel: BotulinumViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var currentRoute by rememberSaveable { mutableStateOf(WorkspaceRoute.COMMAND) }
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val pendingApproval by viewModel.pendingApproval.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val backupJson by viewModel.exportedBackupJson.collectAsStateWithLifecycle()

    BackHandler(enabled = currentRoute != WorkspaceRoute.COMMAND) {
        currentRoute = WorkspaceRoute.COMMAND
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        val modeColor = when (prefs.intelligenceMode) {
            IntelligenceMode.ONLINE -> MaterialTheme.colorScheme.primary
            IntelligenceMode.HYBRID -> MaterialTheme.colorScheme.secondary
            IntelligenceMode.OFFLINE -> MaterialTheme.colorScheme.tertiary
        }

        val navItems = WorkspaceRoute.entries

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.height(12.dp))
                    navItems.forEach { route ->
                        NavigationRailItem(
                            selected = currentRoute == route,
                            onClick = { currentRoute = route },
                            icon = { Icon(routeIcon(route), contentDescription = route.label) },
                            label = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "BOTULINUM SUPER AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${currentRoute.label} • ${if (telemetry.networkAvailable) "Cloud Ready" else "Air-Gapped"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        },
                        actions = {
                            Surface(
                                color = modeColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .border(1.dp, modeColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            ) {
                                Text(
                                    text = prefs.intelligenceMode.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = modeColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            navItems.forEach { route ->
                                NavigationBarItem(
                                    selected = currentRoute == route,
                                    onClick = { currentRoute = route },
                                    icon = { Icon(routeIcon(route), contentDescription = route.label) },
                                    label = {
                                        Text(
                                            text = when (route) {
                                                WorkspaceRoute.COMMAND -> "Command"
                                                WorkspaceRoute.MEMORY -> "Memory"
                                                WorkspaceRoute.STUDIO -> "Studio"
                                                WorkspaceRoute.SYSTEM -> "System"
                                                WorkspaceRoute.ROADMAP -> "95 Mods"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        statusBanner?.let { msg ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.clearBanner() },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Dismiss notification",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1040.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            when (currentRoute) {
                                WorkspaceRoute.COMMAND -> CommandCenterScreen(viewModel = viewModel)
                                WorkspaceRoute.MEMORY -> MemoryKnowledgeScreen(viewModel = viewModel)
                                WorkspaceRoute.STUDIO -> StudioWorkspaceScreen(viewModel = viewModel)
                                WorkspaceRoute.SYSTEM -> SystemSecurityScreen(
                                    viewModel = viewModel,
                                    onSignOut = onSignOut
                                )
                                WorkspaceRoute.ROADMAP -> RoadmapAcceptanceScreen(
                                    viewModel = viewModel,
                                    onNavigateWorkspace = { target -> currentRoute = target }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Global Owner Human-Approval Gate Dialog (Module 70)
    pendingApproval?.let { req ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissApproval() },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RISK LEVEL: ${req.riskLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (req.riskLevel in listOf("HIGH", "CRITICAL")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                    )
                    Text(req.title)
                }
            },
            text = { Text(req.description) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissApproval()
                        req.onConfirm()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (req.riskLevel in listOf("HIGH", "CRITICAL")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("approval_confirm_button")
                ) {
                    Text("Approve & Execute")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissApproval() },
                    modifier = Modifier.testTag("approval_reject_button")
                ) {
                    Text("Reject")
                }
            }
        )
    }

    // JSON Backup Preview & Share Dialog
    backupJson?.let { json ->
        AlertDialog(
            onDismissRequest = { viewModel.clearBackupPreview() },
            title = { Text("Owner Memory & Knowledge Backup") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(json.take(12_000), style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "BOTULINUM SUPER AI Owner Backup")
                        putExtra(Intent.EXTRA_TEXT, json)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export Owner Backup JSON"))
                }) {
                    Icon(Icons.Default.Share, contentDescription = "Share JSON", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Share / Save")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.clearBackupPreview() }) {
                    Text("Close")
                }
            }
        )
    }
}

private fun routeIcon(route: WorkspaceRoute): ImageVector = when (route) {
    WorkspaceRoute.COMMAND -> Icons.Default.Hub
    WorkspaceRoute.MEMORY -> Icons.Default.Memory
    WorkspaceRoute.STUDIO -> Icons.Default.Code
    WorkspaceRoute.SYSTEM -> Icons.Default.Security
    WorkspaceRoute.ROADMAP -> Icons.AutoMirrored.Filled.FactCheck
}
