package com.example.services

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.config.AppConfig
import com.example.data.LawsCatalog
import com.google.android.gms.ads.MobileAds
import com.google.android.play.core.review.ReviewManagerFactory
import com.microsoft.clarity.Clarity
import com.microsoft.clarity.ClarityConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Coordinates offline-safe Microsoft Clarity initialization, Google Mobile Ads initialization,
 * and delayed positive-momentum Google Play In-App Review triggering.
 */
class ReviewAndTelemetryManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun incrementLaunchCount(): Int {
        val next = prefs.getInt(KEY_LAUNCH_COUNT, 0) + 1
        prefs.edit().putInt(KEY_LAUNCH_COUNT, next).apply()
        return next
    }

    fun incrementCompletedActions(): Int {
        val next = prefs.getInt(KEY_COMPLETED_ACTIONS, 0) + 1
        prefs.edit().putInt(KEY_COMPLETED_ACTIONS, next).apply()
        return next
    }

    fun getLaunchCount(): Int = prefs.getInt(KEY_LAUNCH_COUNT, 0)

    fun getCompletedActionsCount(): Int = prefs.getInt(KEY_COMPLETED_ACTIONS, 0)

    fun getLastReviewPromptAt(): Long = prefs.getLong(KEY_LAST_REVIEW_PROMPT_AT, 0L)

    /**
     * Triggers native Google Play In-App Review strictly when:
     * 1) Device is online (never burns the 60-day cooldown offline),
     * 2) User just hit a positive study milestone (score >= 70%, completed flashcard deck, or Arena win),
     * 3) launchCount >= 4 AND completedActionsCount >= 5,
     * 4) At least 60 days have elapsed since the last successful prompt.
     * Shows ZERO pre-screening survey questions.
     */
    fun maybeRequestInAppReview(
        activity: Activity,
        isOnline: Boolean,
        isPositiveMilestone: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (!isEligibleForReview(
                launchCount = getLaunchCount(),
                completedActionsCount = getCompletedActionsCount(),
                lastReviewPromptAt = getLastReviewPromptAt(),
                nowMs = now,
                isOnline = isOnline,
                isPositiveMilestone = isPositiveMilestone
            )
        ) {
            return
        }

        try {
            val reviewManager = ReviewManagerFactory.create(activity)
            val request = reviewManager.requestReviewFlow()
            request.addOnCompleteListener { task ->
                if (!task.isSuccessful) return@addOnCompleteListener
                val reviewInfo = task.result ?: return@addOnCompleteListener
                if (activity.isFinishing || activity.isDestroyed) return@addOnCompleteListener

                // Record cooldown only after Google Play successfully returned a review flow online
                prefs.edit().putLong(KEY_LAST_REVIEW_PROMPT_AT, System.currentTimeMillis()).apply()
                try {
                    reviewManager.launchReviewFlow(activity, reviewInfo)
                } catch (_: Exception) {
                    // Fail silently if suppressed by Play Store or activity state
                }
            }
        } catch (_: Exception) {
            // Fail silently offline or on devices without Play Services
        }
    }

    companion object {
        private const val PREFS_NAME = "primus_review_engagement"
        private const val KEY_LAUNCH_COUNT = "launch_count"
        private const val KEY_COMPLETED_ACTIONS = "completed_actions_count"
        private const val KEY_LAST_REVIEW_PROMPT_AT = "last_review_prompt_at"

        const val MIN_LAUNCH_COUNT = 4
        const val MIN_COMPLETED_ACTIONS = 5
        const val COOLDOWN_60_DAYS_MS = 60L * 24L * 60L * 60L * 1000L

        private val clarityInitialized = AtomicBoolean(false)
        private val adMobInitialized = AtomicBoolean(false)

        fun initClarityIfOnline(context: Context, isOnline: Boolean) {
            val projectId = AppConfig.CLARITY_PROJECT_ID.trim()
            if (projectId.isBlank() || !isOnline || clarityInitialized.get()) return
            try {
                val config = ClarityConfig(projectId = projectId)
                Clarity.initialize(context.applicationContext, config)
                clarityInitialized.set(true)
            } catch (_: Exception) {
                // Offline-safe: never throw or block startup
            }
        }

        fun initAdMobIfOnline(context: Context, isOnline: Boolean) {
            if (!isOnline || adMobInitialized.get()) return
            try {
                if (adMobInitialized.compareAndSet(false, true)) {
                    MobileAds.initialize(context.applicationContext) {}
                }
            } catch (_: Exception) {
                adMobInitialized.set(false)
            }
        }

        fun isEligibleForReview(
            launchCount: Int,
            completedActionsCount: Int,
            lastReviewPromptAt: Long,
            nowMs: Long,
            isOnline: Boolean,
            isPositiveMilestone: Boolean
        ): Boolean {
            if (!isOnline || !isPositiveMilestone) return false
            if (launchCount < MIN_LAUNCH_COUNT) return false
            if (completedActionsCount < MIN_COMPLETED_ACTIONS) return false
            if (lastReviewPromptAt > 0L && (nowMs - lastReviewPromptAt) < COOLDOWN_60_DAYS_MS) return false
            return true
        }

        fun openPlayStoreListing(context: Context): Result<Unit> {
            val url = AppConfig.PLAY_STORE_URL
            if (!LawsCatalog.isSafeHttpsUrl(url)) {
                return Result.failure(IllegalArgumentException("Invalid store URL."))
            }
            return try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                Result.success(Unit)
            } catch (_: Exception) {
                Result.failure(IllegalStateException("Could not open Google Play Store."))
            }
        }
    }
}
