package app.socialpost.android.data.repository

import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.core.network.SupabaseClientProvider
import app.socialpost.android.data.local.CachedCategoryEntity
import app.socialpost.android.data.local.SocialPostCacheDao
import app.socialpost.android.data.remote.CategoryDto
import app.socialpost.android.data.remote.ProfileDto
import app.socialpost.android.data.remote.SignedUrlResponseDto
import app.socialpost.android.data.remote.SocialLinkDto
import app.socialpost.android.data.remote.toDomain
import app.socialpost.android.domain.model.Category
import app.socialpost.android.domain.model.OnboardingInput
import app.socialpost.android.domain.model.SocialLink
import app.socialpost.android.domain.model.UserProfile
import app.socialpost.android.domain.repository.ProfileRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import io.ktor.client.call.body
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class FollowRowDto(
    val follower_id: String,
    val following_id: String
)

@Serializable
private data class BlockRowDto(
    val blocker_id: String,
    val blocked_id: String
)

@Serializable
private data class ProfileCategoryRowDto(
    val profile_id: String,
    val category_id: String
)

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val provider: SupabaseClientProvider,
    private val cacheDao: SocialPostCacheDao
) : ProfileRepository {

    private suspend fun resolveAvatarUrl(avatarPath: String?, profileId: String): String? {
        if (avatarPath.isNullOrBlank()) return null
        val client = provider.client ?: return null
        return runCatching {
            val res = client.functions.invoke(
                function = "generate-media-url",
                body = buildJsonObject {
                    put("storage_path", avatarPath)
                    put("profile_id", profileId)
                }
            )
            res.body<SignedUrlResponseDto>().signedUrl
        }.getOrNull()
    }

    override suspend fun getMyProfile(): AppResult<UserProfile> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val dto = client.postgrest["profiles"]
            .select { filter { eq("id", uid) } }
            .decodeSingle<ProfileDto>()
        val avatarUrl = resolveAvatarUrl(dto.avatarPath, dto.id)
        dto.toDomain(avatarUrl = avatarUrl, isFollowing = false)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load profile.", it) }
    )

    override suspend fun getProfileById(userId: String): AppResult<UserProfile> = runCatching {
        val client = provider.requireClient()
        val myId = client.auth.currentUserOrNull()?.id
        val dto = client.postgrest["profiles"]
            .select { filter { eq("id", userId) } }
            .decodeSingle<ProfileDto>()
        val isFollowing = if (myId != null && myId != userId) {
            client.postgrest["follows"]
                .select {
                    filter {
                        eq("follower_id", myId)
                        eq("following_id", userId)
                    }
                }
                .decodeList<FollowRowDto>()
                .isNotEmpty()
        } else {
            false
        }
        val avatarUrl = resolveAvatarUrl(dto.avatarPath, dto.id)
        dto.toDomain(avatarUrl = avatarUrl, isFollowing = isFollowing)
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Profile not accessible or private.", it) }
    )

    override suspend fun getCategories(): AppResult<List<Category>> = runCatching {
        val client = provider.requireClient()
        val dtos = client.postgrest["categories"]
            .select {
                filter { eq("is_active", true) }
                order("sort_order", Order.ASCENDING)
            }
            .decodeList<CategoryDto>()
        cacheDao.upsertCategories(dtos.map {
            CachedCategoryEntity(it.id, it.slug, it.name, it.description, it.iconName, it.sortOrder)
        })
        dtos.map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { err ->
            val cached = cacheDao.observeCategories().first()
            if (cached.isNotEmpty()) {
                AppResult.Success(cached.map {
                    Category(it.id, it.slug, it.name, it.description, it.iconName, it.sortOrder)
                })
            } else {
                AppResult.Error(err.localizedMessage ?: "Unable to load categories.", err)
            }
        }
    )

    override suspend fun getMyInterestCategoryIds(): AppResult<List<String>> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["profile_categories"]
            .select { filter { eq("profile_id", uid) } }
            .decodeList<ProfileCategoryRowDto>()
            .map { it.category_id }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load interests.", it) }
    )

    override suspend fun completeOnboarding(input: OnboardingInput): AppResult<UserProfile> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")

        val cleanUsername = input.username.trim().lowercase()
        require(Regex("^[a-z0-9_]{3,30}$").matches(cleanUsername)) {
            "Username must be 3-30 lowercase letters, numbers, or underscores."
        }
        require(input.popiaConsentAccepted) {
            "Please accept the POPIA privacy notice and terms to continue."
        }

        var uploadedAvatarPath: String? = null
        if (input.avatarBytes != null) {
            val path = "$uid/avatars/${UUID.randomUUID()}.jpg"
            client.storage.from("socialpost-media").upload(path, input.avatarBytes)
            uploadedAvatarPath = path
        }

        val updateBody = buildJsonObject {
            put("username", cleanUsername)
            put("display_name", input.displayName.trim())
            put("bio", input.bio.trim())
            put("account_type", input.accountType)
            put("country", input.country.trim())
            put("province", input.province.trim())
            put("is_public", input.isPublic)
            put("onboarding_completed", true)
            put("popia_consent_accepted", true)
            put("popia_consent_at", Instant.now().toString())
            if (uploadedAvatarPath != null) put("avatar_path", uploadedAvatarPath)
        }

        val updated = client.postgrest["profiles"].update(updateBody) {
            filter { eq("id", uid) }
            select()
        }.decodeSingle<ProfileDto>()

        // Save selected interest categories
        client.postgrest["profile_categories"].delete {
            filter { eq("profile_id", uid) }
        }
        if (input.selectedCategoryIds.isNotEmpty()) {
            val rows = input.selectedCategoryIds.distinct().map { catId ->
                buildJsonObject {
                    put("profile_id", uid)
                    put("category_id", catId)
                }
            }
            client.postgrest["profile_categories"].insert(rows)
        }

        // Save initial external social links (validated)
        input.initialSocialLinks.forEachIndexed { idx, (platform, rawUrl) ->
            val err = UrlValidator.validateExternalUrl(rawUrl)
            if (err == null) {
                client.postgrest["social_links"].insert(
                    buildJsonObject {
                        put("profile_id", uid)
                        put("platform", platform)
                        put("url", rawUrl.trim())
                        put("display_order", idx)
                        put("is_active", true)
                    }
                )
            }
        }

        updated.toDomain(avatarUrl = resolveAvatarUrl(updated.avatarPath, uid))
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Could not save onboarding details.", it) }
    )

    override suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        accountType: String,
        country: String,
        province: String,
        isPublic: Boolean,
        isMinorSafeMode: Boolean,
        avatarBytes: ByteArray?
    ): AppResult<UserProfile> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val cleanUsername = username.trim().lowercase()
        require(Regex("^[a-z0-9_]{3,30}$").matches(cleanUsername)) {
            "Username must be 3-30 lowercase letters, numbers, or underscores."
        }

        var uploadedAvatarPath: String? = null
        if (avatarBytes != null) {
            val path = "$uid/avatars/${UUID.randomUUID()}.jpg"
            client.storage.from("socialpost-media").upload(path, avatarBytes)
            uploadedAvatarPath = path
        }

        val updated = client.postgrest["profiles"].update(
            buildJsonObject {
                put("username", cleanUsername)
                put("display_name", displayName.trim())
                put("bio", bio.trim())
                put("account_type", accountType)
                put("country", country.trim())
                put("province", province.trim())
                put("is_public", isPublic)
                put("is_minor_safe_mode", isMinorSafeMode)
                if (uploadedAvatarPath != null) put("avatar_path", uploadedAvatarPath)
            }
        ) {
            filter { eq("id", uid) }
            select()
        }.decodeSingle<ProfileDto>()

        updated.toDomain(avatarUrl = resolveAvatarUrl(updated.avatarPath, uid))
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to update profile.", it) }
    )

    override suspend fun getSocialLinks(profileId: String): AppResult<List<SocialLink>> = runCatching {
        val client = provider.requireClient()
        client.postgrest["social_links"]
            .select {
                filter { eq("profile_id", profileId) }
                order("display_order", Order.ASCENDING)
            }
            .decodeList<SocialLinkDto>()
            .map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load social links.", it) }
    )

    override suspend fun upsertSocialLink(
        id: String?,
        platform: String,
        url: String,
        customLabel: String?,
        displayOrder: Int,
        isActive: Boolean
    ): AppResult<SocialLink> = runCatching {
        val urlErr = UrlValidator.validateExternalUrl(url)
        require(urlErr == null) { urlErr ?: "Invalid URL" }
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")

        val dto = if (id == null) {
            client.postgrest["social_links"].insert(
                buildJsonObject {
                    put("profile_id", uid)
                    put("platform", platform)
                    put("url", url.trim())
                    if (!customLabel.isNullOrBlank()) put("custom_label", customLabel.trim())
                    put("display_order", displayOrder)
                    put("is_active", isActive)
                }
            ) { select() }.decodeSingle<SocialLinkDto>()
        } else {
            client.postgrest["social_links"].update(
                buildJsonObject {
                    put("platform", platform)
                    put("url", url.trim())
                    if (customLabel.isNullOrBlank()) put("custom_label", null as String?) else put("custom_label", customLabel.trim())
                    put("display_order", displayOrder)
                    put("is_active", isActive)
                }
            ) {
                filter {
                    eq("id", id)
                    eq("profile_id", uid)
                }
                select()
            }.decodeSingle<SocialLinkDto>()
        }
        dto.toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Could not save social link.", it) }
    )

    override suspend fun deleteSocialLink(linkId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["social_links"].delete {
            filter {
                eq("id", linkId)
                eq("profile_id", uid)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Could not delete social link.", it) }
    )

    override suspend fun toggleFollow(targetUserId: String, currentlyFollowing: Boolean): AppResult<Boolean> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        require(uid != targetUserId) { "You cannot follow yourself." }

        if (currentlyFollowing) {
            client.postgrest["follows"].delete {
                filter {
                    eq("follower_id", uid)
                    eq("following_id", targetUserId)
                }
            }
            false
        } else {
            client.postgrest["follows"].insert(
                buildJsonObject {
                    put("follower_id", uid)
                    put("following_id", targetUserId)
                }
            )
            runCatching {
                client.functions.invoke(
                    function = "create-notification",
                    body = buildJsonObject {
                        put("recipient_id", targetUserId)
                        put("type", "follow")
                        put("title", "New follower on SocialPost")
                        put("body", "Someone started following your creator profile.")
                        put("entity_type", "profile")
                        put("entity_id", uid)
                    }
                )
            }
            true
        }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to update follow state.", it) }
    )

    override suspend fun getFollowers(userId: String): AppResult<List<UserProfile>> = runCatching {
        val client = provider.requireClient()
        val rows = client.postgrest["follows"]
            .select { filter { eq("following_id", userId) } }
            .decodeList<FollowRowDto>()
        val ids = rows.map { it.follower_id }
        if (ids.isEmpty()) emptyList()
        else client.postgrest["profiles"]
            .select { filter { isIn("id", ids) } }
            .decodeList<ProfileDto>()
            .map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load followers.", it) }
    )

    override suspend fun getFollowing(userId: String): AppResult<List<UserProfile>> = runCatching {
        val client = provider.requireClient()
        val rows = client.postgrest["follows"]
            .select { filter { eq("follower_id", userId) } }
            .decodeList<FollowRowDto>()
        val ids = rows.map { it.following_id }
        if (ids.isEmpty()) emptyList()
        else client.postgrest["profiles"]
            .select { filter { isIn("id", ids) } }
            .decodeList<ProfileDto>()
            .map { it.toDomain(isFollowing = true) }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load following list.", it) }
    )

    override suspend fun getBlockedUsers(): AppResult<List<UserProfile>> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val rows = client.postgrest["blocks"]
            .select { filter { eq("blocker_id", uid) } }
            .decodeList<BlockRowDto>()
        val ids = rows.map { it.blocked_id }
        if (ids.isEmpty()) emptyList()
        else client.postgrest["profiles"]
            .select { filter { isIn("id", ids) } }
            .decodeList<ProfileDto>()
            .map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load blocked accounts.", it) }
    )

    override suspend fun blockUser(targetUserId: String, reason: String?): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["blocks"].insert(
            buildJsonObject {
                put("blocker_id", uid)
                put("blocked_id", targetUserId)
                if (!reason.isNullOrBlank()) put("reason", reason.trim())
            }
        )
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to block user.", it) }
    )

    override suspend fun unblockUser(targetUserId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["blocks"].delete {
            filter {
                eq("blocker_id", uid)
                eq("blocked_id", targetUserId)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to unblock user.", it) }
    )

    override suspend fun requestPopiaDataExport(): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["user_export_requests"].insert(
            buildJsonObject {
                put("user_id", uid)
                put("status", "pending")
            }
        )
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to request data export.", it) }
    )
}
