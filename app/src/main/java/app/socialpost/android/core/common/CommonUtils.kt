package app.socialpost.android.core.common

import java.net.URI
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : AppResult<Nothing>
}

object UrlValidator {
    private val blockedHosts = setOf("localhost", "127.0.0.1", "0.0.0.0", "169.254.169.254", "::1")

    fun validateExternalUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return "URL must be between 1 and 2048 characters."
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return "Invalid URL format."
        val scheme = parsed.scheme?.lowercase() ?: return "URL must start with https:// or http://"
        if (scheme != "https" && scheme != "http") {
            return "Only https:// or http:// links are permitted."
        }
        val rawHost = parsed.host?.lowercase()?.removeSurrounding("[", "]")
            ?: return "URL must include a valid domain name."
        if (rawHost in blockedHosts || rawHost.startsWith("10.") || rawHost.startsWith("192.168.")) {
            return "Local or private network URLs are not permitted."
        }
        if (!rawHost.contains(".")) return "Enter a complete domain (e.g., https://youtube.com/@handle)."
        return null
    }
}

object DateFormatters {
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
        .withZone(ZoneId.systemDefault())

    fun relativeTime(isoTimestamp: String?): String {
        if (isoTimestamp.isNullOrBlank()) return "Just now"
        return runCatching {
            val instant = Instant.parse(isoTimestamp)
            val now = Instant.now()
            val minutes = ChronoUnit.MINUTES.between(instant, now)
            when {
                minutes < 1 -> "Just now"
                minutes < 60 -> "${minutes}m ago"
                minutes < 1440 -> "${minutes / 60}h ago"
                minutes < 10080 -> "${minutes / 1440}d ago"
                else -> shortDateFormatter.format(instant)
            }
        }.getOrDefault("Recently")
    }
}

object SouthAfricaConstants {
    val countries = listOf(
        "South Africa", "Nigeria", "Kenya", "Ghana", "Namibia", "Botswana",
        "Zimbabwe", "United Kingdom", "United States", "Canada", "Australia", "Other"
    )

    val southAfricanProvinces = listOf(
        "Gauteng", "Western Cape", "KwaZulu-Natal", "Eastern Cape",
        "Free State", "Limpopo", "Mpumalanga", "North West", "Northern Cape"
    )

    val accountTypes = listOf(
        "personal" to "Personal",
        "creator" to "Creator",
        "influencer" to "Influencer",
        "business" to "Business"
    )

    val socialPlatforms = listOf(
        "tiktok" to "TikTok",
        "instagram" to "Instagram",
        "youtube" to "YouTube",
        "facebook" to "Facebook",
        "x" to "X (Twitter)",
        "twitch" to "Twitch",
        "linkedin" to "LinkedIn",
        "website" to "Website",
        "other" to "Other Link"
    )

    val reportReasons = listOf(
        "spam" to "Spam or misleading links",
        "harassment" to "Harassment or bullying",
        "hate_speech" to "Hate speech or discrimination",
        "nudity" to "Nudity or sexual content",
        "scam_fraud" to "Scam, phishing, or fraud",
        "impersonation" to "Impersonation",
        "minor_safety" to "Minor safety concern (Urgent)",
        "copyright" to "Copyright / IP violation",
        "other" to "Other policy violation"
    )
}
