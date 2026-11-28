package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {
    // Offline User Accounts
    @Query("SELECT * FROM user_accounts ORDER BY createdAt DESC")
    fun getAllAccounts(): Flow<List<UserAccount>>

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: Long): UserAccount?

    @Query("SELECT * FROM user_accounts WHERE identifier = :identifier LIMIT 1")
    suspend fun getAccountByIdentifier(identifier: String): UserAccount?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccount): Long

    @Update
    suspend fun updateAccount(account: UserAccount)

    @Query("DELETE FROM user_accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Long)

    // Attempts (Account-scoped)
    @Query("SELECT * FROM quiz_attempts WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getAttemptsForAccount(accountId: Long): Flow<List<QuizAttempt>>

    @Query("SELECT * FROM quiz_attempts WHERE accountId = :accountId ORDER BY timestamp DESC")
    suspend fun getAttemptsSnapshot(accountId: Long): List<QuizAttempt>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: QuizAttempt)

    @Query("DELETE FROM quiz_attempts WHERE accountId = :accountId")
    suspend fun clearAttemptsForAccount(accountId: Long)

    // Streak Operations (Account-scoped)
    @Query("SELECT * FROM user_streak WHERE accountId = :accountId LIMIT 1")
    suspend fun getUserStreak(accountId: Long): UserStreak?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStreak(streak: UserStreak)

    @Query("DELETE FROM user_streak WHERE accountId = :accountId")
    suspend fun clearStreakForAccount(accountId: Long)

    // Bookmarks Operations (Account-scoped)
    @Query("SELECT * FROM bookmarked_questions WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getBookmarksForAccount(accountId: Long): Flow<List<BookmarkedQuestion>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkedQuestion)

    @Query("DELETE FROM bookmarked_questions WHERE accountId = :accountId AND scenario = :scenario")
    suspend fun removeBookmarkByScenario(accountId: Long, scenario: String)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarked_questions WHERE accountId = :accountId AND scenario = :scenario)")
    suspend fun isBookmarked(accountId: Long, scenario: String): Boolean

    @Query("DELETE FROM bookmarked_questions WHERE accountId = :accountId")
    suspend fun clearBookmarksForAccount(accountId: Long)

    // Passive Notifications Operations (Account-scoped)
    @Query("SELECT * FROM passive_notifications WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getNotificationsForAccount(accountId: Long): Flow<List<PassiveNotification>>

    @Query("SELECT * FROM passive_notifications WHERE accountId = :accountId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestNotification(accountId: Long): PassiveNotification?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: PassiveNotification)

    @Query("UPDATE passive_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationAsRead(id: Long)

    @Query("UPDATE passive_notifications SET isRead = 1 WHERE accountId = :accountId")
    suspend fun markAllNotificationsAsRead(accountId: Long)

    @Query("DELETE FROM passive_notifications WHERE accountId = :accountId")
    suspend fun clearNotificationsForAccount(accountId: Long)

    // Mistake Notebook Operations (Account-scoped)
    @Query("SELECT * FROM mistake_records WHERE accountId = :accountId ORDER BY isMastered ASC, lastMissedAt DESC")
    fun getMistakesForAccount(accountId: Long): Flow<List<MistakeRecord>>

    @Query("SELECT * FROM mistake_records WHERE accountId = :accountId AND scenario = :scenario LIMIT 1")
    suspend fun getMistakeByScenario(accountId: Long, scenario: String): MistakeRecord?

    @Query("SELECT * FROM mistake_records WHERE accountId = :accountId AND isMastered = 0 ORDER BY lastMissedAt DESC")
    suspend fun getActiveMistakesSnapshot(accountId: Long): List<MistakeRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMistake(mistake: MistakeRecord)

    @Query("UPDATE mistake_records SET isMastered = :mastered WHERE accountId = :accountId AND scenario = :scenario")
    suspend fun setMistakeMastered(accountId: Long, scenario: String, mastered: Boolean)

    @Query("DELETE FROM mistake_records WHERE accountId = :accountId AND scenario = :scenario")
    suspend fun deleteMistake(accountId: Long, scenario: String)

    @Query("DELETE FROM mistake_records WHERE accountId = :accountId")
    suspend fun clearMistakesForAccount(accountId: Long)

    // Multiplayer Match History & Local Leaderboard
    @Query("SELECT * FROM multiplayer_matches ORDER BY timestamp DESC")
    fun getAllMultiplayerMatches(): Flow<List<MultiplayerMatchRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMultiplayerMatch(match: MultiplayerMatchRecord)
}
