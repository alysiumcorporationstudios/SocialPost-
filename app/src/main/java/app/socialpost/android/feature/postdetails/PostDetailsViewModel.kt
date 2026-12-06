package app.socialpost.android.feature.postdetails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.domain.model.Comment
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.PostSocialLink
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.PostRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PostDetailsUiState(
    val post: Post? = null,
    val comments: List<Comment> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmittingComment: Boolean = false,
    val errorMessage: String? = null,
    val deletedOrArchived: Boolean = false,
    val isOwner: Boolean = false
)

@HiltViewModel
class PostDetailsViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PostDetailsUiState())
    val uiState: StateFlow<PostDetailsUiState> = _uiState.asStateFlow()

    val currentUserId: String? get() = authRepository.currentUserId()

    fun load(postId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val postRes = postRepository.getPostDetails(postId)
            val commentsRes = postRepository.getComments(postId)
            when (postRes) {
                is AppResult.Success -> {
                    val p = postRes.data
                    _uiState.update {
                        it.copy(
                            post = p,
                            comments = (commentsRes as? AppResult.Success)?.data ?: emptyList(),
                            isLoading = false,
                            isOwner = p.authorId == authRepository.currentUserId()
                        )
                    }
                    postRepository.recordPostView(postId, source = "direct")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = postRes.message)
                }
            }
        }
    }

    fun toggleReaction(type: String) {
        val post = _uiState.value.post ?: return
        val next = if (post.viewerReaction == type) null else type
        val likeDelta = (if (next == "like") 1 else 0) - (if (post.viewerReaction == "like") 1 else 0)
        val dislikeDelta = (if (next == "dislike") 1 else 0) - (if (post.viewerReaction == "dislike") 1 else 0)
        _uiState.update {
            it.copy(
                post = post.copy(
                    viewerReaction = next,
                    likeCount = (post.likeCount + likeDelta).coerceAtLeast(0),
                    dislikeCount = (post.dislikeCount + dislikeDelta).coerceAtLeast(0)
                )
            )
        }
        viewModelScope.launch { postRepository.reactToPost(post.id, next) }
    }

    fun toggleBookmark() {
        val post = _uiState.value.post ?: return
        val next = !post.isBookmarked
        _uiState.update { it.copy(post = post.copy(isBookmarked = next)) }
        viewModelScope.launch { postRepository.toggleBookmark(post.id, post.isBookmarked) }
    }

    fun addComment(postId: String, content: String, parentCommentId: String? = null) {
        if (content.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingComment = true) }
            when (val res = postRepository.addComment(postId, content, parentCommentId)) {
                is AppResult.Success -> _uiState.update { state ->
                    state.copy(
                        comments = state.comments + res.data,
                        post = state.post?.copy(commentCount = (state.post.commentCount) + 1),
                        isSubmittingComment = false
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmittingComment = false, errorMessage = res.message)
                }
            }
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            if (postRepository.deleteComment(commentId) is AppResult.Success) {
                _uiState.update { state ->
                    state.copy(comments = state.comments.filterNot { it.id == commentId })
                }
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            if (postRepository.deletePost(postId) is AppResult.Success) {
                _uiState.update { it.copy(deletedOrArchived = true) }
            }
        }
    }

    fun archivePost(postId: String) {
        viewModelScope.launch {
            if (postRepository.archivePost(postId) is AppResult.Success) {
                _uiState.update { it.copy(deletedOrArchived = true) }
            }
        }
    }

    fun trackExternalLink(post: Post, link: PostSocialLink) {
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
}
