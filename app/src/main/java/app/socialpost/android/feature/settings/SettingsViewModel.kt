package app.socialpost.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.data.local.ThemeMode
import app.socialpost.android.data.local.UserPreferencesDataStore
import app.socialpost.android.domain.model.UserProfile
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import app.socialpost.android.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val profile: UserProfile? = null,
    val blockedUsers: List<UserProfile> = emptyList(),
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val signedOutOrDeleted: Boolean = false,
    val reportSubmittedId: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val safetyRepository: DiscoveryAndSafetyRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun loadPrivacyProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = profileRepository.getMyProfile()) {
                is AppResult.Success -> _uiState.update { it.copy(profile = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun updatePrivacy(isPublic: Boolean, isMinorSafe: Boolean) {
        val prof = _uiState.value.profile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            when (
                val res = profileRepository.updateProfile(
                    username = prof.username,
                    displayName = prof.displayName,
                    bio = prof.bio,
                    accountType = prof.accountType,
                    country = prof.country,
                    province = prof.province,
                    isPublic = isPublic,
                    isMinorSafeMode = isMinorSafe
                )
            ) {
                is AppResult.Success -> _uiState.update {
                    it.copy(profile = res.data, isLoading = false, statusMessage = "Privacy settings updated.")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun requestDataExport() {
        viewModelScope.launch {
            when (val res = profileRepository.requestPopiaDataExport()) {
                is AppResult.Success -> _uiState.update {
                    it.copy(statusMessage = "POPIA data export request queued.")
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun loadBlockedUsers() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = profileRepository.getBlockedUsers()) {
                is AppResult.Success -> _uiState.update { it.copy(blockedUsers = res.data, isLoading = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun unblockUser(userId: String) {
        viewModelScope.launch {
            if (profileRepository.unblockUser(userId) is AppResult.Success) {
                _uiState.update { s -> s.copy(blockedUsers = s.blockedUsers.filterNot { it.id == userId }) }
            }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
        involvesMinor: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = safetyRepository.submitReport(targetType, targetId, reason, details, involvesMinor)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, reportSubmittedId = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _uiState.update { it.copy(signedOutOrDeleted = true) }
        }
    }

    fun deleteAccount(confirmUsername: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = authRepository.deleteAccount(confirmUsername)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, signedOutOrDeleted = true) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }
}
