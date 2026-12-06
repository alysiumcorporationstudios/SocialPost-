package app.socialpost.android.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.SouthAfricaConstants
import app.socialpost.android.core.designsystem.AccountTypeBadge
import app.socialpost.android.core.designsystem.AvatarCircle
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.PostCard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.loadProfile(null) }

    val prof = state.profile
    var username by remember(prof?.id) { mutableStateOf(prof?.username ?: "") }
    var displayName by remember(prof?.id) { mutableStateOf(prof?.displayName ?: "") }
    var bio by remember(prof?.id) { mutableStateOf(prof?.bio ?: "") }
    var accountType by remember(prof?.id) { mutableStateOf(prof?.accountType ?: "personal") }
    var country by remember(prof?.id) { mutableStateOf(prof?.country ?: "South Africa") }
    var province by remember(prof?.id) { mutableStateOf(prof?.province ?: "") }
    var isPublic by remember(prof?.id) { mutableStateOf(prof?.isPublic ?: true) }
    var isMinorSafe by remember(prof?.id) { mutableStateOf(prof?.isMinorSafeMode ?: false) }
    var avatarBytes by remember { mutableStateOf<ByteArray?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            avatarBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Profile") },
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
            OutlinedButton(
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            ) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (avatarBytes != null) "New Avatar Ready" else "Change Profile Photo")
            }

            OutlinedTextField(value = username, onValueChange = { username = it.lowercase() }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, minLines = 3, modifier = Modifier.fillMaxWidth())

            Text("Account Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SouthAfricaConstants.accountTypes.forEach { (v, l) ->
                    FilterChip(selected = accountType == v, onClick = { accountType = v }, label = { Text(l) })
                }
            }

            OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = province, onValueChange = { province = it }, label = { Text("Province / Region") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Public Profile", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = isPublic, onCheckedChange = { isPublic = it })
            }

            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Button(
                onClick = {
                    viewModel.updateProfile(username, displayName, bio, accountType, country, province, isPublic, isMinorSafe, avatarBytes, onBack)
                },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_profile_button")
            ) {
                Text(if (state.isSaving) "Saving..." else "Save Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialLinksManagerScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var platform by remember { mutableStateOf("tiktok") }
    var platformMenu by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var customLabel by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.loadProfile(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Social Links Manager") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Social Link", style = MaterialTheme.typography.titleMedium)
                        ExposedDropdownMenuBox(expanded = platformMenu, onExpandedChange = { platformMenu = !platformMenu }) {
                            OutlinedTextField(
                                value = SouthAfricaConstants.socialPlatforms.firstOrNull { it.first == platform }?.second ?: platform,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Platform") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = platformMenu) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = platformMenu, onDismissRequest = { platformMenu = false }) {
                                SouthAfricaConstants.socialPlatforms.forEach { (v, l) ->
                                    DropdownMenuItem(text = { Text(l) }, onClick = { platform = v; platformMenu = false })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Profile or Channel URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("social_link_url_input")
                        )
                        OutlinedTextField(
                            value = customLabel,
                            onValueChange = { customLabel = it },
                            label = { Text("Optional Display Label") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        Button(
                            onClick = {
                                viewModel.upsertSocialLink(null, platform, url, customLabel.ifBlank { null }, state.socialLinks.size, true)
                                url = ""
                                customLabel = ""
                            },
                            enabled = !state.isSaving,
                            modifier = Modifier.fillMaxWidth().testTag("add_social_link_submit")
                        ) {
                            Text("Save Social Link")
                        }
                    }
                }
            }

            itemsIndexed(state.socialLinks, key = { _, link -> link.id }) { index, link ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(link.platform.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(link.customLabel ?: link.url, style = MaterialTheme.typography.bodyMedium)
                            Text("${link.clicksCount} SocialPost clicks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = link.isActive,
                            onCheckedChange = { active ->
                                viewModel.upsertSocialLink(link.id, link.platform, link.url, link.customLabel, link.displayOrder, active)
                            }
                        )
                        IconButton(onClick = { viewModel.moveLinkOrder(index, -1) }, enabled = index > 0) {
                            Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(onClick = { viewModel.moveLinkOrder(index, 1) }, enabled = index < state.socialLinks.lastIndex) {
                            Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(onClick = { viewModel.deleteSocialLink(link.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete link")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowersListScreen(
    userId: String,
    isFollowersTab: Boolean,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val users = if (isFollowersTab) state.followers else state.following

    LaunchedEffect(userId, isFollowersTab) {
        if (isFollowersTab) viewModel.loadFollowers(userId) else viewModel.loadFollowing(userId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isFollowersTab) "Followers" else "Following") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
            }
        } else if (users.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyStateView(
                    icon = Icons.Outlined.PeopleOutline,
                    title = if (isFollowersTab) "No followers yet" else "Not following anyone yet",
                    subtitle = "Connect with creators across SocialPost to grow your network."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(users, key = { it.id }) { u ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenProfile(u.id) },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarCircle(u.avatarUrl, u.displayName.ifBlank { u.username })
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.displayName.ifBlank { "@${u.username}" }, style = MaterialTheme.typography.titleSmall)
                                Text("@${u.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            AccountTypeBadge(u.accountType)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    onBack: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.loadBookmarks() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved Bookmarks") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Column(
                Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) { CircularProgressIndicator() }

            state.bookmarkedPosts.isEmpty() -> Column(Modifier.padding(padding)) {
                EmptyStateView(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = "No bookmarks yet",
                    subtitle = "Save promotional or social posts from the feed to revisit them later."
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.bookmarkedPosts, key = { it.id }) { post ->
                    PostCard(
                        post = post,
                        onPostClick = { onOpenPostDetails(post.id) },
                        onAuthorClick = { onOpenProfile(post.authorId) },
                        onLikeClick = {},
                        onDislikeClick = {},
                        onCommentClick = { onOpenPostDetails(post.id) },
                        onBookmarkClick = {},
                        onShareClick = {},
                        onExternalLinkClick = {}
                    )
                }
            }
        }
    }
}
