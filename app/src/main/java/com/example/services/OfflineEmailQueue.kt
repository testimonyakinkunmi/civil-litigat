package com.example.services

import android.content.Context
import com.example.config.AppConfig
import com.example.data.LawsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class QueuedEmailRecord(
    val email: String,
    val timestamp: Long,
    val appVersion: String,
    val deviceId: String,
    val synced: Boolean,
    val skipSync: Boolean,
    val retryCount: Int,
    val nextRetryAt: Long
)

data class CachedStudyTip(
    val title: String,
    val body: String
)

/**
 * Offline-first email capture queue & auto-sync engine for Google Apps Script.
 * - Normalizes & deduplicates email addresses locally.
 * - Respects explicit opt-out (skipSync).
 * - Safely no-ops when APPS_SCRIPT_URL is blank or non-HTTPS.
 * - Requires HTTP 2xx AND JSON {"status":"ok"} before marking synced = true
 *   so HTML redirect/login pages never register as false-positive syncs.
 */
class OfflineEmailQueue(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val syncMutex = Mutex()
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun enqueueEmail(rawEmail: String, skipSync: Boolean): Boolean {
        val targetUrl = AppConfig.APPS_SCRIPT_URL.trim()
        if (targetUrl.isBlank() || !LawsCatalog.isSafeHttpsUrl(targetUrl)) return false

        val normalized = normalizeEmail(rawEmail)
        if (!isValidEmail(normalized)) return false

        val existing = getQueuedRecord()
        if (existing != null && existing.email == normalized && existing.synced && !skipSync) {
            return true
        }

        getOrCreateDeviceId()
        prefs.edit()
            .putString(KEY_EMAIL, normalized)
            .putLong(KEY_TIMESTAMP, System.currentTimeMillis())
            .putString(KEY_APP_VERSION, AppConfig.APP_VERSION)
            .putBoolean(KEY_SYNCED, false)
            .putBoolean(KEY_SKIP_SYNC, skipSync)
            .putInt(KEY_RETRY_COUNT, 0)
            .putLong(KEY_NEXT_RETRY_AT, 0L)
            .apply()
        return true
    }

    fun getQueuedRecord(): QueuedEmailRecord? {
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        return QueuedEmailRecord(
            email = email,
            timestamp = prefs.getLong(KEY_TIMESTAMP, 0L),
            appVersion = prefs.getString(KEY_APP_VERSION, AppConfig.APP_VERSION) ?: AppConfig.APP_VERSION,
            deviceId = getOrCreateDeviceId(),
            synced = prefs.getBoolean(KEY_SYNCED, false),
            skipSync = prefs.getBoolean(KEY_SKIP_SYNC, false),
            retryCount = prefs.getInt(KEY_RETRY_COUNT, 0),
            nextRetryAt = prefs.getLong(KEY_NEXT_RETRY_AT, 0L)
        )
    }

    fun getCachedStudyTip(): CachedStudyTip? {
        val dismissed = prefs.getBoolean(KEY_TIP_DISMISSED, false)
        if (dismissed) return null
        val body = prefs.getString(KEY_TIP_BODY, null)?.trim().orEmpty()
        if (body.isBlank()) return null
        val title = prefs.getString(KEY_TIP_TITLE, "Bar Study Tip")?.trim().ifNullOrBlank { "Bar Study Tip" }
        return CachedStudyTip(title = title, body = body)
    }

    fun dismissCachedStudyTip() {
        prefs.edit().putBoolean(KEY_TIP_DISMISSED, true).apply()
    }

    fun clearLocalQueue() {
        prefs.edit()
            .remove(KEY_EMAIL)
            .remove(KEY_TIMESTAMP)
            .remove(KEY_SYNCED)
            .remove(KEY_SKIP_SYNC)
            .remove(KEY_RETRY_COUNT)
            .remove(KEY_NEXT_RETRY_AT)
            .apply()
    }

    suspend fun syncIfNeeded(isOnline: Boolean): Boolean {
        if (!isOnline) return false
        val targetUrl = AppConfig.APPS_SCRIPT_URL.trim()
        if (targetUrl.isBlank() || !LawsCatalog.isSafeHttpsUrl(targetUrl)) return false

        return syncMutex.withLock {
            val record = getQueuedRecord() ?: return@withLock false
            val now = System.currentTimeMillis()
            if (!shouldAttemptSync(record, now)) return@withLock false

            withContext(Dispatchers.IO) {
                try {
                    val payload = JSONObject().apply {
                        put("email", record.email)
                        put("appVersion", record.appVersion)
                        put("deviceId", record.deviceId)
                    }.toString()

                    val mediaType = "text/plain;charset=utf-8".toMediaType()
                    val request = Request.Builder()
                        .url(targetUrl)
                        .post(payload.toRequestBody(mediaType))
                        .build()

                    httpClient.newCall(request).execute().use { response ->
                        val responseBody = response.body?.string()
                        if (isSuccessfulAppsScriptResponse(response.code, responseBody)) {
                            prefs.edit()
                                .putBoolean(KEY_SYNCED, true)
                                .putInt(KEY_RETRY_COUNT, 0)
                                .putLong(KEY_NEXT_RETRY_AT, 0L)
                                .apply()
                            true
                        } else {
                            recordFailureWithBackoff(record.retryCount, now)
                            false
                        }
                    }
                } catch (_: Exception) {
                    recordFailureWithBackoff(record.retryCount, now)
                    false
                }
            }
        }
    }

    suspend fun fetchOptionalStudyTipIfOnline(isOnline: Boolean): CachedStudyTip? {
        if (!isOnline) return getCachedStudyTip()
        val targetUrl = AppConfig.APPS_SCRIPT_URL.trim()
        if (targetUrl.isBlank() || !LawsCatalog.isSafeHttpsUrl(targetUrl)) return getCachedStudyTip()

        val now = System.currentTimeMillis()
        val lastFetched = prefs.getLong(KEY_TIP_LAST_FETCH, 0L)
        if (now - lastFetched < TIP_FETCH_COOLDOWN_MS) return getCachedStudyTip()

        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(targetUrl)
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    prefs.edit().putLong(KEY_TIP_LAST_FETCH, now).apply()
                    if (!response.isSuccessful) return@withContext getCachedStudyTip()
                    val bodyStr = response.body?.string()?.trim().orEmpty()
                    if (!bodyStr.startsWith("{")) return@withContext getCachedStudyTip()
                    val json = JSONObject(bodyStr)
                    val tipBody = json.optString("tip", json.optString("message", "")).trim()
                    val tipTitle = json.optString("title", "Weekly Bar Study Tip").trim().ifBlank { "Weekly Bar Study Tip" }
                    if (tipBody.length in 10..280) {
                        val prevBody = prefs.getString(KEY_TIP_BODY, "")
                        prefs.edit()
                            .putString(KEY_TIP_TITLE, tipTitle)
                            .putString(KEY_TIP_BODY, tipBody)
                            .apply {
                                if (prevBody != tipBody) putBoolean(KEY_TIP_DISMISSED, false)
                            }
                            .apply()
                    }
                }
            } catch (_: Exception) {
                // Silent fail when doGet is not configured or network drops
            }
            getCachedStudyTip()
        }
    }

    private fun recordFailureWithBackoff(previousRetries: Int, nowMs: Long) {
        val nextRetryCount = previousRetries + 1
        val delayMs = computeBackoffDelayMs(nextRetryCount)
        prefs.edit()
            .putInt(KEY_RETRY_COUNT, nextRetryCount)
            .putLong(KEY_NEXT_RETRY_AT, nowMs + delayMs)
            .apply()
    }

    private fun String?.ifNullOrBlank(default: () -> String): String =
        if (this.isNullOrBlank()) default() else this

    companion object {
        private const val PREFS_NAME = "primus_email_sync_queue"
        private const val KEY_EMAIL = "queued_email"
        private const val KEY_TIMESTAMP = "queued_timestamp"
        private const val KEY_APP_VERSION = "queued_app_version"
        private const val KEY_DEVICE_ID = "device_uuid"
        private const val KEY_SYNCED = "queued_synced"
        private const val KEY_SKIP_SYNC = "queued_skip_sync"
        private const val KEY_RETRY_COUNT = "queued_retry_count"
        private const val KEY_NEXT_RETRY_AT = "queued_next_retry_at"

        private const val KEY_TIP_TITLE = "cached_tip_title"
        private const val KEY_TIP_BODY = "cached_tip_body"
        private const val KEY_TIP_LAST_FETCH = "cached_tip_last_fetch"
        private const val KEY_TIP_DISMISSED = "cached_tip_dismissed"
        private const val TIP_FETCH_COOLDOWN_MS = 24L * 60L * 60L * 1000L

        const val MAX_RETRY_ATTEMPTS = 5

        private val EMAIL_REGEX = Regex(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
        )

        fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.ROOT)

        fun isValidEmail(raw: String): Boolean {
            val clean = normalizeEmail(raw)
            return clean.length in 5..254 && EMAIL_REGEX.matches(clean)
        }

        /**
         * Verifies HTTP 2xx AND valid JSON object payload containing {"status":"ok"}
         * so HTML login/redirect pages from Apps Script never register as successful syncs.
         */
        fun isSuccessfulAppsScriptResponse(httpCode: Int, responseBody: String?): Boolean {
            if (httpCode !in 200..299) return false
            val s = responseBody?.trim().orEmpty()
            if (!s.startsWith("{") || !s.endsWith("}")) return false

            var i = 1
            val n = s.length
            fun skipWs() {
                while (i < n && s[i].isWhitespace()) i++
            }
            fun readJsonString(): String? {
                if (i >= n || s[i] != '"') return null
                i++
                val sb = StringBuilder()
                while (i < n) {
                    val c = s[i++]
                    when (c) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (i >= n) return null
                            val esc = s[i++]
                            when (esc) {
                                '"', '\\', '/' -> sb.append(esc)
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'u' -> {
                                    if (i + 4 > n) return null
                                    val code = s.substring(i, i + 4).toIntOrNull(16) ?: return null
                                    sb.append(code.toChar())
                                    i += 4
                                }
                                else -> return null
                            }
                        }
                        else -> sb.append(c)
                    }
                }
                return null
            }
            fun skipValue(): Boolean {
                skipWs()
                if (i >= n) return false
                return when (s[i]) {
                    '"' -> readJsonString() != null
                    '{', '[' -> {
                        val open = s[i]
                        val close = if (open == '{') '}' else ']'
                        var depth = 0
                        while (i < n) {
                            when (s[i]) {
                                '"' -> if (readJsonString() == null) return false
                                open -> { depth++; i++ }
                                close -> {
                                    depth--; i++
                                    if (depth == 0) return true
                                }
                                else -> i++
                            }
                        }
                        false
                    }
                    else -> {
                        val start = i
                        while (i < n && s[i] != ',' && s[i] != '}' && !s[i].isWhitespace()) i++
                        val token = s.substring(start, i)
                        token == "true" || token == "false" || token == "null" ||
                            token.toDoubleOrNull() != null
                    }
                }
            }

            var statusOk = false
            skipWs()
            if (i < n && s[i] == '}') return false
            while (i < n) {
                skipWs()
                val key = readJsonString() ?: return false
                skipWs()
                if (i >= n || s[i] != ':') return false
                i++
                skipWs()
                if (key == "status" && i < n && s[i] == '"') {
                    val value = readJsonString() ?: return false
                    if (value.trim().equals("ok", ignoreCase = true)) {
                        statusOk = true
                    }
                } else {
                    if (!skipValue()) return false
                }
                skipWs()
                if (i >= n) return false
                when (s[i]) {
                    ',' -> i++
                    '}' -> {
                        i++
                        skipWs()
                        return statusOk && i == n
                    }
                    else -> return false
                }
            }
            return false
        }

        fun computeBackoffDelayMs(retryAttempt: Int): Long {
            return when (retryAttempt) {
                1 -> 60_000L            // 1 min
                2 -> 5L * 60_000L       // 5 min
                3 -> 15L * 60_000L      // 15 min
                4 -> 60L * 60_000L      // 1 hour
                else -> 4L * 3_600_000L // 4 hours
            }
        }

        fun shouldAttemptSync(record: QueuedEmailRecord, nowMs: Long): Boolean {
            if (record.synced || record.skipSync) return false
            if (record.retryCount >= MAX_RETRY_ATTEMPTS) return false
            if (nowMs < record.nextRetryAt) return false
            return isValidEmail(record.email)
        }
    }
}
