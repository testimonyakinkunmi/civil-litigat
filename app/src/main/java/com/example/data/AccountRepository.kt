package com.example.data

import kotlinx.coroutines.flow.Flow
import java.util.Locale

class AccountRepository(
    private val quizDao: QuizDao,
    private val appPrefs: AppPreferences
) {
    val allAccounts: Flow<List<UserAccount>> = quizDao.getAllAccounts()

    suspend fun getActiveAccount(): UserAccount? {
        val activeId = appPrefs.getActiveAccountId() ?: return null
        return quizDao.getAccountById(activeId)
    }

    suspend fun createAccount(
        fullName: String,
        rawIdentifier: String,
        password: String,
        campus: String,
        acceptedTerms: Boolean
    ): Result<UserAccount> {
        val trimmedName = fullName.trim()
        val normalizedId = rawIdentifier.trim().lowercase(Locale.ROOT)
        val trimmedCampus = campus.trim()

        if (trimmedName.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your full name (at least 2 characters)."))
        }
        if (normalizedId.length < 3 || normalizedId.contains(" ")) {
            return Result.failure(IllegalArgumentException("Enter a valid username or email without spaces."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters long."))
        }
        if (!acceptedTerms) {
            return Result.failure(IllegalArgumentException("Please accept the Terms & Conditions and Privacy Policy to continue."))
        }

        val existing = quizDao.getAccountByIdentifier(normalizedId)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("An offline profile with '$normalizedId' already exists. Switch to Sign In."))
        }

        val salt = PasswordHasher.generateSaltBase64()
        val hash = PasswordHasher.hashPassword(password, salt)
        val now = System.currentTimeMillis()
        val newAccount = UserAccount(
            fullName = trimmedName,
            identifier = normalizedId,
            campus = trimmedCampus,
            passwordSalt = salt,
            passwordHash = hash,
            acceptedTermsAt = now,
            createdAt = now
        )

        val assignedId = quizDao.insertAccount(newAccount)
        val saved = newAccount.copy(id = assignedId)
        appPrefs.setActiveAccountId(saved.id)

        // Sync display name into this profile's preferences
        val currentPrefs = appPrefs.load(saved.id)
        appPrefs.save(currentPrefs.copy(advocateName = saved.fullName), saved.id)

        return Result.success(saved)
    }

    suspend fun signIn(rawIdentifier: String, password: String): Result<UserAccount> {
        val normalizedId = rawIdentifier.trim().lowercase(Locale.ROOT)
        if (normalizedId.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your username/email and password."))
        }

        val account = quizDao.getAccountByIdentifier(normalizedId)
            ?: return Result.failure(IllegalArgumentException("No offline account found for '$normalizedId'."))

        if (!PasswordHasher.verifyPassword(password, account.passwordSalt, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }

        appPrefs.setActiveAccountId(account.id)
        return Result.success(account)
    }

    suspend fun updateProfile(
        account: UserAccount,
        newFullName: String,
        newCampus: String
    ): Result<UserAccount> {
        val cleanName = newFullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        }
        val updated = account.copy(fullName = cleanName, campus = newCampus.trim())
        quizDao.updateAccount(updated)
        val prefs = appPrefs.load(updated.id)
        appPrefs.save(prefs.copy(advocateName = cleanName), updated.id)
        return Result.success(updated)
    }

    suspend fun changePassword(
        account: UserAccount,
        currentPassword: String,
        newPassword: String
    ): Result<UserAccount> {
        if (!PasswordHasher.verifyPassword(currentPassword, account.passwordSalt, account.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val newSalt = PasswordHasher.generateSaltBase64()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        val updated = account.copy(passwordSalt = newSalt, passwordHash = newHash)
        quizDao.updateAccount(updated)
        return Result.success(updated)
    }

    suspend fun deleteAccount(accountId: Long) {
        quizDao.clearAttemptsForAccount(accountId)
        quizDao.clearMistakesForAccount(accountId)
        quizDao.clearBookmarksForAccount(accountId)
        quizDao.clearNotificationsForAccount(accountId)
        quizDao.clearStreakForAccount(accountId)
        quizDao.deleteAccountById(accountId)
        if (appPrefs.getActiveAccountId() == accountId) {
            appPrefs.setActiveAccountId(null)
        }
    }

    fun signOut() {
        appPrefs.setActiveAccountId(null)
    }
}
