package app.socialpost.android.feature.profile

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.core.designsystem.AccountTypeBadge
import app.socialpost.android.core.designsystem.AvatarCircle
import app.socialpost.android.core.designsystem.EmeraldSignal
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.ErrorStateView
import app.socialpost.android.core.designsystem.PostCard
import app.socialpost.android.core.designsystem.SocialPostBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userId: String?,
    showBottomBar: Boolean,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onManageSocialLinks: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFollowers: (String) -> Unit,
    onOpenFollowing: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onReportProfile: (String, String) -> Unit,
    onSelectHome: () -> Unit,
    onSelectDiscover: () -> Unit,
    onSelectCreate: () -> Unit,
    onSelectNotifications: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(userId) {
        viewModel.loadProfile(userId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.profile?.let { "@${it.username}" } ?: "Profile") },
                navigationIcon = {
                    if (!showBottomBar) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (state.isOwnProfile) {
                        IconButton(onClick = onOpenAnalytics, modifier = Modifier.testTag("profile_analytics_button")) {
                            Icon(Icons.Outlined.Analytics, contentDescription = "Creator Analytics")
                        }
                        IconButton(onClick = onOpenBookmarks, modifier = Modifier.testTag("profile_bookmarks_button")) {
                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Bookmarks")
                        }
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_button")) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    } else if (state.profile != null) {
                        IconButton(onClick = { viewModel.blockUser(state.profile!!.id) }) {
                            Icon(Icons.Outlined.Block, contentDescription = "Block user")
                        }
                        IconButton(onClick = { onReportProfile("profile", state.profile!!.id) }) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report user")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                SocialPostBottomBar(
                    currentTab = "profile",
                    unreadNotifications = 0,
                    onSelectHome = onSelectHome,
                    onSelectDiscover = onSelectDiscover,
                    onSelectCreate = onSelectCreate,
                    onSelectNotifications = onSelectNotifications,
                    onSelectProfile = {}
                )
            }
        }
    ) { padding ->
        when {
            state.isLoading && state.profile == null -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator() }
            }

            state.errorMessage != null && state.profile == null -> {
                Column(modifier = Modifier.padding(padding)) {
                    ErrorStateView(message = state.errorMessage!!, onRetry = { viewModel.loadProfile(userId) })
                }
            }

            state.profile != null -> {
                val prof = state.profile!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarCircle(
                                        imageUrl = prof.avatarUrl,
                                        displayName = prof.displayName.ifBlank { prof.username },
                                        size = 68.dp
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = prof.displayName.ifBlank { "@${prof.username}" },
                                                style = MaterialTheme.typography.titleLarge
                                            )
                                            if (prof.isVerified) {
                                                Spacer(Modifier.width(4.dp))
                                                Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = EmeraldSignal, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Text(
                                            text = prof.publicProfileUrl,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        AccountTypeBadge(prof.accountType)
                                    }
                                }

                                if (prof.bio.isNotBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(prof.bio, style = MaterialTheme.typography.bodyMedium)
                                }

                                if (prof.country.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = listOf(prof.province, prof.country).filter { it.isNotBlank() }.joinToString(", "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    StatCol("Posts", prof.postsCount.toString()) {}
                                    StatCol("Followers", prof.followersCount.toString()) { onOpenFollowers(prof.id) }
                                    StatCol("Following", prof.followingCount.toString()) { onOpenFollowing(prof.id) }
                                }

                                Spacer(Modifier.height(14.dp))
                                if (state.isOwnProfile) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(
                                            onClick = onEditProfile,
                                            modifier = Modifier.weight(1f).testTag("edit_profile_button")
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Edit Profile")
                                        }
                                        Button(
                                            onClick = onManageSocialLinks,
                                            modifier = Modifier.weight(1f).testTag("manage_links_button")
                                        ) {
                                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Social Links")
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = viewModel::toggleFollow,
                                        modifier = Modifier.fillMaxWidth().testTag("follow_toggle_button")
                                    ) {
                                        Text(if (prof.isFollowing) "Following" else "Follow")
                                    }
                                }
                            }
                        }
                    }

                    // External social links
                    if (state.socialLinks.isNotEmpty()) {
                        item {
                            Text("Connected Social Accounts", style = MaterialTheme.typography.titleMedium)
                        }
                        items(state.socialLinks.filter { it.isActive }, key = { it.id }) { link ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (UrlValidator.validateExternalUrl(link.url) == null) {
                                            viewModel.trackProfileLinkClick(link)
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                        }
                                    },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = link.platform.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.width(86.dp)
                                    )
                                    Text(
                                        text = link.customLabel?.takeIf { it.isNotBlank() } ?: link.url,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open external social link", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    item { Text("Posts", style = MaterialTheme.typography.titleMedium) }
                    if (state.posts.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.PostAdd,
                                title = "No posts published yet",
                                subtitle = if (state.isOwnProfile) "Create a promotional or social post to get discovered." else "This creator hasn't published posts yet.",
                                actionLabel = if (state.isOwnProfile) "Create Post" else null,
                                onAction = if (state.isOwnProfile) onSelectCreate else null
                            )
                        }
                    } else {
                        items(state.posts, key = { it.id }) { post ->
                            PostCard(
                                post = post,
                                onPostClick = { onOpenPostDetails(post.id) },
                                onAuthorClick = {},
                                onLikeClick = {},
                                onDislikeClick = {},
                                onCommentClick = { onOpenComments(post.id) },
                                onBookmarkClick = {},
                                onShareClick = {},
                                onExternalLinkClick = { link ->
                                    if (UrlValidator.validateExternalUrl(link.url) == null) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCol(label: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
