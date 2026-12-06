package app.socialpost.android.domain.repository

import app.socialpost.android.core.common.AppResult
import app.socialpost.android.domain.model.AppNotification
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.Comment
import app.socialpost.android.domain.model.CreatePostInput
import app.socialpost.android.domain.model.CreatorAnalytics
import app.socialpost.android.domain.model.DiscoverBundle
import app.socialpost.android.domain.model.FeedTab
import app.socialpost.android.domain.model.OnboardingInput
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.SearchResult
import app.socialpost.android.domain.model.SocialLink
import app.socialpost.android.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(val userId: String, val email: String?) : AuthSessionState
}

interface AuthRepository {
    val sessionState: Flow<AuthSessionState>
    val isConfigured: Boolean
    fun currentUserId(): String?
    suspend fun signUp(email: String, password: String, accountType: String, displayName: String): AppResult<Boolean>
    suspend fun signIn(email: String, password: String): AppResult<Unit>
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<Unit>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun resendVerificationEmail(email: String): AppResult<Unit>
    suspend fun handleDeepLinkUrl(url: String): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>
    suspend fun deleteAccount(confirmUsername: String): AppResult<Unit>
}

interface ProfileRepository {
    suspend fun getMyProfile(): AppResult<UserProfile>
    suspend fun getProfileById(userId: String): AppResult<UserProfile>
    suspend fun getCategories(): AppResult<List<Category>>
    suspend fun getMyInterestCategoryIds(): AppResult<List<String>>
    suspend fun completeOnboarding(input: OnboardingInput): AppResult<UserProfile>
    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        accountType: String,
        country: String,
        province: String,
        isPublic: Boolean,
        isMinorSafeMode: Boolean,
        avatarBytes: ByteArray? = null
    ): AppResult<UserProfile>
    suspend fun getSocialLinks(profileId: String): AppResult<List<SocialLink>>
    suspend fun upsertSocialLink(
        id: String?,
        platform: String,
        url: String,
        customLabel: String?,
        displayOrder: Int,
        isActive: Boolean
    ): AppResult<SocialLink>
    suspend fun deleteSocialLink(linkId: String): AppResult<Unit>
    suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean): AppResult<Boolean>
    suspend fun getFollowers(userId: String): AppResult<List<UserProfile>>
    suspend fun getFollowing(userId: String): AppResult<List<UserProfile>>
    suspend fun getBlockedUsers(): AppResult<List<UserProfile>>
    suspend fun blockUser(targetUserId: String, reason: String? = null): AppResult<Unit>
    suspend fun unblockUser(targetUserId: String): AppResult<Unit>
    suspend fun requestPopiaDataExport(): AppResult<Unit>
}

interface PostRepository {
    suspend fun getFeed(tab: FeedTab, page: Int, pageSize: Int = 15, categorySlug: String? = null): AppResult<Pair<List<Post>, Boolean>>
    suspend fun getPostDetails(postId: String): AppResult<Post>
    suspend fun getUserPosts(userId: String): AppResult<List<Post>>
    suspend fun getBookmarkedPosts(): AppResult<List<Post>>
    suspend fun createAndPublishPost(input: CreatePostInput): AppResult<Post>
    suspend fun deletePost(postId: String): AppResult<Unit>
    suspend fun archivePost(postId: String): AppResult<Unit>
    suspend fun reactToPost(postId: String, reactionType: String?): AppResult<Unit>
    suspend fun toggleBookmark(postId: String, currentlyBookmarked: Boolean): AppResult<Boolean>
    suspend fun getComments(postId: String): AppResult<List<Comment>>
    suspend fun addComment(postId: String, content: String, parentCommentId: String? = null): AppResult<Comment>
    suspend fun deleteComment(commentId: String): AppResult<Unit>
    suspend fun recordPostView(postId: String, source: String): AppResult<Unit>
    suspend fun recordExternalLinkClick(
        creatorId: String,
        platform: String,
        source: String,
        postId: String? = null,
        socialLinkId: String? = null,
        postSocialLinkId: String? = null
    ): AppResult<Unit>
}

interface DiscoveryAndSafetyRepository {
    suspend fun getDiscover(): AppResult<DiscoverBundle>
    suspend fun search(query: String, accountType: String? = null, categorySlug: String? = null): AppResult<SearchResult>
    suspend fun getNotifications(): AppResult<List<AppNotification>>
    suspend fun markNotificationRead(notificationId: String): AppResult<Unit>
    suspend fun markAllNotificationsRead(): AppResult<Unit>
    suspend fun getCreatorAnalytics(rangeDays: Int): AppResult<CreatorAnalytics>
    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
        involvesMinor: Boolean
    ): AppResult<String>
}
