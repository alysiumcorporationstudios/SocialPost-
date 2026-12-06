package app.socialpost.android.data.repository

import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.network.SupabaseClientProvider
import app.socialpost.android.domain.repository.AuthRepository
import app.socialpost.android.domain.repository.AuthSessionState
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.functions.functions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val provider: SupabaseClientProvider
) : AuthRepository {

    override val isConfigured: Boolean
        get() = provider.isConfigured

    override val sessionState: Flow<AuthSessionState>
        get() {
            val client = provider.client ?: return flowOf(AuthSessionState.Unauthenticated)
            return client.auth.sessionStatus.map { status ->
                when (status) {
                    is SessionStatus.Authenticated -> AuthSessionState.Authenticated(
                        userId = status.session.user?.id.orEmpty(),
                        email = status.session.user?.email
                    )
                    is SessionStatus.Initializing -> AuthSessionState.Loading
                    else -> AuthSessionState.Unauthenticated
                }
            }
        }

    override fun currentUserId(): String? =
        provider.client?.auth?.currentUserOrNull()?.id

    override suspend fun signUp(
        email: String,
        password: String,
        accountType: String,
        displayName: String
    ): AppResult<Boolean> = runCatching {
        val client = provider.requireClient()
        client.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject {
                put("account_type", accountType)
                put("display_name", displayName.trim())
                put("country", "South Africa")
            }
        }
        // Returns true if email verification is pending (no active session yet)
        client.auth.currentSessionOrNull() == null
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Registration failed.", it) }
    )

    override suspend fun signIn(email: String, password: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Login failed. Check your credentials.", it) }
    )

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Google Sign-In failed.", it) }
    )

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.auth.resetPasswordForEmail(email.trim())
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Could not send password reset email.", it) }
    )

    override suspend fun resendVerificationEmail(email: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.auth.resendEmail(OtpType.Email.SIGNUP, email.trim())
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Could not resend verification email.", it) }
    )

    override suspend fun handleDeepLinkUrl(url: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val fragmentOrQuery = url.substringAfter("#", "").ifBlank { url.substringAfter("?", "") }
        val params = fragmentOrQuery.split("&").mapNotNull { part ->
            val idx = part.indexOf("=")
            if (idx > 0) part.substring(0, idx) to java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8") else null
        }.toMap()
        val accessToken = params["access_token"]
        val refreshToken = params["refresh_token"]
        if (!accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()) {
            client.auth.importAuthToken(accessToken, refreshToken)
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to verify link.", it) }
    )

    override suspend fun signOut(): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.auth.signOut()
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Sign out failed.", it) }
    )

    override suspend fun deleteAccount(confirmUsername: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.functions.invoke(
            function = "delete-account",
            body = buildJsonObject {
                put("confirm_username", confirmUsername.trim().lowercase())
            }
        )
        client.auth.signOut()
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Account deletion failed.", it) }
    )
}
