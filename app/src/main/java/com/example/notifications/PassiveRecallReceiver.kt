package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.PassiveNotification
import com.example.data.QuizRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PassiveRecallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appPrefs = AppPreferences(appContext)
                val activeAccountId = appPrefs.getActiveAccountId() ?: return@launch
                val prefs = appPrefs.load(activeAccountId)
                if (!prefs.notificationsEnabled) return@launch
                if (PassiveRecallScheduler.isInQuietHours(prefs)) return@launch

                val db = AppDatabase.getDatabase(appContext)
                val repo = QuizRepository(appContext, db.quizDao())
                val topics = repo.loadVerbatimTopics()
                val filteredQuizzes = if (prefs.notificationCourseFilter.equals("all", ignoreCase = true)) {
                    topics.flatMap { it.quizzes }
                } else {
                    topics
                        .filter { it.category.equals(prefs.notificationCourseFilter, ignoreCase = true) }
                        .flatMap { it.quizzes }
                }
                if (filteredQuizzes.isEmpty()) return@launch

                val latestNotif = repo.getLatestNotification(activeAccountId)
                val activeMistakes = repo.getActiveMistakesSnapshot(activeAccountId)
                val pool = if (prefs.weakSpotsOnly && activeMistakes.isNotEmpty()) {
                    val mistakeScenarios = activeMistakes.map { it.scenario }.toSet()
                    val matchingMistakes = filteredQuizzes.filter { it.scenario in mistakeScenarios }
                    matchingMistakes.ifEmpty { filteredQuizzes }
                } else {
                    filteredQuizzes
                }

                val candidates = pool.filter { quiz ->
                    val rule = quiz.verbatimCorrection.ifBlank { quiz.options.getOrElse(quiz.correctIndex) { "" } }
                    latestNotif == null || latestNotif.ruleFact != rule
                }.ifEmpty { pool }

                val chosen = candidates.random()
                val correctAnswer = chosen.options.getOrElse(chosen.correctIndex) { "" }
                val ruleText = chosen.verbatimCorrection.ifBlank {
                    "Binding Rule: $correctAnswer"
                }

                val shortTag = chosen.weekName.replace("WEEK ", "W", ignoreCase = true).uppercase()
                val title = "Law School Primus • $shortTag"

                repo.saveNotification(
                    PassiveNotification(
                        accountId = activeAccountId,
                        scenario = chosen.scenario,
                        topicName = "${chosen.courseCategory.uppercase()} • ${chosen.weekName}",
                        ruleFact = ruleText,
                        timestamp = System.currentTimeMillis(),
                        isRead = false
                    )
                )

                PassiveRecallScheduler.postRecallNotification(appContext, title, ruleText)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
