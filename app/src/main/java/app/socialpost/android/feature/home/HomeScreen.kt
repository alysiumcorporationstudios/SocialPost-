package app.socialpost.android.feature.home

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.ErrorStateView
import app.socialpost.android.core.designsystem.PostCard
import app.socialpost.android.core.designsystem.SkeletonPostCard
import app.socialpost.android.core.designsystem.SocialPostBottomBar
import app.socialpost.android.core.designsystem.SocialPostLogoMark
import app.socialpost.android.core.designsystem.SupabaseSetupBanner
import app.socialpost.android.domain.model.FeedTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onSelectDiscover: () -> Unit,
    onSelectCreate: () -> Unit,
    onSelectNotifications: () -> Unit,
    onSelectMyProfile: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            state.posts.isNotEmpty() && lastVisible >= state.posts.size - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SocialPostLogoMark(size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("SocialPost", style = MaterialTheme.typography.titleLarge)
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_button")) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search SocialPost")
                    }
                }
            )
        },
        bottomBar = {
            SocialPostBottomBar(
                currentTab = "home",
                unreadNotifications = state.unreadNotifications,
                onSelectHome = {},
                onSelectDiscover = onSelectDiscover,
                onSelectCreate = onSelectCreate,
                onSelectNotifications = onSelectNotifications,
                onSelectProfile = onSelectMyProfile
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(
                selectedTabIndex = FeedTab.entries.indexOf(state.selectedTab),
                modifier = Modifier.widthIn(max = 680.dp)
            ) {
                FeedTab.entries.forEach { tab ->
                    Tab(
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag("feed_tab_${tab.apiValue}")
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                when {
                    !state.isSupabaseConfigured -> {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            SupabaseSetupBanner()
                        }
                    }
                    state.isLoading && state.posts.isEmpty() -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(4) { SkeletonPostCard() }
                        }
                    }
                    state.errorMessage != null && state.posts.isEmpty() -> {
                        ErrorStateView(
                            message = state.errorMessage ?: "Unable to load feed.",
                            onRetry = { viewModel.loadFeed(refresh = true) }
                        )
                    }
                    state.posts.isEmpty() -> {
                        EmptyStateView(
                            icon = Icons.Outlined.DynamicFeed,
                            title = "Nothing in this feed yet",
                            subtitle = if (state.selectedTab == FeedTab.FOLLOWING) {
                                "Follow creators in Discover to see their latest posts here."
                            } else {
                                "Be the first to publish a post or explore creators in Discover."
                            },
                            actionLabel = if (state.selectedTab == FeedTab.FOLLOWING) "Explore Discover" else "Create Post",
                            onAction = if (state.selectedTab == FeedTab.FOLLOWING) onSelectDiscover else onSelectCreate
                        )
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(state.posts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    onPostClick = {
                                        viewModel.trackView(post.id)
                                        onOpenPostDetails(post.id)
                                    },
                                    onAuthorClick = { onOpenProfile(post.authorId) },
                                    onLikeClick = { viewModel.toggleReaction(post, "like") },
                                    onDislikeClick = { viewModel.toggleReaction(post, "dislike") },
                                    onCommentClick = { onOpenComments(post.id) },
                                    onBookmarkClick = { viewModel.toggleBookmark(post) },
                                    onShareClick = {
                                        val shareText = buildString {
                                            if (!post.title.isNullOrBlank()) append("${post.title}\n")
                                            append(post.content.take(180))
                                            append("\n\nShared from SocialPost: https://socialpost.app/@${post.authorUsername}")
                                        }
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share post"))
                                    },
                                    onExternalLinkClick = { link ->
                                        if (UrlValidator.validateExternalUrl(link.url) == null) {
                                            viewModel.trackLinkClick(post, link)
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                        }
                                    }
                                )
                            }

                            if (state.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                }
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }
}
