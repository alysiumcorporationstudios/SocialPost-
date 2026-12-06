package app.socialpost.android.data.remote

import app.socialpost.android.domain.model.AnalyticsDayPoint
import app.socialpost.android.domain.model.AppNotification
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.Comment
import app.socialpost.android.domain.model.CreatorAnalytics
import app.socialpost.android.domain.model.DiscoverBundle
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.model.PostSocialLink
import app.socialpost.android.domain.model.SearchResult
import app.socialpost.android.domain.model.SocialLink
import app.socialpost.android.domain.model.UserProfile
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    val id: String,
    val username: String = "",
    @SerialName("display_name") val displayName: String = "",
    val bio: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("cover_path") val coverPath: String? = null,
    @SerialName("account_type") val accountType: String = "personal",
    val country: String = "South Africa",
    val province: String = "",
    @SerialName("is_public") val isPublic: Boolean = true,
    @SerialName("is_verified") val isVerified: Boolean = false,
    @SerialName("verification_tier") val verificationTier: String = "none",
    @SerialName("onboarding_completed") val onboardingCompleted: Boolean = false,
    @SerialName("popia_consent_accepted") val popiaConsentAccepted: Boolean = false,
    @SerialName("is_minor_safe_mode") val isMinorSafeMode: Boolean = false,
    @SerialName("followers_count") val followersCount: Int = 0,
    @SerialName("following_count") val followingCount: Int = 0,
    @SerialName("posts_count") val postsCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class CategoryDto(
    val id: String,
    val slug: String,
    val name: String,
    val description: String = "",
    @SerialName("icon_name") val iconName: String = "tag",
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class SocialLinkDto(
    val id: String,
    @SerialName("profile_id") val profileId: String,
    val platform: String,
    val url: String,
    @SerialName("custom_label") val customLabel: String? = null,
    @SerialName("display_order") val displayOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("clicks_count") val clicksCount: Int = 0
)

@Serializable
data class PostAuthorSummaryDto(
    val id: String,
    val username: String = "",
    @SerialName("display_name") val displayName: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("is_verified") val isVerified: Boolean = false
)

@Serializable
data class PostSocialLinkDto(
    val id: String,
    val platform: String,
    val url: String,
    val label: String? = null,
    @SerialName("display_order") val displayOrder: Int = 0,
    @SerialName("clicks_count") val clicksCount: Int = 0
)

@Serializable
data class PostMediaDto(
    val id: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("thumbnail_path") val thumbnailPath: String? = null,
    @SerialName("display_order") val displayOrder: Int = 0
)

@Serializable
data class PostCategoryJoinDto(
    @SerialName("category_id") val categoryId: String? = null,
    val category: CategoryDto? = null
)

@Serializable
data class PostDto(
    val id: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("post_type") val postType: String = "social",
    val title: String? = null,
    val content: String = "",
    val hashtags: List<String> = emptyList(),
    val visibility: String = "public",
    val status: String = "published",
    @SerialName("like_count") val likeCount: Int = 0,
    @SerialName("dislike_count") val dislikeCount: Int = 0,
    @SerialName("comment_count") val commentCount: Int = 0,
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("share_count") val shareCount: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val author: PostAuthorSummaryDto? = null,
    @SerialName("post_social_links") val postSocialLinks: List<PostSocialLinkDto> = emptyList(),
    @SerialName("post_media") val postMedia: List<PostMediaDto> = emptyList(),
    @SerialName("post_categories") val postCategories: List<PostCategoryJoinDto> = emptyList(),
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("is_bookmarked") val isBookmarked: Boolean = false
)

@Serializable
data class CommentDto(
    val id: String,
    @SerialName("post_id") val postId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    val content: String,
    @SerialName("is_edited") val isEdited: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    val author: PostAuthorSummaryDto? = null
)

@Serializable
data class NotificationDto(
    val id: String,
    @SerialName("recipient_id") val recipientId: String,
    @SerialName("actor_id") val actorId: String? = null,
    val type: String,
    val title: String,
    val body: String = "",
    @SerialName("entity_type") val entityType: String? = null,
    @SerialName("entity_id") val entityId: String? = null,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class FeedResponseDto(
    val posts: List<PostDto> = emptyList(),
    val page: Int = 0,
    @SerialName("has_more") val hasMore: Boolean = false
)

@Serializable
data class DiscoverResponseDto(
    val categories: List<CategoryDto> = emptyList(),
    @SerialName("trending_creators") val trendingCreators: List<ProfileDto> = emptyList(),
    @SerialName("new_creators") val newCreators: List<ProfileDto> = emptyList(),
    @SerialName("rising_creators") val risingCreators: List<ProfileDto> = emptyList(),
    @SerialName("popular_posts") val popularPosts: List<PostDto> = emptyList(),
    @SerialName("promotional_posts") val promotionalPosts: List<PostDto> = emptyList()
)

@Serializable
data class SearchResponseDto(
    val creators: List<ProfileDto> = emptyList(),
    val posts: List<PostDto> = emptyList()
)

@Serializable
data class SignedUrlResponseDto(
    @SerialName("signed_url") val signedUrl: String? = null
)

@Serializable
data class AnalyticsSummaryDto(
    @SerialName("post_impressions") val postImpressions: Int = 0,
    @SerialName("unique_viewers") val uniqueViewers: Int = 0,
    val likes: Int = 0,
    val dislikes: Int = 0,
    val comments: Int = 0,
    @SerialName("profile_visits") val profileVisits: Int = 0,
    @SerialName("socialpost_link_clicks") val socialPostLinkClicks: Int = 0,
    @SerialName("socialpost_followers_total") val socialPostFollowersTotal: Int = 0,
    @SerialName("socialpost_followers_gained_in_range") val socialPostFollowersGainedInRange: Int = 0,
    @SerialName("external_followers_note") val externalFollowersNote: String = ""
)

@Serializable
data class AnalyticsDayDto(
    val date: String,
    val views: Int = 0,
    @SerialName("link_clicks") val linkClicks: Int = 0,
    @SerialName("new_followers") val newFollowers: Int = 0
)

@Serializable
data class AnalyticsResponseDto(
    @SerialName("range_days") val rangeDays: Int = 30,
    val summary: AnalyticsSummaryDto = AnalyticsSummaryDto(),
    @SerialName("clicks_by_platform") val clicksByPlatform: Map<String, Int> = emptyMap(),
    @SerialName("daily_series") val dailySeries: List<AnalyticsDayDto> = emptyList(),
    @SerialName("top_posts") val topPosts: List<PostDto> = emptyList()
)

@Serializable
data class ReportResponseDto(
    @SerialName("report_id") val reportId: String = "",
    val priority: String = "normal",
    val status: String = "open"
)

fun ProfileDto.toDomain(avatarUrl: String? = null, isFollowing: Boolean = false) = UserProfile(
    id = id,
    username = username,
    displayName = displayName,
    bio = bio,
    avatarPath = avatarPath,
    avatarUrl = avatarUrl,
    coverPath = coverPath,
    accountType = accountType,
    country = country,
    province = province,
    isPublic = isPublic,
    isVerified = isVerified,
    verificationTier = verificationTier,
    onboardingCompleted = onboardingCompleted,
    popiaConsentAccepted = popiaConsentAccepted,
    isMinorSafeMode = isMinorSafeMode,
    followersCount = followersCount,
    followingCount = followingCount,
    postsCount = postsCount,
    isFollowing = isFollowing,
    createdAt = createdAt
)

fun CategoryDto.toDomain() = Category(
    id = id,
    slug = slug,
    name = name,
    description = description,
    iconName = iconName,
    sortOrder = sortOrder
)

fun SocialLinkDto.toDomain() = SocialLink(
    id = id,
    profileId = profileId,
    platform = platform,
    url = url,
    customLabel = customLabel,
    displayOrder = displayOrder,
    isActive = isActive,
    clicksCount = clicksCount
)

fun PostDto.toDomain(
    resolvedMediaUrls: List<String> = emptyList(),
    resolvedAvatarUrl: String? = null
) = Post(
    id = id,
    authorId = authorId,
    authorUsername = author?.username ?: "creator",
    authorDisplayName = author?.displayName ?: "SocialPost User",
    authorAvatarPath = author?.avatarPath,
    authorAvatarUrl = resolvedAvatarUrl,
    authorIsVerified = author?.isVerified ?: false,
    postType = postType,
    title = title,
    content = content,
    hashtags = hashtags,
    visibility = visibility,
    status = status,
    likeCount = likeCount,
    dislikeCount = dislikeCount,
    commentCount = commentCount,
    viewCount = viewCount,
    shareCount = shareCount,
    publishedAt = publishedAt,
    createdAt = createdAt,
    socialLinks = postSocialLinks.sortedBy { it.displayOrder }.map {
        PostSocialLink(it.id, it.platform, it.url, it.label, it.displayOrder, it.clicksCount)
    },
    mediaPaths = postMedia.sortedBy { it.displayOrder }.map { it.storagePath },
    mediaUrls = resolvedMediaUrls,
    categoryNames = postCategories.mapNotNull { it.category?.name },
    viewerReaction = viewerReaction,
    isBookmarked = isBookmarked
)

fun CommentDto.toDomain() = Comment(
    id = id,
    postId = postId,
    authorId = authorId,
    authorUsername = author?.username ?: "user",
    authorDisplayName = author?.displayName ?: "SocialPost User",
    authorIsVerified = author?.isVerified ?: false,
    parentCommentId = parentCommentId,
    content = content,
    isEdited = isEdited,
    createdAt = createdAt
)

fun NotificationDto.toDomain() = AppNotification(
    id = id,
    recipientId = recipientId,
    actorId = actorId,
    type = type,
    title = title,
    body = body,
    entityType = entityType,
    entityId = entityId,
    isRead = isRead,
    createdAt = createdAt
)

fun DiscoverResponseDto.toDomain() = DiscoverBundle(
    categories = categories.map { it.toDomain() },
    trendingCreators = trendingCreators.map { it.toDomain() },
    newCreators = newCreators.map { it.toDomain() },
    risingCreators = risingCreators.map { it.toDomain() },
    popularPosts = popularPosts.map { it.toDomain() },
    promotionalPosts = promotionalPosts.map { it.toDomain() }
)

fun SearchResponseDto.toDomain() = SearchResult(
    creators = creators.map { it.toDomain() },
    posts = posts.map { it.toDomain() }
)

fun AnalyticsResponseDto.toDomain() = CreatorAnalytics(
    rangeDays = rangeDays,
    postImpressions = summary.postImpressions,
    uniqueViewers = summary.uniqueViewers,
    likes = summary.likes,
    dislikes = summary.dislikes,
    comments = summary.comments,
    profileVisits = summary.profileVisits,
    socialPostLinkClicks = summary.socialPostLinkClicks,
    followersTotal = summary.socialPostFollowersTotal,
    followersGainedInRange = summary.socialPostFollowersGainedInRange,
    externalFollowersNote = summary.externalFollowersNote,
    clicksByPlatform = clicksByPlatform,
    dailySeries = dailySeries.map { AnalyticsDayPoint(it.date, it.views, it.linkClicks, it.newFollowers) },
    topPosts = topPosts.map { it.toDomain() }
)
