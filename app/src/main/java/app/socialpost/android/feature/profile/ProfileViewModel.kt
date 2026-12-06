package app.socialpost.android.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.SocialLink
import app.socialpost.android.domain.model.UserProfile
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.PostRepository
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val profile: UserProfile? = null,
    val socialLinks: List<SocialLink> = emptyList(),
    val posts: List<Post> = emptyList(),
    val followers: List<UserProfile> = emptyList(),
    val following: List<UserProfile> = emptyList(),
    val bookmarkedPosts: List<Post> = emptyList(),
    val isOwnProfile: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val postRepository: PostRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun loadProfile(userId: String?) {
        val targetId = userId ?: authRepository.currentUserId()
        if (targetId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Please sign in to view your profile.") }
            return
        }
        val isOwn = targetId == authRepository.currentUserId()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isOwnProfile = isOwn) }
            val profRes = if (isOwn) profileRepository.getMyProfile() else profileRepository.getProfileById(targetId)
            when (profRes) {
                is AppResult.Success -> {
                    val linksRes = profileRepository.getSocialLinks(targetId)
                    val postsRes = postRepository.getUserPosts(targetId)
                    _uiState.update {
                        it.copy(
                            profile = profRes.data,
                            socialLinks = (linksRes as? AppResult.Success)?.data ?: emptyList(),
                            posts = (postsRes as? AppResult.Success)?.data ?: emptyList(),
                            isLoading = false
                        )
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = profRes.message)
                }
            }
        }
    }

    fun toggleFollow() {
        val prof = _uiState.value.profile ?: return
        val next = !prof.isFollowing
        _uiState.update {
            it.copy(
                profile = prof.copy(
                    isFollowing = next,
                    followersCount = (prof.followersCount + if (next) 1 else -1).coerceAtLeast(0)
                )
            )
        }
        viewModelScope.launch {
            profileRepository.toggleFollow(prof.id, prof.isFollowing)
        }
    }

    fun blockUser(targetUserId: String) {
        viewModelScope.launch {
            when (val res = profileRepository.blockUser(targetUserId)) {
                is AppResult.Success -> _uiState.update { it.copy(infoMessage = "User blocked.") }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun trackProfileLinkClick(link: SocialLink) {
        viewModelScope.launch {
            postRepository.recordExternalLinkClick(
                creatorId = link.profileId,
                platform = link.platform,
                source = "profile",
                socialLinkId = link.id
            )
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        accountType: String,
        country: String,
        province: String,
        isPublic: Boolean,
        isMinorSafeMode: Boolean,
        avatarBytes: ByteArray?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (
                val res = profileRepository.updateProfile(
                    username, displayName, bio, accountType, country, province, isPublic, isMinorSafeMode, avatarBytes
                )
            ) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(profile = res.data, isSaving = false) }
                    onDone()
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = res.message)
                }
            }
        }
    }

    fun upsertSocialLink(
        id: String?,
        platform: String,
        url: String,
        customLabel: String?,
        displayOrder: Int,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = profileRepository.upsertSocialLink(id, platform, url, customLabel, displayOrder, isActive)) {
                is AppResult.Success -> {
                    val uid = authRepository.currentUserId()
                    if (uid != null) {
                        val linksRes = profileRepository.getSocialLinks(uid)
                        _uiState.update {
                            it.copy(
                                socialLinks = (linksRes as? AppResult.Success)?.data ?: it.socialLinks,
                                isSaving = false,
                                infoMessage = "Link saved."
                            )
                        }
                    } else _uiState.update { it.copy(isSaving = false) }
                }
                is AppResult.Error -> _uiState.update { it.copy(isSaving = false, errorMessage = res.message) }
            }
        }
    }

    fun moveLinkOrder(index: Int, delta: Int) {
        val links = _uiState.value.socialLinks.toMutableList()
        val target = index + delta
        if (index !in links.indices || target !in links.indices) return
        val a = links[index]
        val b = links[target]
        viewModelScope.launch {
            profileRepository.upsertSocialLink(a.id, a.platform, a.url, a.customLabel, target, a.isActive)
            profileRepository.upsertSocialLink(b.id, b.platform, b.url, b.customLabel, index, b.isActive)
            val uid = authRepository.currentUserId() ?: return@launch
            val refreshed = profileRepository.getSocialLinks(uid)
            if (refreshed is AppResult.Success) _uiState.update { it.copy(socialLinks = refreshed.data) }
        }
    }

    fun deleteSocialLink(linkId: String) {
        viewModelScope.launch {
            if (profileRepository.deleteSocialLink(linkId) is AppResult.Success) {
                _uiState.update { s -> s.copy(socialLinks = s.socialLinks.filterNot { it.id == linkId }) }
            }
        }
    }

    fun loadFollowers(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = profileRepository.getFollowers(userId)) {
                is AppResult.Success -> _uiState.update { it.copy(followers = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun loadFollowing(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val res = profileRepository.getFollowing(userId)) {
                is AppResult.Success -> _uiState.update { it.copy(following = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun loadBookmarks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = postRepository.getBookmarkedPosts()) {
                is AppResult.Success -> _uiState.update { it.copy(bookmarkedPosts = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }
}
