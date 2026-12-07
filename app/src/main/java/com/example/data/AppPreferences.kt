package com.example.data

import android.content.Context
import java.util.Calendar

data class StudyPreferences(
    val isLightTheme: Boolean = false,
    val advocateName: String = "Counsel",
    val dailyQuestionGoal: Int = 25,
    val examTargetDateMs: Long = defaultExamTargetDateMs(),
    val notificationsEnabled: Boolean = true,
    val notificationsPerDay: Int = 4, // 1, 2, 4, 6
    val quietStartHour: Int = 22,     // 10 PM
    val quietEndHour: Int = 7,        // 7 AM
    val notificationCourseFilter: String = "all",
    val weakSpotsOnly: Boolean = true,
    val hintTokens: Int = 1
) {
    companion object {
        fun defaultExamTargetDateMs(): Long {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, 60)
            cal.set(Calendar.HOUR_OF_DAY, 9)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    fun getActiveAccountId(): Long? {
        val id = prefs.getLong(KEY_ACTIVE_ACCOUNT_ID, -1L)
        return if (id > 0L) id else null
    }

    fun setActiveAccountId(accountId: Long?) {
        prefs.edit().putLong(KEY_ACTIVE_ACCOUNT_ID, accountId ?: -1L).apply()
    }

    fun load(accountId: Long? = getActiveAccountId()): StudyPreferences {
        val prefix = if (accountId != null && accountId > 0L) "acct_${accountId}_" else ""
        return StudyPreferences(
            isLightTheme = prefs.getBoolean(KEY_LIGHT_THEME, false),
            advocateName = prefs.getString("${prefix}$KEY_ADVOCATE_NAME", "Counsel")?.ifBlank { "Counsel" } ?: "Counsel",
            dailyQuestionGoal = prefs.getInt("${prefix}$KEY_DAILY_GOAL", 25).coerceIn(10, 150),
            examTargetDateMs = prefs.getLong("${prefix}$KEY_EXAM_TARGET_MS", StudyPreferences.defaultExamTargetDateMs()),
            notificationsEnabled = prefs.getBoolean("${prefix}$KEY_NOTIF_ENABLED", true),
            notificationsPerDay = prefs.getInt("${prefix}$KEY_NOTIF_PER_DAY", 4).coerceIn(1, 6),
            quietStartHour = prefs.getInt("${prefix}$KEY_QUIET_START", 22).coerceIn(0, 23),
            quietEndHour = prefs.getInt("${prefix}$KEY_QUIET_END", 7).coerceIn(0, 23),
            notificationCourseFilter = prefs.getString("${prefix}$KEY_NOTIF_COURSE", "all") ?: "all",
            weakSpotsOnly = prefs.getBoolean("${prefix}$KEY_WEAK_SPOTS_ONLY", true),
            hintTokens = prefs.getInt("${prefix}$KEY_HINT_TOKENS", 1).coerceIn(0, 99)
        )
    }

    fun save(updated: StudyPreferences, accountId: Long? = getActiveAccountId()) {
        val prefix = if (accountId != null && accountId > 0L) "acct_${accountId}_" else ""
        prefs.edit()
            .putBoolean(KEY_LIGHT_THEME, updated.isLightTheme)
            .putString("${prefix}$KEY_ADVOCATE_NAME", updated.advocateName.trim().ifBlank { "Counsel" })
            .putInt("${prefix}$KEY_DAILY_GOAL", updated.dailyQuestionGoal.coerceIn(10, 150))
            .putLong("${prefix}$KEY_EXAM_TARGET_MS", updated.examTargetDateMs)
            .putBoolean("${prefix}$KEY_NOTIF_ENABLED", updated.notificationsEnabled)
            .putInt("${prefix}$KEY_NOTIF_PER_DAY", updated.notificationsPerDay.coerceIn(1, 6))
            .putInt("${prefix}$KEY_QUIET_START", updated.quietStartHour.coerceIn(0, 23))
            .putInt("${prefix}$KEY_QUIET_END", updated.quietEndHour.coerceIn(0, 23))
            .putString("${prefix}$KEY_NOTIF_COURSE", updated.notificationCourseFilter)
            .putBoolean("${prefix}$KEY_WEAK_SPOTS_ONLY", updated.weakSpotsOnly)
            .putInt("${prefix}$KEY_HINT_TOKENS", updated.hintTokens.coerceIn(0, 99))
            .apply()
    }

    companion object {
        private const val KEY_ACTIVE_ACCOUNT_ID = "active_account_id"
        private const val KEY_LIGHT_THEME = "is_light_theme"
        private const val KEY_ADVOCATE_NAME = "advocate_name"
        private const val KEY_DAILY_GOAL = "daily_question_goal"
        private const val KEY_EXAM_TARGET_MS = "exam_target_date_ms"
        private const val KEY_NOTIF_ENABLED = "notif_enabled"
        private const val KEY_NOTIF_PER_DAY = "notif_per_day"
        private const val KEY_QUIET_START = "quiet_start_hour"
        private const val KEY_QUIET_END = "quiet_end_hour"
        private const val KEY_NOTIF_COURSE = "notif_course_filter"
        private const val KEY_WEAK_SPOTS_ONLY = "notif_weak_spots_only"
        private const val KEY_HINT_TOKENS = "hint_tokens"
    }
}
