package app.socialpost.android.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.socialpost.android.core.common.AppResult
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.AuthSessionState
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

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isConfigured: Boolean = true,
    val pendingVerificationEmail: String? = null,
    val navigateAfterAuth: AuthPostDestination? = null
)

enum class AuthPostDestination { HOME, ONBOARDING }

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    val sessionState: StateFlow<AuthSessionState> = authRepository.sessionState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthSessionState.Loading)

    private val _uiState = MutableStateFlow(AuthUiState(isConfigured = authRepository.isConfigured))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun consumePostAuthDestination() {
        _uiState.update { it.copy(navigateAfterAuth = null, pendingVerificationEmail = null) }
    }

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter both email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.signIn(email, password)) {
                is AppResult.Success -> resolvePostAuthDestination()
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun register(email: String, password: String, displayName: String, accountType: String) {
        if (displayName.isBlank() || email.isBlank() || password.length < 8) {
            _uiState.update {
                it.copy(errorMessage = "Enter your name, a valid email, and a password of at least 8 characters.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.signUp(email, password, accountType, displayName)) {
                is AppResult.Success -> {
                    val needsVerification = res.data
                    if (needsVerification) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingVerificationEmail = email.trim(),
                                infoMessage = "Account created! Check your email to verify your address."
                            )
                        }
                    } else {
                        resolvePostAuthDestination()
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun signInWithGoogleToken(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = authRepository.signInWithGoogleIdToken(idToken)) {
                is AppResult.Success -> resolvePostAuthDestination()
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your account email address.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.sendPasswordReset(email)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, infoMessage = "Password reset link sent to $email.")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun resendVerification(email: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            when (val res = authRepository.resendVerificationEmail(email)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isLoading = false, infoMessage = "Verification email resent to $email.")
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    suspend fun checkDestinationForActiveSession(): AuthPostDestination {
        return when (val profileRes = profileRepository.getMyProfile()) {
            is AppResult.Success -> {
                if (profileRes.data.onboardingCompleted) AuthPostDestination.HOME
                else AuthPostDestination.ONBOARDING
            }
            is AppResult.Error -> AuthPostDestination.ONBOARDING
        }
    }

    private suspend fun resolvePostAuthDestination() {
        val dest = checkDestinationForActiveSession()
        _uiState.update { it.copy(isLoading = false, navigateAfterAuth = dest) }
    }

    fun setError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }
}
