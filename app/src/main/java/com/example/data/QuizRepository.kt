package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VerbatimQuiz(
    val scenario: String,
    val options: List<String>,
    val correctIndex: Int,
    val verbatimCorrection: String,
    val weekName: String = "",
    val subtopicName: String = "",
    val courseCategory: String = ""
)

data class TopicBundle(
    val topicName: String,
    val quizzes: List<VerbatimQuiz>,
    val category: String
)

class QuizRepository(
    private val context: Context,
    private val quizDao: QuizDao
) {
    val allMultiplayerMatches: Flow<List<MultiplayerMatchRecord>> = quizDao.getAllMultiplayerMatches()

    fun attemptsFlow(accountId: Long): Flow<List<QuizAttempt>> = quizDao.getAttemptsForAccount(accountId)
    fun bookmarksFlow(accountId: Long): Flow<List<BookmarkedQuestion>> = quizDao.getBookmarksForAccount(accountId)
    fun notificationsFlow(accountId: Long): Flow<List<PassiveNotification>> = quizDao.getNotificationsForAccount(accountId)
    fun mistakesFlow(accountId: Long): Flow<List<MistakeRecord>> = quizDao.getMistakesForAccount(accountId)

    suspend fun saveNotification(notification: PassiveNotification) {
        quizDao.insertNotification(notification)
    }

    suspend fun getLatestNotification(accountId: Long): PassiveNotification? = quizDao.getLatestNotification(accountId)

    suspend fun markNotificationAsRead(id: Long) {
        quizDao.markNotificationAsRead(id)
    }

    suspend fun markAllNotificationsAsRead(accountId: Long) {
        quizDao.markAllNotificationsAsRead(accountId)
    }

    suspend fun clearNotifications(accountId: Long) {
        quizDao.clearNotificationsForAccount(accountId)
    }

    suspend fun getActiveMistakesSnapshot(accountId: Long): List<MistakeRecord> =
        quizDao.getActiveMistakesSnapshot(accountId)

    fun loadVerbatimTopics(): List<TopicBundle> {
        val topics = mutableListOf<TopicBundle>()
        try {
            val inputStream = context.assets.open("jsondata.json")
            val reader = BufferedReader(InputStreamReader(inputStream))
            val jsonStr = reader.use { it.readText() }
            val root = JSONObject(jsonStr)
            val topicsArr = root.getJSONArray("topics")

            for (i in 0 until topicsArr.length()) {
                val topicObj = topicsArr.getJSONObject(i)
                val topicName = topicObj.getString("topicName")
                val topicCategory = topicObj.optString(
                    "category",
                    if (topicName.contains("WEEK", ignoreCase = true)) "civil" else "corporate"
                ).lowercase(Locale.ROOT)
                val subtopicsArr = topicObj.getJSONArray("subtopics")
                val quizList = mutableListOf<VerbatimQuiz>()

                for (j in 0 until subtopicsArr.length()) {
                    val subtopicObj = subtopicsArr.getJSONObject(j)
                    val subtopicName = subtopicObj.getString("subtopicName")
                    val quizzesArr = subtopicObj.getJSONArray("quizzes")

                    for (k in 0 until quizzesArr.length()) {
                        val quizObj = quizzesArr.getJSONObject(k)
                        val scenario = quizObj.getString("scenario")
                        val optionsArr = quizObj.getJSONArray("options")
                        val options = mutableListOf<String>()
                        for (o in 0 until optionsArr.length()) {
                            options.add(optionsArr.getString(o))
                        }
                        val correctIndex = quizObj.getInt("correctIndex")
                        val verbatimCorrection = quizObj.optString("verbatimCorrection", "")

                        quizList.add(
                            VerbatimQuiz(
                                scenario = scenario,
                                options = options,
                                correctIndex = correctIndex,
                                verbatimCorrection = verbatimCorrection,
                                weekName = topicName,
                                subtopicName = subtopicName,
                                courseCategory = topicCategory
                            )
                        )
                    }
                }
                topics.add(TopicBundle(topicName, quizList, topicCategory))
            }
        } catch (e: Exception) {
            Log.e("QuizRepository", "Error parsing jsondata.json: ${e.message}", e)
        }
        return topics
    }

    suspend fun saveAttempt(
        accountId: Long,
        question: VerbatimQuiz,
        selectedIndex: Int,
        responseTimeMs: Long = 0L
    ) {
        val isCorrect = (selectedIndex == question.correctIndex)
        val attempt = QuizAttempt(
            accountId = accountId,
            weekName = question.weekName,
            courseCategory = question.courseCategory,
            scenario = question.scenario,
            selectedIndex = selectedIndex,
            correctIndex = question.correctIndex,
            isCorrect = isCorrect,
            responseTimeMs = responseTimeMs.coerceIn(500L, 180_000L)
        )
        quizDao.insertAttempt(attempt)

        val correctText = question.options.getOrElse(question.correctIndex) { "" }
        if (!isCorrect) {
            val wrongText = question.options.getOrElse(selectedIndex) { "Unanswered" }
            val existing = quizDao.getMistakeByScenario(accountId, question.scenario)
            val updated = MistakeRecord(
                accountId = accountId,
                scenario = question.scenario,
                weekName = question.weekName,
                courseCategory = question.courseCategory,
                lastWrongOptionText = wrongText,
                correctOptionText = correctText,
                verbatimCorrection = question.verbatimCorrection.ifBlank {
                    "Binding rule: $correctText"
                },
                missCount = (existing?.missCount ?: 0) + 1,
                isMastered = false,
                lastMissedAt = System.currentTimeMillis()
            )
            quizDao.upsertMistake(updated)
        } else {
            val existing = quizDao.getMistakeByScenario(accountId, question.scenario)
            if (existing != null && !existing.isMastered) {
                quizDao.setMistakeMastered(accountId, question.scenario, true)
            }
        }

        updateStreakOnQuizCompletion(accountId)
    }

    suspend fun setMistakeMastered(accountId: Long, scenario: String, mastered: Boolean) {
        quizDao.setMistakeMastered(accountId, scenario, mastered)
    }

    suspend fun recordFlashcardOutcome(accountId: Long, question: VerbatimQuiz, mastered: Boolean) {
        val correctText = question.options.getOrElse(question.correctIndex) { "" }
        if (mastered) {
            val existing = quizDao.getMistakeByScenario(accountId, question.scenario)
            if (existing != null && !existing.isMastered) {
                quizDao.setMistakeMastered(accountId, question.scenario, true)
            }
            quizDao.insertAttempt(
                QuizAttempt(
                    accountId = accountId,
                    weekName = question.weekName,
                    courseCategory = question.courseCategory,
                    scenario = question.scenario,
                    selectedIndex = question.correctIndex,
                    correctIndex = question.correctIndex,
                    isCorrect = true,
                    responseTimeMs = 6000L
                )
            )
        } else {
            val existing = quizDao.getMistakeByScenario(accountId, question.scenario)
            quizDao.upsertMistake(
                MistakeRecord(
                    accountId = accountId,
                    scenario = question.scenario,
                    weekName = question.weekName,
                    courseCategory = question.courseCategory,
                    lastWrongOptionText = "Flagged for Flashcard Review",
                    correctOptionText = correctText,
                    verbatimCorrection = question.verbatimCorrection.ifBlank {
                        "Binding rule: $correctText"
                    },
                    missCount = (existing?.missCount ?: 0) + 1,
                    isMastered = false,
                    lastMissedAt = System.currentTimeMillis()
                )
            )
        }
        updateStreakOnQuizCompletion(accountId)
    }

    suspend fun deleteMistake(accountId: Long, scenario: String) {
        quizDao.deleteMistake(accountId, scenario)
    }

    suspend fun saveMultiplayerMatch(accountId: Long, record: MultiplayerMatchRecord) {
        quizDao.insertMultiplayerMatch(record)
        updateStreakOnQuizCompletion(accountId)
    }

    suspend fun clearAllStudyData(accountId: Long) {
        quizDao.clearAttemptsForAccount(accountId)
        quizDao.clearMistakesForAccount(accountId)
        quizDao.insertOrUpdateStreak(UserStreak(accountId = accountId, currentStreak = 0, longestStreak = 0, lastActiveDate = ""))
    }

    suspend fun toggleBookmark(accountId: Long, quiz: VerbatimQuiz): Boolean {
        val already = quizDao.isBookmarked(accountId, quiz.scenario)
        if (already) {
            quizDao.removeBookmarkByScenario(accountId, quiz.scenario)
            return false
        } else {
            val optionsStr = quiz.options.joinToString("|||")
            quizDao.insertBookmark(
                BookmarkedQuestion(
                    accountId = accountId,
                    scenario = quiz.scenario,
                    weekName = quiz.weekName,
                    optionsJson = optionsStr,
                    correctIndex = quiz.correctIndex,
                    verbatimCorrection = quiz.verbatimCorrection
                )
            )
            return true
        }
    }

    suspend fun isBookmarked(accountId: Long, scenario: String): Boolean {
        return quizDao.isBookmarked(accountId, scenario)
    }

    suspend fun getStreak(accountId: Long): UserStreak {
        return quizDao.getUserStreak(accountId) ?: UserStreak(accountId = accountId)
    }

    private suspend fun updateStreakOnQuizCompletion(accountId: Long) {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val streakRecord = quizDao.getUserStreak(accountId) ?: UserStreak(accountId = accountId)

        if (streakRecord.lastActiveDate == todayStr) return

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        var newCurrent = 1
        try {
            if (streakRecord.lastActiveDate.isNotEmpty()) {
                val lastDate = sdf.parse(streakRecord.lastActiveDate)
                val todayDate = sdf.parse(todayStr)
                if (lastDate != null && todayDate != null) {
                    val diff = todayDate.time - lastDate.time
                    val diffDays = diff / (24 * 60 * 60 * 1000)
                    newCurrent = when {
                        diffDays == 1L -> streakRecord.currentStreak + 1
                        diffDays > 1L -> 1
                        else -> streakRecord.currentStreak
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("QuizRepository", "Error calculating streak difference: ${e.message}")
        }

        val newLongest = maxOf(newCurrent, streakRecord.longestStreak)
        quizDao.insertOrUpdateStreak(
            UserStreak(
                accountId = accountId,
                currentStreak = newCurrent,
                longestStreak = newLongest,
                lastActiveDate = todayStr
            )
        )
    }

    suspend fun checkAndRefreshStreak(accountId: Long) {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val streakRecord = quizDao.getUserStreak(accountId) ?: return
        if (streakRecord.lastActiveDate.isEmpty()) return

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        try {
            val lastDate = sdf.parse(streakRecord.lastActiveDate)
            val todayDate = sdf.parse(todayStr)
            if (lastDate != null && todayDate != null) {
                val diff = todayDate.time - lastDate.time
                val diffDays = diff / (24 * 60 * 60 * 1000)
                if (diffDays > 1L) {
                    quizDao.insertOrUpdateStreak(streakRecord.copy(currentStreak = 0))
                }
            }
        } catch (e: Exception) {
            Log.e("QuizRepository", "Error refreshing streak: ${e.message}")
        }
    }
}
