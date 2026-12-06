package app.socialpost.android.feature.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.designsystem.CoralFlame
import app.socialpost.android.core.designsystem.ElectricIndigo
import app.socialpost.android.core.designsystem.EmeraldSignal
import app.socialpost.android.core.designsystem.ErrorStateView
import app.socialpost.android.domain.model.AnalyticsDayPoint
import app.socialpost.android.domain.model.CreatorAnalytics
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AnalyticsUiState(
    val selectedRangeDays: Int = 30,
    val analytics: CreatorAnalytics = CreatorAnalytics(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class CreatorAnalyticsViewModel @Inject constructor(
    private val repository: DiscoveryAndSafetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        load(30)
    }

    fun load(rangeDays: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedRangeDays = rangeDays, isLoading = true, errorMessage = null) }
            when (val res = repository.getCreatorAnalytics(rangeDays)) {
                is AppResult.Success -> _uiState.update { it.copy(analytics = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorAnalyticsScreen(
    onBack: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    viewModel: CreatorAnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Creator Analytics") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(7, 30, 90).forEach { days ->
                    FilterChip(
                        selected = state.selectedRangeDays == days,
                        onClick = { viewModel.load(days) },
                        label = { Text("$days days") },
                        modifier = Modifier.testTag("analytics_range_${days}d")
                    )
                }
            }

            when {
                state.isLoading -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator() }

                state.errorMessage != null -> ErrorStateView(
                    message = state.errorMessage!!,
                    onRetry = { viewModel.load(state.selectedRangeDays) }
                )

                else -> {
                    val a = state.analytics
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = a.externalFollowersNote.ifBlank {
                                            "SocialPost measures outbound social-link clicks from your profile and posts. External platform follower counts are only shown when an authorized platform integration is connected."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("Post Impressions", a.postImpressions.toString(), Modifier.weight(1f))
                                    MetricCard("Unique Viewers", a.uniqueViewers.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("Social Link Clicks", a.socialPostLinkClicks.toString(), Modifier.weight(1f))
                                    MetricCard("Profile Visits", a.profileVisits.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("Likes / Dislikes", "${a.likes} / ${a.dislikes}", Modifier.weight(1f))
                                    MetricCard("Comments", a.comments.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MetricCard("SocialPost Followers", a.followersTotal.toString(), Modifier.weight(1f))
                                    MetricCard("New (${a.rangeDays}d)", "+${a.followersGainedInRange}", Modifier.weight(1f))
                                }
                            }
                        }

                        if (a.dailySeries.isNotEmpty()) {
                            item {
                                AnalyticsTrendChart(points = a.dailySeries)
                            }
                        }

                        if (a.clicksByPlatform.isNotEmpty()) {
                            item {
                                Card(
                                    shape = MaterialTheme.shapes.large,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Outbound Link Clicks by Platform", style = MaterialTheme.typography.titleSmall)
                                        a.clicksByPlatform.entries.sortedByDescending { it.value }.forEach { (plat, count) ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(plat.uppercase(), style = MaterialTheme.typography.bodyMedium)
                                                Text("$count clicks", style = MaterialTheme.typography.labelLarge, color = CoralFlame)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (a.topPosts.isNotEmpty()) {
                            item { Text("Top Performing Posts", style = MaterialTheme.typography.titleMedium) }
                            items(a.topPosts, key = { it.id }) { post ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenPostDetails(post.id) },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(post.title ?: post.content.take(70), style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "${post.viewCount} views • ${post.likeCount} likes • ${post.commentCount} comments",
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
        }
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AnalyticsTrendChart(points: List<AnalyticsDayPoint>) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Views & Outbound Link Clicks Trend", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("● Views", style = MaterialTheme.typography.labelSmall, color = ElectricIndigo)
                Text("● Link Clicks", style = MaterialTheme.typography.labelSmall, color = CoralFlame)
                Text("● New Followers", style = MaterialTheme.typography.labelSmall, color = EmeraldSignal)
            }
            Spacer(Modifier.height(12.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                val maxVal = points.maxOf { maxOf(it.views, it.linkClicks, it.newFollowers) }.coerceAtLeast(1).toFloat()
                val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

                fun buildLine(selector: (AnalyticsDayPoint) -> Int): Path {
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val y = size.height - ((selector(pt) / maxVal) * (size.height * 0.85f)) - 8f
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    return path
                }

                // Baseline
                drawLine(
                    color = androidx.compose.ui.graphics.Color.Gray.copy(alpha = 0.25f),
                    start = Offset(0f, size.height - 6f),
                    end = Offset(size.width, size.height - 6f),
                    strokeWidth = 2f
                )

                drawPath(buildLine { it.views }, color = ElectricIndigo, style = Stroke(width = 5f, cap = StrokeCap.Round))
                drawPath(buildLine { it.linkClicks }, color = CoralFlame, style = Stroke(width = 5f, cap = StrokeCap.Round))
                drawPath(buildLine { it.newFollowers }, color = EmeraldSignal, style = Stroke(width = 4f, cap = StrokeCap.Round))
            }
        }
    }
}
