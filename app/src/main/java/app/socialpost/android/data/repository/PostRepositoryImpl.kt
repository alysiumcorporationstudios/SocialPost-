package app.socialpost.android.data.repository

import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.core.network.SupabaseClientProvider
import app.socialpost.android.data.local.CachedPostEntity
import app.socialpost.android.data.local.SocialPostCacheDao
import app.socialpost.android.data.remote.CommentDto
import app.socialpost.android.data.remote.FeedResponseDto
import app.socialpost.android.data.remote.PostDto
import app.socialpost.android.data.remote.SignedUrlResponseDto
import app.socialpost.android.data.remote.toDomain
import app.socialpost.android.domain.model.Comment
import app.socialpost.android.domain.model.CreatePostInput
import app.socialpost.android.domain.model.FeedTab
import app.socialpost.android.domain.model.Post
import app.socialpost.android.domain.repository.PostRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.client.call.body
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class BookmarkRowDto(
    val user_id: String,
    val post_id: String
)

@Serializable
private data class PublishPostResponseDto(
    val post: PostDto
)

@Singleton
class PostRepositoryImpl @Inject constructor(
    private val provider: SupabaseClientProvider,
    private val cacheDao: SocialPostCacheDao
) : PostRepository {

    private suspend fun signMediaPath(path: String, postId: String? = null, profileId: String? = null): String? {
        val client = provider.client ?: return null
        return runCatching {
            val res = client.functions.invoke(
                function = "generate-media-url",
                body = buildJsonObject {
                    put("storage_path", path)
                    if (postId != null) put("post_id", postId)
                    if (profileId != null) put("profile_id", profileId)
                }
            )
            res.body<SignedUrlResponseDto>().signedUrl
        }.getOrNull()
    }

    private suspend fun hydratePostMedia(posts: List<PostDto>): List<Post> = coroutineScope {
        posts.map { dto ->
            async {
                val mediaUrls = dto.postMedia
                    .sortedBy { it.displayOrder }
                    .mapNotNull { signMediaPath(it.storagePath, postId = dto.id) }
                val avatarUrl = dto.author?.avatarPath?.let {
                    signMediaPath(it, profileId = dto.author.id)
                }
                dto.toDomain(resolvedMediaUrls = mediaUrls, resolvedAvatarUrl = avatarUrl)
            }
        }.awaitAll()
    }

    override suspend fun getFeed(
        tab: FeedTab,
        page: Int,
        pageSize: Int,
        categorySlug: String?
    ): AppResult<Pair<List<Post>, Boolean>> = runCatching {
        val client = provider.requireClient()
        val response = client.functions.invoke(
            function = "get-feed",
            body = buildJsonObject {
                put("tab", tab.apiValue)
                put("page", page)
                put("page_size", pageSize)
                if (!categorySlug.isNullOrBlank()) put("category_slug", categorySlug)
            }
        )
        val payload = response.body<FeedResponseDto>()
        val hydrated = hydratePostMedia(payload.posts)

        if (page == 0 && categorySlug.isNullOrBlank()) {
            cacheDao.clearFeedTab(tab.apiValue)
            cacheDao.upsertPosts(hydrated.map { p ->
                CachedPostEntity(
                    id = p.id,
                    feedTab = tab.apiValue,
                    authorId = p.authorId,
                    authorUsername = p.authorUsername,
                    authorDisplayName = p.authorDisplayName,
                    authorAvatarPath = p.authorAvatarPath,
                    authorIsVerified = p.authorIsVerified,
                    postType = p.postType,
                    title = p.title,
                    content = p.content,
                    hashtagsCsv = p.hashtags.joinToString(","),
                    likeCount = p.likeCount,
                    dislikeCount = p.dislikeCount,
                    commentCount = p.commentCount,
                    viewCount = p.viewCount,
                    publishedAt = p.publishedAt
                )
            })
        }

        hydrated to payload.hasMore
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { err ->
            if (page == 0) {
                val cached = cacheDao.observeFeedPosts(tab.apiValue).first()
                if (cached.isNotEmpty()) {
                    val mapped = cached.map { c ->
                        Post(
                            id = c.id,
                            authorId = c.authorId,
                            authorUsername = c.authorUsername,
                            authorDisplayName = c.authorDisplayName,
                            authorAvatarPath = c.authorAvatarPath,
                            authorIsVerified = c.authorIsVerified,
                            postType = c.postType,
                            title = c.title,
                            content = c.content,
                            hashtags = c.hashtagsCsv.split(",").filter { it.isNotBlank() },
                            likeCount = c.likeCount,
                            dislikeCount = c.dislikeCount,
                            commentCount = c.commentCount,
                            viewCount = c.viewCount,
                            publishedAt = c.publishedAt
                        )
                    }
                    return AppResult.Success(mapped to false)
                }
            }
            AppResult.Error(err.localizedMessage ?: "Failed to load feed.", err)
        }
    )

    private val postColumns = Columns.raw(
        """
        id, author_id, post_type, title, content, hashtags, visibility, status,
        like_count, dislike_count, comment_count, view_count, share_count, published_at, created_at,
        author:profiles!posts_author_id_fkey(id, username, display_name, avatar_path, is_verified),
        post_social_links(id, platform, url, label, display_order, clicks_count),
        post_media(id, storage_path, thumbnail_path, display_order),
        post_categories(category_id, category:categories(id, slug, name))
        """.trimIndent()
    )

    override suspend fun getPostDetails(postId: String): AppResult<Post> = runCatching {
        val client = provider.requireClient()
        val dto = client.postgrest["posts"]
            .select(columns = postColumns) {
                filter { eq("id", postId) }
            }
            .decodeSingle<PostDto>()
        hydratePostMedia(listOf(dto)).first()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to load post details.", it) }
    )

    override suspend fun getUserPosts(userId: String): AppResult<List<Post>> = runCatching {
        val client = provider.requireClient()
        val dtos = client.postgrest["posts"]
            .select(columns = postColumns) {
                filter {
                    eq("author_id", userId)
                    eq("status", "published")
                }
                order("published_at", Order.DESCENDING)
            }
            .decodeList<PostDto>()
        hydratePostMedia(dtos)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to load user posts.", it) }
    )

    override suspend fun getBookmarkedPosts(): AppResult<List<Post>> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val bookmarkIds = client.postgrest["bookmarks"]
            .select {
                filter { eq("user_id", uid) }
                order("created_at", Order.DESCENDING)
            }
            .decodeList<BookmarkRowDto>()
            .map { it.post_id }

        if (bookmarkIds.isEmpty()) emptyList()
        else {
            val dtos = client.postgrest["posts"]
                .select(columns = postColumns) {
                    filter { isIn("id", bookmarkIds) }
                }
                .decodeList<PostDto>()
            hydratePostMedia(dtos).map { it.copy(isBookmarked = true) }
        }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to load bookmarks.", it) }
    )

    override suspend fun createAndPublishPost(input: CreatePostInput): AppResult<Post> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")

        // Validate external links if provided
        input.externalLinks.forEach { (_, rawUrl, _) ->
            val err = UrlValidator.validateExternalUrl(rawUrl)
            require(err == null) { err ?: "Invalid external URL" }
        }

        val cleanTags = input.hashtags
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.matches(Regex("^[a-z0-9_]{2,30}$")) }
            .distinct()
            .take(12)

        // 1. Insert post initially in 'draft' state (enforced by DB RLS)
        val draftPost = client.postgrest["posts"].insert(
            buildJsonObject {
                put("author_id", uid)
                put("post_type", input.postType)
                if (!input.title.isNullOrBlank()) put("title", input.title.trim())
                put("content", input.content.trim())
                put("hashtags", JsonArray(cleanTags.map { JsonPrimitive(it) }))
                put("visibility", input.visibility)
                put("status", "draft")
            }
        ) { select() }.decodeSingle<PostDto>()

        // 2. Attach post categories
        if (input.categoryIds.isNotEmpty()) {
            client.postgrest["post_categories"].insert(
                input.categoryIds.distinct().map { catId ->
                    buildJsonObject {
                        put("post_id", draftPost.id)
                        put("category_id", catId)
                    }
                }
            )
        }

        // 3. Attach external social links
        if (input.externalLinks.isNotEmpty()) {
            client.postgrest["post_social_links"].insert(
                input.externalLinks.mapIndexed { idx, (platform, url, label) ->
                    buildJsonObject {
                        put("post_id", draftPost.id)
                        put("platform", platform)
                        put("url", url.trim())
                        if (!label.isNullOrBlank()) put("label", label.trim())
                        put("display_order", idx)
                    }
                }
            )
        }

        // 4. Upload images to private bucket under USER_UUID/posts/POST_UUID/
        input.imageBytesList.forEachIndexed { idx, bytes ->
            val path = "$uid/posts/${draftPost.id}/${UUID.randomUUID()}.jpg"
            client.storage.from("socialpost-media").upload(path, bytes)
            client.postgrest["post_media"].insert(
                buildJsonObject {
                    put("post_id", draftPost.id)
                    put("uploader_id", uid)
                    put("storage_path", path)
                    put("media_type", "image")
                    put("mime_type", "image/jpeg")
                    put("size_bytes", bytes.size.toLong())
                    put("display_order", idx)
                }
            )
        }

        if (input.saveAsDraft) {
            return@runCatching draftPost.toDomain()
        }

        // 5. Publish through trusted Edge Function validation
        val publishResp = client.functions.invoke(
            function = "publish-post",
            body = buildJsonObject { put("post_id", draftPost.id) }
        )
        publishResp.body<PublishPostResponseDto>().post.toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to create post.", it) }
    )

    override suspend fun deletePost(postId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["posts"].delete {
            filter {
                eq("id", postId)
                eq("author_id", uid)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to delete post.", it) }
    )

    override suspend fun archivePost(postId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["posts"].update(buildJsonObject { put("status", "archived") }) {
            filter {
                eq("id", postId)
                eq("author_id", uid)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to archive post.", it) }
    )

    override suspend fun reactToPost(postId: String, reactionType: String?): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        if (reactionType == null) {
            client.postgrest["post_reactions"].delete {
                filter {
                    eq("post_id", postId)
                    eq("user_id", uid)
                }
            }
        } else {
            client.postgrest["post_reactions"].upsert(
                buildJsonObject {
                    put("post_id", postId)
                    put("user_id", uid)
                    put("reaction_type", reactionType)
                }
            ) {
                onConflict = "post_id,user_id"
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to update reaction.", it) }
    )

    override suspend fun toggleBookmark(postId: String, currentlyBookmarked: Boolean): AppResult<Boolean> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        if (currentlyBookmarked) {
            client.postgrest["bookmarks"].delete {
                filter {
                    eq("user_id", uid)
                    eq("post_id", postId)
                }
            }
            false
        } else {
            client.postgrest["bookmarks"].insert(
                buildJsonObject {
                    put("user_id", uid)
                    put("post_id", postId)
                }
            )
            true
        }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to update bookmark.", it) }
    )

    override suspend fun getComments(postId: String): AppResult<List<Comment>> = runCatching {
        val client = provider.requireClient()
        client.postgrest["comments"]
            .select(
                columns = Columns.raw(
                    "id, post_id, author_id, parent_comment_id, content, is_edited, created_at, " +
                        "author:profiles!comments_author_id_fkey(id, username, display_name, avatar_path, is_verified)"
                )
            ) {
                filter { eq("post_id", postId) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<CommentDto>()
            .map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to load comments.", it) }
    )

    override suspend fun addComment(postId: String, content: String, parentCommentId: String?): AppResult<Comment> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val trimmed = content.trim()
        require(trimmed.isNotEmpty()) { "Comment cannot be empty." }

        val dto = client.postgrest["comments"].insert(
            buildJsonObject {
                put("post_id", postId)
                put("author_id", uid)
                if (!parentCommentId.isNullOrBlank()) put("parent_comment_id", parentCommentId)
                put("content", trimmed)
            }
        ) {
            select(
                columns = Columns.raw(
                    "id, post_id, author_id, parent_comment_id, content, is_edited, created_at, " +
                        "author:profiles!comments_author_id_fkey(id, username, display_name, avatar_path, is_verified)"
                )
            )
        }.decodeSingle<CommentDto>()
        dto.toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to post comment.", it) }
    )

    override suspend fun deleteComment(commentId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["comments"].delete {
            filter {
                eq("id", commentId)
                eq("author_id", uid)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to delete comment.", it) }
    )

    override suspend fun recordPostView(postId: String, source: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.functions.invoke(
            function = "record-post-view",
            body = buildJsonObject {
                put("post_id", postId)
                put("source", source)
            }
        )
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "View tracking failed", it) }
    )

    override suspend fun recordExternalLinkClick(
        creatorId: String,
        platform: String,
        source: String,
        postId: String?,
        socialLinkId: String?,
        postSocialLinkId: String?
    ): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        client.functions.invoke(
            function = "record-link-click",
            body = buildJsonObject {
                put("creator_id", creatorId)
                put("platform", platform)
                put("source", source)
                if (postId != null) put("post_id", postId)
                if (socialLinkId != null) put("social_link_id", socialLinkId)
                if (postSocialLinkId != null) put("post_social_link_id", postSocialLinkId)
            }
        )
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Link click tracking failed", it) }
    )
}
