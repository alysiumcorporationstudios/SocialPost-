package app.socialpost.android.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.data.local.UserPreferencesDataStore
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.OnboardingInput
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val accountType: String = "creator",
    val country: String = "South Africa",
    val province: String = "Gauteng",
    val isPublic: Boolean = true,
    val categories: List<Category> = emptyList(),
    val selectedCategoryIds: Set<String> = emptySet(),
    val socialLinks: List<Pair<String, String>> = emptyList(),
    val popiaConsentAccepted: Boolean = false,
    val avatarBytes: ByteArray? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val completed: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            when (val cats = profileRepository.getCategories()) {
                is AppResult.Success -> _uiState.update { it.copy(categories = cats.data) }
                is AppResult.Error -> Unit
            }
            when (val profileRes = profileRepository.getMyProfile()) {
                is AppResult.Success -> {
                    val p = profileRes.data
                    _uiState.update {
                        it.copy(
                            username = p.username,
                            displayName = p.displayName,
                            bio = p.bio,
                            accountType = p.accountType,
                            country = p.country.ifBlank { "South Africa" },
                            province = p.province.ifBlank { "Gauteng" },
                            isPublic = p.isPublic
                        )
                    }
                }
                is AppResult.Error -> Unit
            }
        }
    }

    fun updateUsername(v: String) = _uiState.update { it.copy(username = v.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }, errorMessage = null) }
    fun updateDisplayName(v: String) = _uiState.update { it.copy(displayName = v, errorMessage = null) }
    fun updateBio(v: String) = _uiState.update { it.copy(bio = v, errorMessage = null) }
    fun updateAccountType(v: String) = _uiState.update { it.copy(accountType = v) }
    fun updateCountry(v: String) = _uiState.update { it.copy(country = v) }
    fun updateProvince(v: String) = _uiState.update { it.copy(province = v) }
    fun updateIsPublic(v: Boolean) = _uiState.update { it.copy(isPublic = v) }
    fun updatePopiaConsent(v: Boolean) = _uiState.update { it.copy(popiaConsentAccepted = v, errorMessage = null) }
    fun setAvatarBytes(bytes: ByteArray?) = _uiState.update { it.copy(avatarBytes = bytes) }

    fun toggleCategory(id: String) {
        _uiState.update { state ->
            val next = if (id in state.selectedCategoryIds) state.selectedCategoryIds - id else state.selectedCategoryIds + id
            state.copy(selectedCategoryIds = next)
        }
    }

    fun addSocialLink(platform: String, url: String) {
        val err = UrlValidator.validateExternalUrl(url)
        if (err != null) {
            _uiState.update { it.copy(errorMessage = err) }
            return
        }
        _uiState.update { it.copy(socialLinks = it.socialLinks + (platform to url.trim()), errorMessage = null) }
    }

    fun removeSocialLink(index: Int) {
        _uiState.update { state ->
            state.copy(socialLinks = state.socialLinks.filterIndexed { i, _ -> i != index })
        }
    }

    fun submit() {
        val s = _uiState.value
        if (s.username.length < 3) {
            _uiState.update { it.copy(errorMessage = "Username must be at least 3 characters.") }
            return
        }
        if (s.displayName.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Display name is required.") }
            return
        }
        if (!s.popiaConsentAccepted) {
            _uiState.update { it.copy(errorMessage = "Please accept the POPIA privacy notice to continue.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = profileRepository.completeOnboarding(
                OnboardingInput(
                    username = s.username,
                    displayName = s.displayName,
                    bio = s.bio,
                    accountType = s.accountType,
                    country = s.country,
                    province = s.province,
                    isPublic = s.isPublic,
                    selectedCategoryIds = s.selectedCategoryIds.toList(),
                    initialSocialLinks = s.socialLinks,
                    popiaConsentAccepted = s.popiaConsentAccepted,
                    avatarBytes = s.avatarBytes
                )
            )
            when (result) {
                is AppResult.Success -> {
                    preferences.setPopiaAccepted(true)
                    _uiState.update { it.copy(isLoading = false, completed = true) }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }
}
