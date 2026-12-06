package app.socialpost.android.feature.createpost

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.CreatePostInput
import app.socialpost.android.domain.repository.PostRepository
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CreatePostUiState(
    val postType: String = "promotional",
    val title: String = "",
    val content: String = "",
    val hashtagsText: String = "",
    val visibility: String = "public",
    val categories: List<Category> = emptyList(),
    val selectedCategoryIds: Set<String> = emptySet(),
    val externalLinks: List<Triple<String, String, String?>> = emptyList(),
    val selectedImagesBytes: List<ByteArray> = emptyList(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val createdPostId: String? = null
)

@HiltViewModel
class CreatePostViewModel @Inject constructor(
    private val postRepository: PostRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            when (val res = profileRepository.getCategories()) {
                is AppResult.Success -> _uiState.update { it.copy(categories = res.data) }
                is AppResult.Error -> Unit
            }
        }
    }

    fun setPostType(type: String) = _uiState.update { it.copy(postType = type, errorMessage = null) }
    fun setTitle(t: String) = _uiState.update { it.copy(title = t, errorMessage = null) }
    fun setContent(c: String) = _uiState.update { it.copy(content = c, errorMessage = null) }
    fun setHashtagsText(h: String) = _uiState.update { it.copy(hashtagsText = h) }
    fun setVisibility(v: String) = _uiState.update { it.copy(visibility = v) }

    fun toggleCategory(id: String) {
        _uiState.update { state ->
            val next = if (id in state.selectedCategoryIds) state.selectedCategoryIds - id else state.selectedCategoryIds + id
            state.copy(selectedCategoryIds = next)
        }
    }

    fun addImages(images: List<ByteArray>) {
        _uiState.update { it.copy(selectedImagesBytes = (it.selectedImagesBytes + images).take(4)) }
    }

    fun removeImage(index: Int) {
        _uiState.update { state ->
            state.copy(selectedImagesBytes = state.selectedImagesBytes.filterIndexed { i, _ -> i != index })
        }
    }

    fun addExternalLink(platform: String, url: String, label: String): Boolean {
        val err = UrlValidator.validateExternalUrl(url)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return false
        }
        _uiState.update {
            it.copy(
                externalLinks = it.externalLinks + Triple(platform, url.trim(), label.trim().ifBlank { null }),
                errorMessage = null
            )
        }
        return true
    }

    fun removeExternalLink(index: Int) {
        _uiState.update { state ->
            state.copy(externalLinks = state.externalLinks.filterIndexed { i, _ -> i != index })
        }
    }

    fun submit(saveAsDraft: Boolean) {
        val s = _uiState.value
        if (s.content.isBlank() && s.selectedImagesBytes.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Write a caption or attach at least one image.") }
            return
        }
        if (s.postType == "promotional" && s.externalLinks.isEmpty() && !saveAsDraft) {
            _uiState.update { it.copy(errorMessage = "Promotional posts require at least one external social link.") }
            return
        }

        val parsedTags = s.hashtagsText
            .split(",", " ", "\n")
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotBlank() }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            val result = postRepository.createAndPublishPost(
                CreatePostInput(
                    postType = s.postType,
                    title = s.title.ifBlank { null },
                    content = s.content,
                    hashtags = parsedTags,
                    visibility = s.visibility,
                    categoryIds = s.selectedCategoryIds.toList(),
                    externalLinks = s.externalLinks,
                    imageBytesList = s.selectedImagesBytes,
                    saveAsDraft = saveAsDraft
                )
            )
            when (result) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, createdPostId = result.data.id)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = result.message)
                }
            }
        }
    }
}
