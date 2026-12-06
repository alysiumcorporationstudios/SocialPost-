package app.socialpost.android.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.SouthAfricaConstants
import app.socialpost.android.core.designsystem.AvatarCircle
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.SocialPostLogoMark
import app.socialpost.android.data.local.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onManageSocialLinks: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenBlocked: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    LaunchedEffect(state.signedOutOrDeleted) {
        if (state.signedOutOrDeleted) onSignedOut()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Appearance", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            SettingsNavRow("Edit Profile", Icons.Outlined.Edit, onEditProfile)
            SettingsNavRow("Social Links Manager", Icons.Outlined.Link, onManageSocialLinks)
            SettingsNavRow("Creator Analytics", Icons.Outlined.Analytics, onOpenAnalytics)
            SettingsNavRow("Saved Bookmarks", Icons.Outlined.BookmarkBorder, onOpenBookmarks)
            SettingsNavRow("Privacy & POPIA Controls", Icons.Outlined.Lock, onOpenPrivacy)
            SettingsNavRow("Blocked Accounts", Icons.Outlined.Block, onOpenBlocked)
            SettingsNavRow("Help, Support & Guidelines", Icons.AutoMirrored.Outlined.HelpOutline, onOpenHelp)
            SettingsNavRow("About SocialPost", Icons.Outlined.Info, onOpenAbout)

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = viewModel::signOut,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_signout_button")
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun SettingsNavRow(title: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        ListItem(
            headlineContent = { Text(title) },
            leadingContent = { Icon(icon, contentDescription = null) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    onBack: () -> Unit,
    onAccountDeleted: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var confirmUsername by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.loadPrivacyProfile() }
    LaunchedEffect(state.signedOutOrDeleted) { if (state.signedOutOrDeleted) onAccountDeleted() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & POPIA") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.profile?.let { prof ->
                Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Public Profile", style = MaterialTheme.typography.titleSmall)
                                Text("Allow everyone on SocialPost to view and discover your profile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prof.isPublic,
                                onCheckedChange = { viewModel.updatePrivacy(it, prof.isMinorSafeMode) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Age-Appropriate Safe Mode", style = MaterialTheme.typography.titleSmall)
                                Text("Applies stricter filtering for sensitive or adult-oriented content.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prof.isMinorSafeMode,
                                onCheckedChange = { viewModel.updatePrivacy(prof.isPublic, it) }
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = viewModel::requestDataExport,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Request POPIA Personal Data Export")
            }

            state.statusMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
            }
            state.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().testTag("delete_account_button")
            ) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Delete Account Permanently")
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete SocialPost Account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This permanently deletes your profile, posts, media, and links. Type your username to confirm:")
                    OutlinedTextField(
                        value = confirmUsername,
                        onValueChange = { confirmUsername = it },
                        label = { Text(state.profile?.username ?: "username") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteAccount(confirmUsername)
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedAccountsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadBlockedUsers() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Blocked Accounts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.blockedUsers.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyStateView(
                    icon = Icons.Outlined.Shield,
                    title = "No blocked accounts",
                    subtitle = "Accounts you block will not see your profile or appear in your feeds."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.blockedUsers, key = { it.id }) { u ->
                    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarCircle(u.avatarUrl, u.displayName.ifBlank { u.username })
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(u.displayName.ifBlank { "@${u.username}" }, style = MaterialTheme.typography.titleSmall)
                                Text("@${u.username}", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(onClick = { viewModel.unblockUser(u.id) }) { Text("Unblock") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportContentScreen(
    targetType: String,
    targetId: String,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedReason by remember { mutableStateOf("spam") }
    var details by remember { mutableStateOf("") }
    var involvesMinor by remember { mutableStateOf(false) }

    LaunchedEffect(state.reportSubmittedId) {
        if (!state.reportSubmittedId.isNullOrBlank()) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Report ${targetType.replaceFirstChar { it.uppercase() }}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Select a reason", style = MaterialTheme.typography.titleMedium)
            SouthAfricaConstants.reportReasons.forEach { (value, label) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        selectedReason = value
                        if (value == "minor_safety") involvesMinor = true
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selectedReason == value, onClick = {
                        selectedReason = value
                        if (value == "minor_safety") involvesMinor = true
                    })
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = involvesMinor, onCheckedChange = { involvesMinor = it })
                Text(
                    "This report involves the safety of a minor (escalates immediately with urgent priority).",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = details,
                onValueChange = { details = it },
                label = { Text("Additional details (optional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Button(
                onClick = { viewModel.submitReport(targetType, targetId, selectedReason, details, involvesMinor) },
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_report_button")
            ) {
                Text(if (state.isLoading) "Submitting..." else "Submit Report")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpAndSupportScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Help & Legal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            InfoSection(
                title = "POPIA Privacy Notice (South Africa)",
                body = "SocialPost only collects information necessary to run your creator profile, authenticate your session, and deliver discovery features. You may toggle profile visibility, request a personal data export, or permanently delete your account at any time in Privacy & POPIA settings."
            )
            InfoSection(
                title = "Community Guidelines & Safety",
                body = "Harassment, hate speech, impersonation, spam link farming, scams, and any content endangering minors are strictly prohibited. Reports involving minors are escalated with urgent priority."
            )
            InfoSection(
                title = "Terms of Service",
                body = "External social links must use valid https:// or http:// URLs. Creators remain responsible for external content they link to. SocialPost reports outbound link clicks made on SocialPost and never fabricates external follower counts."
            )
            InfoSection(
                title = "Support Contact",
                body = "Need assistance with verification, moderation appeals, or account safety? Reach Alysium Corp Studios support at support@socialpost.app."
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSocialPostScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About SocialPost") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SocialPostLogoMark(size = 76.dp)
            Spacer(Modifier.height(16.dp))
            Text("SocialPost", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Get Seen. Get Discovered.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(
                "Built by Alysium Corp Studios for creators, influencers, businesses, and everyday voices in South Africa and worldwide.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Text("Version 1.0.0", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun InfoSection(title: String, body: String) {
    Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
