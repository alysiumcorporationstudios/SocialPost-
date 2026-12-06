package app.socialpost.android.core.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Splash : AppRoute
    @Serializable data object Welcome : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object Register : AppRoute
    @Serializable data object PasswordRecovery : AppRoute
    @Serializable data class EmailVerification(val email: String) : AppRoute
    @Serializable data object Onboarding : AppRoute

    // Primary Bottom Navigation Destinations
    @Serializable data object Home : AppRoute
    @Serializable data object Discover : AppRoute
    @Serializable data object CreatePost : AppRoute
    @Serializable data object Notifications : AppRoute
    @Serializable data object MyProfile : AppRoute

    // Secondary / Detail Screens
    @Serializable data class Search(val initialQuery: String = "", val categorySlug: String = "") : AppRoute
    @Serializable data class PostDetails(val postId: String) : AppRoute
    @Serializable data class Comments(val postId: String) : AppRoute
    @Serializable data class UserProfile(val userId: String) : AppRoute
    @Serializable data object EditProfile : AppRoute
    @Serializable data object SocialLinksManager : AppRoute
    @Serializable data class Followers(val userId: String) : AppRoute
    @Serializable data class Following(val userId: String) : AppRoute
    @Serializable data object Bookmarks : AppRoute
    @Serializable data object CreatorAnalytics : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object PrivacySettings : AppRoute
    @Serializable data object BlockedAccounts : AppRoute
    @Serializable data class ReportContent(
        val targetType: String,
        val targetId: String,
        val label: String = ""
    ) : AppRoute
    @Serializable data object HelpAndSupport : AppRoute
    @Serializable data object AboutSocialPost : AppRoute
}
