package com.example.config

import com.example.BuildConfig

/**
 * Single central offline-first configuration for Law School Primus.
 * Sensitive IDs and endpoints are injected from environment variables / GitHub Secrets
 * via Gradle BuildConfig & Manifest placeholders (never committed in plain text).
 */
object AppConfig {
    val APPS_SCRIPT_URL: String
        get() = BuildConfig.APPS_SCRIPT_URL

    val CLARITY_PROJECT_ID: String
        get() = BuildConfig.CLARITY_PROJECT_ID

    val ADMOB_BANNER_ID: String
        get() = BuildConfig.ADMOB_BANNER_ID

    val ADMOB_REWARDED_ID: String
        get() = BuildConfig.ADMOB_REWARDED_ID

    const val ANDROID_PACKAGE_NAME = "com.aistudio.civilrecall.xyrtpq"
    const val APP_VERSION = "1.0.0"

    val PLAY_STORE_URL: String
        get() = "https://play.google.com/store/apps/details?id=$ANDROID_PACKAGE_NAME"

    fun isSafeHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val parsed = try {
            java.net.URI(trimmed)
        } catch (_: Exception) {
            return false
        }
        return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }
}
