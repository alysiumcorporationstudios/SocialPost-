package app.socialpost.android.core.network

import com.example.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.okhttp.OkHttp

object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL.trim()
    val publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()
    val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        .takeUnless { it.contains("YOUR_GOOGLE_WEB_CLIENT_ID", ignoreCase = true) }
        .orEmpty()

    val isConfigured: Boolean
        get() = url.startsWith("https://") &&
            !url.contains("your-project-ref", ignoreCase = true) &&
            publishableKey.isNotEmpty() &&
            !publishableKey.contains("YOUR_SUPABASE_PUBLISHABLE_KEY", ignoreCase = true)
}

class SupabaseClientProvider {
    val isConfigured: Boolean
        get() = SupabaseConfig.isConfigured

    val client: SupabaseClient? by lazy {
        if (!SupabaseConfig.isConfigured) {
            null
        } else {
            createSupabaseClient(
                supabaseUrl = SupabaseConfig.url,
                supabaseKey = SupabaseConfig.publishableKey
            ) {
                httpEngine = OkHttp.create()
                install(Auth) {
                    scheme = "socialpost"
                    host = "auth-callback"
                }
                install(Postgrest)
                install(Storage)
                install(Functions)
                install(Realtime)
            }
        }
    }

    fun requireClient(): SupabaseClient =
        client ?: throw IllegalStateException(
            "Supabase is not configured. Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets."
        )
}
