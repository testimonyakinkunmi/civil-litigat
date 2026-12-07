package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserAccount::class,
        QuizAttempt::class,
        UserStreak::class,
        BookmarkedQuestion::class,
        PassiveNotification::class,
        MistakeRecord::class,
        MultiplayerMatchRecord::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun quizDao(): QuizDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean {
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                if (nameIndex < 0) return false
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex).equals(column, ignoreCase = true)) {
                        return true
                    }
                }
            }
            return false
        }

        private fun ensureAllV4TablesAndColumns(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `user_accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fullName` TEXT NOT NULL, `identifier` TEXT NOT NULL, `campus` TEXT NOT NULL, `passwordSalt` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `acceptedTermsAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_user_accounts_identifier` ON `user_accounts` (`identifier`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `quiz_attempts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, `weekName` TEXT NOT NULL, `courseCategory` TEXT NOT NULL, `scenario` TEXT NOT NULL, `selectedIndex` INTEGER NOT NULL, `correctIndex` INTEGER NOT NULL, `isCorrect` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `responseTimeMs` INTEGER NOT NULL)"
            )
            if (!hasColumn(db, "quiz_attempts", "accountId")) {
                db.execSQL("ALTER TABLE `quiz_attempts` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 1")
            }
            if (!hasColumn(db, "quiz_attempts", "courseCategory")) {
                db.execSQL("ALTER TABLE `quiz_attempts` ADD COLUMN `courseCategory` TEXT NOT NULL DEFAULT ''")
            }
            if (!hasColumn(db, "quiz_attempts", "responseTimeMs")) {
                db.execSQL("ALTER TABLE `quiz_attempts` ADD COLUMN `responseTimeMs` INTEGER NOT NULL DEFAULT 0")
            }

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `user_streak` (`accountId` INTEGER NOT NULL, `currentStreak` INTEGER NOT NULL, `longestStreak` INTEGER NOT NULL, `lastActiveDate` TEXT NOT NULL, PRIMARY KEY(`accountId`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `bookmarked_questions` (`accountId` INTEGER NOT NULL, `scenario` TEXT NOT NULL, `weekName` TEXT NOT NULL, `optionsJson` TEXT NOT NULL, `correctIndex` INTEGER NOT NULL, `verbatimCorrection` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`accountId`, `scenario`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `passive_notifications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountId` INTEGER NOT NULL, `scenario` TEXT NOT NULL, `topicName` TEXT NOT NULL, `ruleFact` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isRead` INTEGER NOT NULL)"
            )
            if (!hasColumn(db, "passive_notifications", "accountId")) {
                db.execSQL("ALTER TABLE `passive_notifications` ADD COLUMN `accountId` INTEGER NOT NULL DEFAULT 1")
            }

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `mistake_records` (`accountId` INTEGER NOT NULL, `scenario` TEXT NOT NULL, `weekName` TEXT NOT NULL, `courseCategory` TEXT NOT NULL, `lastWrongOptionText` TEXT NOT NULL, `correctOptionText` TEXT NOT NULL, `verbatimCorrection` TEXT NOT NULL, `missCount` INTEGER NOT NULL, `isMastered` INTEGER NOT NULL, `lastMissedAt` INTEGER NOT NULL, PRIMARY KEY(`accountId`, `scenario`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `multiplayer_matches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mode` TEXT NOT NULL, `courseCategory` TEXT NOT NULL, `seed` INTEGER NOT NULL, `playerName` TEXT NOT NULL, `playerScore` INTEGER NOT NULL, `totalQuestions` INTEGER NOT NULL, `opponentName` TEXT NOT NULL, `opponentScore` INTEGER NOT NULL, `rank` INTEGER NOT NULL, `totalPlayers` INTEGER NOT NULL, `durationSeconds` INTEGER NOT NULL, `won` INTEGER NOT NULL, `isDraw` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL)"
            )
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureAllV4TablesAndColumns(db)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureAllV4TablesAndColumns(db)
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureAllV4TablesAndColumns(db)
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "legal_recall_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
