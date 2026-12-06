package app.socialpost.android.data.repository

import app.socialpost.android.core.common.AppResult
import app.socialpost.android.core.network.SupabaseClientProvider
import app.socialpost.android.data.remote.AnalyticsResponseDto
import app.socialpost.android.data.remote.DiscoverResponseDto
import app.socialpost.android.data.remote.NotificationDto
import app.socialpost.android.data.remote.ReportResponseDto
import app.socialpost.android.data.remote.SearchResponseDto
import app.socialpost.android.data.remote.toDomain
import app.socialpost.android.domain.model.AppNotification
import app.socialpost.android.domain.model.CreatorAnalytics
import app.socialpost.android.domain.model.DiscoverBundle
import app.socialpost.android.domain.model.SearchResult
import app.socialpost.android.domain.repository.DiscoveryAndSafetyRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.call.body
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiscoveryAndSafetyRepositoryImpl @Inject constructor(
    private val provider: SupabaseClientProvider
) : DiscoveryAndSafetyRepository {

    override suspend fun getDiscover(): AppResult<DiscoverBundle> = runCatching {
        val client = provider.requireClient()
        val resp = client.functions.invoke(function = "get-discover")
        resp.body<DiscoverResponseDto>().toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load Discover.", it) }
    )

    override suspend fun search(
        query: String,
        accountType: String?,
        categorySlug: String?
    ): AppResult<SearchResult> = runCatching {
        val client = provider.requireClient()
        val resp = client.functions.invoke(
            function = "search-creators",
            body = buildJsonObject {
                put("query", query.trim())
                if (!accountType.isNullOrBlank()) put("account_type", accountType)
                if (!categorySlug.isNullOrBlank()) put("category_slug", categorySlug)
                put("limit", 25)
            }
        )
        resp.body<SearchResponseDto>().toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Search failed.", it) }
    )

    override suspend fun getNotifications(): AppResult<List<AppNotification>> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["notifications"]
            .select {
                filter { eq("recipient_id", uid) }
                order("created_at", Order.DESCENDING)
                limit(50)
            }
            .decodeList<NotificationDto>()
            .map { it.toDomain() }
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to load notifications.", it) }
    )

    override suspend fun markNotificationRead(notificationId: String): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["notifications"].update(buildJsonObject { put("is_read", true) }) {
            filter {
                eq("id", notificationId)
                eq("recipient_id", uid)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to update notification.", it) }
    )

    override suspend fun markAllNotificationsRead(): AppResult<Unit> = runCatching {
        val client = provider.requireClient()
        val uid = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        client.postgrest["notifications"].update(buildJsonObject { put("is_read", true) }) {
            filter {
                eq("recipient_id", uid)
                eq("is_read", false)
            }
        }
        Unit
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to mark all notifications read.", it) }
    )

    override suspend fun getCreatorAnalytics(rangeDays: Int): AppResult<CreatorAnalytics> = runCatching {
        val client = provider.requireClient()
        val resp = client.functions.invoke(
            function = "get-creator-analytics",
            body = buildJsonObject { put("range_days", rangeDays) }
        )
        resp.body<AnalyticsResponseDto>().toDomain()
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Unable to load creator analytics.", it) }
    )

    override suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
        involvesMinor: Boolean
    ): AppResult<String> = runCatching {
        val client = provider.requireClient()
        val resp = client.functions.invoke(
            function = "moderate-content",
            body = buildJsonObject {
                put("target_type", targetType)
                put("target_id", targetId)
                put("reason", reason)
                put("details", details.trim())
                put("involves_minor", involvesMinor)
            }
        )
        resp.body<ReportResponseDto>().reportId
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = { AppResult.Error(it.localizedMessage ?: "Failed to submit report.", it) }
    )
}
