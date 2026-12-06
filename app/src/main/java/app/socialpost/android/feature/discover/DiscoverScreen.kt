package app.socialpost.android.feature.discover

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.designsystem.AccountTypeBadge
import app.socialpost.android.core.designsystem.AvatarCircle
import app.socialpost.android.core.designsystem.EmeraldSignal
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.ErrorStateView
import app.socialpost.android.core.designsystem.SkeletonPostCard
import app.socialpost.android.core.designsystem.SocialPostBottomBar
import app.socialpost.android.core.designsystem.SupabaseSetupBanner
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.UserProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    onOpenSearch: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onSelectHome: () -> Unit,
    onSelectCreate: () -> Unit,
    onSelectNotifications: () -> Unit,
    onSelectMyProfile: () -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Discover") },
                actions = {
                    IconButton(onClick = { onOpenSearch("") }, modifier = Modifier.testTag("discover_search_button")) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search creators and posts")
                    }
                }
            )
        },
        bottomBar = {
            SocialPostBottomBar(
                currentTab = "discover",
                unreadNotifications = 0,
                onSelectHome = onSelectHome,
                onSelectDiscover = {},
                onSelectCreate = onSelectCreate,
                onSelectNotifications = onSelectNotifications,
                onSelectProfile = onSelectMyProfile
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = viewModel::loadDiscover,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                !state.isConfigured -> {
                    Column(Modifier.padding(16.dp)) { SupabaseSetupBanner() }
                }
                state.isLoading && state.bundle.categories.isEmpty() -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(3) { SkeletonPostCard() }
                    }
                }
                state.errorMessage != null && state.bundle.categories.isEmpty() -> {
                    ErrorStateView(message = state.errorMessage!!, onRetry = viewModel::loadDiscover)
                }
                else -> {
                    val b = state.bundle
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Search prompt card
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clickable { onOpenSearch("") }
                                    .testTag("discover_search_bar"),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "Search creators, @usernames, #hashtags, businesses...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Categories
                        if (b.categories.isNotEmpty()) {
                            item {
                                Column {
                                    SectionHeader("Browse Categories")
                                    Spacer(Modifier.height(8.dp))
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(b.categories, key = { it.id }) { cat ->
                                            AssistChip(
                                                onClick = { onOpenSearch(cat.slug) },
                                                label = { Text(cat.name) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // New Creators (Fair Discovery Boost)
                        if (b.newCreators.isNotEmpty()) {
                            item {
                                CreatorCarouselSection(
                                    title = "New Creators to Watch",
                                    creators = b.newCreators,
                                    onCreatorClick = onOpenProfile
                                )
                            }
                        }

                        // Rising Creators
                        if (b.risingCreators.isNotEmpty()) {
                            item {
                                CreatorCarouselSection(
                                    title = "Rising Creators",
                                    creators = b.risingCreators,
                                    onCreatorClick = onOpenProfile
                                )
                            }
                        }

                        // Trending Creators
                        if (b.trendingCreators.isNotEmpty()) {
                            item {
                                CreatorCarouselSection(
                                    title = "Trending Creators & Brands",
                                    creators = b.trendingCreators,
                                    onCreatorClick = onOpenProfile
                                )
                            }
                        }

                        // Promotional Posts
                        if (b.promotionalPosts.isNotEmpty()) {
                            item { SectionHeader("Featured Promotions") }
                            items(b.promotionalPosts, key = { "promo_${it.id}" }) { post ->
                                DiscoverPostRow(post = post, onClick = { onOpenPostDetails(post.id) })
                            }
                        }

                        // Popular Posts
                        if (b.popularPosts.isNotEmpty()) {
                            item { SectionHeader("Popular Posts") }
                            items(b.popularPosts, key = { "pop_${it.id}" }) { post ->
                                DiscoverPostRow(post = post, onClick = { onOpenPostDetails(post.id) })
                            }
                        }

                        if (b.newCreators.isEmpty() && b.trendingCreators.isEmpty() && b.popularPosts.isEmpty()) {
                            item {
                                EmptyStateView(
                                    icon = Icons.Outlined.Explore,
                                    title = "Discovery is warming up",
                                    subtitle = "Publish a post or invite creators to see trending profiles here."
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun CreatorCarouselSection(
    title: String,
    creators: List<UserProfile>,
    onCreatorClick: (String) -> Unit
) {
    Column {
        SectionHeader(title)
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(creators, key = { it.id }) { creator ->
                Card(
                    modifier = Modifier
                        .width(176.dp)
                        .clickable { onCreatorClick(creator.id) },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        AvatarCircle(
                            imageUrl = creator.avatarUrl,
                            displayName = creator.displayName.ifBlank { creator.username },
                            size = 48.dp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = creator.displayName.ifBlank { "@${creator.username}" },
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (creator.isVerified) {
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Filled.Verified, contentDescription = "Verified", tint = EmeraldSignal, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = "@${creator.username}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        AccountTypeBadge(creator.accountType)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${creator.followersCount} followers",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverPostRow(post: Post, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "@${post.authorUsername}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                if (post.postType == "promotional") {
                    Icon(Icons.Filled.Campaign, contentDescription = "Promo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
            }
            if (!post.title.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(post.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Text(post.content, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(
                "${post.likeCount} likes • ${post.commentCount} comments • ${post.viewCount} views",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
