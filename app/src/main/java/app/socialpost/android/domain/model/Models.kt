package app.socialpost.android.domain.model

enum class AccountType(val value: String, val label: String) {
    PERSONAL("personal", "Personal"),
    CREATOR("creator", "Creator"),
    INFLUENCER("influencer", "Influencer"),
    BUSINESS("business", "Business");

    companion object {
        fun fromValue(v: String?): AccountType =
            entries.firstOrNull { it.value.equals(v, ignoreCase = true) } ?: PERSONAL
    }
}

enum class FeedTab(val apiValue: String, val label: String) {
    FOR_YOU("for_you", "For You"),
    FOLLOWING("following", "Following"),
    TRENDING("trending", "Trending")
}

data class UserProfile(
    val id: String,
    val username: String,
    val displayName: String,
    val bio: String = "",
    val avatarPath: String? = null,
    val avatarUrl: String? = null,
    val coverPath: String? = null,
    val accountType: String = "personal",
    val country: String = "South Africa",
    val province: String = "",
    val isPublic: Boolean = true,
    val isVerified: Boolean = false,
    val verificationTier: String = "none",
    val onboardingCompleted: Boolean = false,
    val popiaConsentAccepted: Boolean = false,
    val isMinorSafeMode: Boolean = false,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val postsCount: Int = 0,
    val isFollowing: Boolean = false,
    val createdAt: String? = null
) {
    val publicProfileUrl: String get() = "socialpost.app/@$username"
}

data class Category(
    val id: String,
    val slug: String,
    val name: String,
    val description: String = "",
    val iconName: String = "tag",
    val sortOrder: Int = 0
)

data class SocialLink(
    val id: String,
    val profileId: String,
    val platform: String,
    val url: String,
    val customLabel: String? = null,
    val displayOrder: Int = 0,
    val isActive: Boolean = true,
    val clicksCount: Int = 0
)

data class PostSocialLink(
    val id: String,
    val platform: String,
    val url: String,
    val label: String? = null,
    val displayOrder: Int = 0,
    val clicksCount: Int = 0
)

data class Post(
    val id: String,
    val authorId: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorAvatarPath: String? = null,
    val authorAvatarUrl: String? = null,
    val authorIsVerified: Boolean = false,
    val postType: String = "social",
    val title: String? = null,
    val content: String = "",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "public",
    val status: String = "published",
    val likeCount: Int = 0,
    val dislikeCount: Int = 0,
    val commentCount: Int = 0,
    val viewCount: Int = 0,
    val shareCount: Int = 0,
    val publishedAt: String? = null,
    val createdAt: String? = null,
    val socialLinks: List<PostSocialLink> = emptyList(),
    val mediaPaths: List<String> = emptyList(),
    val mediaUrls: List<String> = emptyList(),
    val categoryNames: List<String> = emptyList(),
    val viewerReaction: String? = null,
    val isBookmarked: Boolean = false
)

data class Comment(
    val id: String,
    val postId: String,
    val authorId: String,
    val authorUsername: String,
    val authorDisplayName: String,
    val authorIsVerified: Boolean = false,
    val parentCommentId: String? = null,
    val content: String,
    val isEdited: Boolean = false,
    val createdAt: String? = null
)

data class AppNotification(
    val id: String,
    val recipientId: String,
    val actorId: String? = null,
    val type: String,
    val title: String,
    val body: String = "",
    val entityType: String? = null,
    val entityId: String? = null,
    val isRead: Boolean = false,
    val createdAt: String? = null
)

data class DiscoverBundle(
    val categories: List<Category> = emptyList(),
    val trendingCreators: List<UserProfile> = emptyList(),
    val newCreators: List<UserProfile> = emptyList(),
    val risingCreators: List<UserProfile> = emptyList(),
    val popularPosts: List<Post> = emptyList(),
    val promotionalPosts: List<Post> = emptyList()
)

data class SearchResult(
    val creators: List<UserProfile> = emptyList(),
    val posts: List<Post> = emptyList()
)

data class AnalyticsDayPoint(
    val date: String,
    val views: Int,
    val linkClicks: Int,
    val newFollowers: Int
)

data class CreatorAnalytics(
    val rangeDays: Int = 30,
    val postImpressions: Int = 0,
    val uniqueViewers: Int = 0,
    val likes: Int = 0,
    val dislikes: Int = 0,
    val comments: Int = 0,
    val profileVisits: Int = 0,
    val socialPostLinkClicks: Int = 0,
    val followersTotal: Int = 0,
    val followersGainedInRange: Int = 0,
    val externalFollowersNote: String = "",
    val clicksByPlatform: Map<String, Int> = emptyMap(),
    val dailySeries: List<AnalyticsDayPoint> = emptyList(),
    val topPosts: List<Post> = emptyList()
)

data class OnboardingInput(
    val username: String,
    val displayName: String,
    val bio: String,
    val accountType: String,
    val country: String,
    val province: String,
    val isPublic: Boolean,
    val selectedCategoryIds: List<String>,
    val initialSocialLinks: List<Pair<String, String>>,
    val popiaConsentAccepted: Boolean,
    val avatarBytes: ByteArray? = null
)

data class CreatePostInput(
    val postType: String,
    val title: String?,
    val content: String,
    val hashtags: List<String>,
    val visibility: String,
    val categoryIds: List<String>,
    val externalLinks: List<Triple<String, String, String?>>,
    val imageBytesList: List<ByteArray>,
    val saveAsDraft: Boolean = false
)
