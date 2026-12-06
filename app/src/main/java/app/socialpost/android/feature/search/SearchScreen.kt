package app.socialpost.android.feature.search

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.SouthAfricaConstants
import app.socialpost.android.core.designsystem.AccountTypeBadge
import app.socialpost.android.core.designsystem.AvatarCircle
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.feature.discover.SearchViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialQuery: String,
    categorySlug: String,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    LaunchedEffect(initialQuery, categorySlug) {
        viewModel.applyInitialFilters(initialQuery, categorySlug)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search SocialPost") },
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
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::updateQuery,
                    label = { Text("Search @username, creator, business, #tag") },
                    trailingIcon = {
                        IconButton(onClick = viewModel::executeSearch, modifier = Modifier.testTag("search_submit_button")) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearch() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("search_query_input")
                )

                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SouthAfricaConstants.accountTypes) { (value, label) ->
                        FilterChip(
                            selected = state.selectedAccountType == value,
                            onClick = { viewModel.selectAccountType(value) },
                            label = { Text(label) }
                        )
                    }
                }

                if (state.categories.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = state.selectedCategorySlug == cat.slug,
                                onClick = { viewModel.selectCategorySlug(cat.slug) },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }

            if (state.isSearching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!state.hasSearched && recentSearches.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Searches", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = viewModel::clearRecentSearches) { Text("Clear") }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recentSearches.forEach { term ->
                                AssistChip(
                                    onClick = {
                                        viewModel.updateQuery(term)
                                        viewModel.executeSearch()
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                    label = { Text(term) }
                                )
                            }
                        }
                    }
                }

                if (state.results.creators.isNotEmpty()) {
                    item { Text("Creators & Businesses", style = MaterialTheme.typography.titleMedium) }
                    items(state.results.creators, key = { "creator_${it.id}" }) { creator ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenProfile(creator.id) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(creator.avatarUrl, creator.displayName.ifBlank { creator.username })
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(creator.displayName.ifBlank { "@${creator.username}" }, style = MaterialTheme.typography.titleSmall)
                                    Text("@${creator.username} • ${creator.followersCount} followers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AccountTypeBadge(creator.accountType)
                            }
                        }
                    }
                }

                if (state.results.posts.isNotEmpty()) {
                    item { Text("Matching Posts", style = MaterialTheme.typography.titleMedium) }
                    items(state.results.posts, key = { "post_${it.id}" }) { post ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onOpenPostDetails(post.id) },
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("@${post.authorUsername}", style = MaterialTheme.typography.labelLarge)
                                if (!post.title.isNullOrBlank()) {
                                    Text(post.title, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(post.content, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (state.hasSearched && !state.isSearching && state.results.creators.isEmpty() && state.results.posts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Outlined.SearchOff,
                            title = "No matching results",
                            subtitle = state.errorMessage ?: "Try another username, hashtag, or category filter."
                        )
                    }
                }
            }
        }
    }
}
