package app.socialpost.android.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.network.SupabaseConfig
import app.socialpost.android.domain.model.FeedTab
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.PostSocialLink
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import app.socialpost.android.domain.repository.PostRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val selectedTab: FeedTab = FeedTab.FOR_YOU,
    val posts: List<Post> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val page: Int = 0,
    val errorMessage: String? = null,
    val unreadNotifications: Int = 0,
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val discoveryRepository: DiscoveryAndSafetyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadFeed(refresh = false)
        refreshUnreadCount()
    }

    fun selectTab(tab: FeedTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update { it.copy(selectedTab = tab, posts = emptyList(), page = 0, hasMore = false) }
        loadFeed(refresh = false)
    }

    fun refresh() {
        loadFeed(refresh = true)
        refreshUnreadCount()
    }

    fun loadFeed(refresh: Boolean = false) {
        if (!_uiState.value.isSupabaseConfigured) return
        viewModelScope.launch {
            _uiState.update {
                if (refresh) it.copy(isRefreshing = true, errorMessage = null, page = 0)
                else it.copy(isLoading = true, errorMessage = null, page = 0)
            }
            val tab = _uiState.value.selectedTab
            when (val res = postRepository.getFeed(tab = tab, page = 0)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        posts = res.data.first,
                        hasMore = res.data.second,
                        page = 0,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoadingMore || !state.hasMore) return
        val nextPage = state.page + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            when (val res = postRepository.getFeed(tab = state.selectedTab, page = nextPage)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        posts = (it.posts + res.data.first).distinctBy { p -> p.id },
                        hasMore = res.data.second,
                        page = nextPage,
                        isLoadingMore = false
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun toggleReaction(post: Post, type: String) {
        val nextReaction = if (post.viewerReaction == type) null else type
        // Optimistic update
        _uiState.update { state ->
            state.copy(posts = state.posts.map { item ->
                if (item.id != post.id) item
                else {
                    val likeDelta = (if (nextReaction == "like") 1 else 0) - (if (item.viewerReaction == "like") 1 else 0)
                    val dislikeDelta = (if (nextReaction == "dislike") 1 else 0) - (if (item.viewerReaction == "dislike") 1 else 0)
                    item.copy(
                        viewerReaction = nextReaction,
                        likeCount = (item.likeCount + likeDelta).coerceAtLeast(0),
                        dislikeCount = (item.dislikeCount + dislikeDelta).coerceAtLeast(0)
                    )
                }
            })
        }
        viewModelScope.launch {
            postRepository.reactToPost(post.id, nextReaction)
        }
    }

    fun toggleBookmark(post: Post) {
        val next = !post.isBookmarked
        _uiState.update { state ->
            state.copy(posts = state.posts.map { if (it.id == post.id) it.copy(isBookmarked = next) else it })
        }
        viewModelScope.launch {
            postRepository.toggleBookmark(post.id, post.isBookmarked)
        }
    }

    fun trackView(postId: String) {
        viewModelScope.launch {
            postRepository.recordPostView(postId, source = "feed")
        }
    }

    fun trackLinkClick(post: Post, link: PostSocialLink) {
        viewModelScope.launch {
            postRepository.recordExternalLinkClick(
                creatorId = post.authorId,
                platform = link.platform,
                source = "post",
                postId = post.id,
                postSocialLinkId = link.id
            )
        }
    }

    private fun refreshUnreadCount() {
        if (!_uiState.value.isSupabaseConfigured) return
        viewModelScope.launch {
            when (val res = discoveryRepository.getNotifications()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(unreadNotifications = res.data.count { n -> !n.isRead })
                }
                is AppResult.Error -> Unit
            }
        }
    }
}
