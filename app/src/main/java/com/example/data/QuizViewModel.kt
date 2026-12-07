package com.example.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.notifications.PassiveRecallScheduler
import com.example.services.CachedStudyTip
import com.example.services.NetworkMonitor
import com.example.services.OfflineEmailQueue
import com.example.services.ReviewAndTelemetryManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.exp

enum class ScreenState {
    HOME,
    STUDY,
    LAWS,
    ARENA,
    EXAM,
    PROFILE,
    ANALYTICS,
    TERMS,
    PRIVACY,
    QUIZ,
    BOOKMARKS,
    MISTAKES,
    FLASHCARDS
}

data class WeekAnalytic(
    val weekName: String,
    val courseCategory: String,
    val totalQuestionsInTopic: Int,
    val uniqueTestedCount: Int,
    val totalAnswered: Int,
    val correctCount: Int,
    val accuracyPercent: Float
)

data class CourseAnalytic(
    val courseKey: String,
    val displayName: String,
    val totalQuestions: Int,
    val totalAnswered: Int,
    val correctCount: Int,
    val accuracyPercent: Float
)

data class AnalyticsSnapshot(
    val courseFilter: String = "all",
    val totalAttempts: Int = 0,
    val correctAttempts: Int = 0,
    val overallAccuracy: Float = 0f,
    val uniqueTestedCount: Int = 0,
    val totalBankQuestions: Int = 0,
    val coveragePercent: Float = 0f,
    val testedMasteryPercent: Float? = null,
    val ebbinghausRetentionPercent: Float? = null,
    val avgResponseSeconds: Float? = null,
    val cognitiveVelocityScore: Float? = null,
    val examPassProbability: Float? = null,
    val fatigueAlert: String? = null,
    val proceduralAccuracy: Int? = null,
    val statutoryAccuracy: Int? = null,
    val courseBreakdowns: List<CourseAnalytic> = emptyList(),
    val weekBreakdowns: List<WeekAnalytic> = emptyList(),
    val weakestWeeks: List<WeekAnalytic> = emptyList(),
    val recentAccuracyPoints: List<Float> = emptyList()
)

data class ActiveQuizState(
    val title: String,
    val questions: List<VerbatimQuiz>,
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val isAnswered: Boolean = false,
    val answers: List<Int> = emptyList(),
    val correctAnswersCount: Int = 0,
    val completed: Boolean = false,
    val timeLeftSeconds: Int = 0,
    val totalTimeSeconds: Int = 0,
    val elapsedAtClick: List<Int> = List(questions.size) { 0 },
    val questionStartedAtMs: Long = System.currentTimeMillis(),
    val eliminatedOptionsByQuestion: Map<Int, Set<Int>> = emptyMap()
)

data class ActiveExamState(
    val questions: List<VerbatimQuiz> = emptyList(),
    val userAnswers: List<Int> = emptyList(),
    val isSubmitted: Boolean = false,
    val timeLeftSeconds: Int = 3600,
    val correctCount: Int = 0,
    val timeTakenSeconds: Int = 0,
    val elapsedAtClick: List<Int> = List(questions.size) { 0 }
)

data class FlashcardSessionState(
    val deckTitle: String,
    val cards: List<VerbatimQuiz>,
    val currentIndex: Int = 0,
    val isFlipped: Boolean = false,
    val masteredCount: Int = 0,
    val reviewAgainCount: Int = 0,
    val completed: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class QuizViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: QuizRepository
    private val accountRepository: AccountRepository
    private val appPrefs = AppPreferences(application)
    val networkMonitor = NetworkMonitor(application)
    val emailQueue = OfflineEmailQueue(application)
    val reviewManager = ReviewAndTelemetryManager(application)

    val topics: List<TopicBundle>
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val cachedStudyTip = MutableStateFlow<CachedStudyTip?>(emailQueue.getCachedStudyTip())

    private val _reviewPromptEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val reviewPromptEvents: SharedFlow<Boolean> = _reviewPromptEvents.asSharedFlow()

    // Offline Account & Session State
    val isAuthInitialized = MutableStateFlow(false)
    val currentAccount = MutableStateFlow<UserAccount?>(null)
    val savedAccounts: StateFlow<List<UserAccount>>
    val authError = MutableStateFlow<String?>(null)
    val profileMessage = MutableStateFlow<String?>(null)

    private val activeAccountIdFlow: StateFlow<Long?> = currentAccount
        .map { it?.id }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Navigation & overlays
    val screenState = MutableStateFlow(ScreenState.HOME)
    val currentCourse = MutableStateFlow("corporate")
    val analyticsCourseFilter = MutableStateFlow("all")
    val showNotificationCenter = MutableStateFlow(false)
    val showSettingsSheet = MutableStateFlow(false)

    // Preferences (per active offline profile)
    val studyPrefs = MutableStateFlow(appPrefs.load(null))
    val isLightTheme: StateFlow<Boolean> = studyPrefs.map { it.isLightTheme }
        .stateIn(viewModelScope, SharingStarted.Eagerly, studyPrefs.value.isLightTheme)

    // Quiz / Exam / Flashcard session states
    val activeQuiz = MutableStateFlow<ActiveQuizState?>(null)
    val activeExam = MutableStateFlow<ActiveExamState?>(null)
    val flashcardSession = MutableStateFlow<FlashcardSessionState?>(null)

    // Study quiz options
    val isTimerEnabled = MutableStateFlow(false)
    val elapsedSeconds = MutableStateFlow(0)
    val isTimeExceeded = MutableStateFlow(false)
    val showTimeExceededAlert = MutableStateFlow(false)
    val isShuffleEnabled = MutableStateFlow(true)

    val notificationFeedback = MutableStateFlow<String?>(null)

    // Account-scoped Room Observables
    val allAttempts: StateFlow<List<QuizAttempt>>
    val allBookmarks: StateFlow<List<BookmarkedQuestion>>
    val allNotifications: StateFlow<List<PassiveNotification>>
    val allMistakes: StateFlow<List<MistakeRecord>>

    val currentStreak = MutableStateFlow(0)
    val longestStreak = MutableStateFlow(0)

    val unreadNotificationCount: StateFlow<Int>
    val activeMistakeCount: StateFlow<Int>
    val questionsAnsweredToday: StateFlow<Int>
    val masteredTopicsCount: StateFlow<Int>
    val analyticsSnapshot: StateFlow<AnalyticsSnapshot>

    init {
        val database = AppDatabase.getDatabase(application)
        val dao = database.quizDao()
        repository = QuizRepository(application, dao)
        accountRepository = AccountRepository(dao, appPrefs)
        topics = repository.loadVerbatimTopics()

        savedAccounts = accountRepository.allAccounts.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        allAttempts = activeAccountIdFlow.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.attemptsFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allBookmarks = activeAccountIdFlow.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.bookmarksFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allNotifications = activeAccountIdFlow.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.notificationsFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        allMistakes = activeAccountIdFlow.flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.mistakesFlow(id)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        unreadNotificationCount = allNotifications.map { list -> list.count { !it.isRead } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        activeMistakeCount = allMistakes.map { list -> list.count { !it.isMastered } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        questionsAnsweredToday = allAttempts.map { attempts ->
            val startOfToday = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            attempts.count { it.timestamp >= startOfToday }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        analyticsSnapshot = combine(allAttempts, analyticsCourseFilter, currentStreak) { attempts, filter, streak ->
            computeAnalyticsSnapshot(attempts, filter, streak)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AnalyticsSnapshot())

        masteredTopicsCount = allAttempts.map { attempts ->
            if (attempts.isEmpty()) 0
            else {
                val byWeek = attempts.groupBy { it.weekName.lowercase(Locale.ROOT) }
                topics.count { topic ->
                    val wAtts = byWeek[topic.topicName.lowercase(Locale.ROOT)].orEmpty()
                    if (wAtts.size < 3) false
                    else (wAtts.count { it.isCorrect }.toFloat() / wAtts.size) >= 0.70f
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

        PassiveRecallScheduler.createNotificationChannel(application)
        networkMonitor.start()

        // Observe live connectivity transitions for silent email sync, Clarity, AdMob & tips
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    handleOnlineStateAvailable()
                }
            }
        }

        // Restore active offline account session if present
        viewModelScope.launch {
            val active = accountRepository.getActiveAccount()
            if (active != null) {
                onAccountActivated(active)
            }
            isAuthInitialized.value = true
        }
    }

    fun onAppForegrounded() {
        val online = networkMonitor.refreshNow()
        if (online) {
            viewModelScope.launch { handleOnlineStateAvailable() }
        }
    }

    private suspend fun handleOnlineStateAvailable() {
        val ctx = getApplication<Application>()
        ReviewAndTelemetryManager.initClarityIfOnline(ctx, true)
        ReviewAndTelemetryManager.initAdMobIfOnline(ctx, true)
        emailQueue.syncIfNeeded(true)
        cachedStudyTip.value = emailQueue.fetchOptionalStudyTipIfOnline(true)
    }

    fun dismissCachedStudyTip() {
        emailQueue.dismissCachedStudyTip()
        cachedStudyTip.value = null
    }

    fun grantHintTokens(amount: Int) {
        if (amount <= 0) return
        updatePreferences { it.copy(hintTokens = (it.hintTokens + amount).coerceAtMost(99)) }
    }

    fun useHintOnQuestion(questionIndex: Int): Boolean {
        val quiz = activeQuiz.value ?: return false
        if (quiz.completed) return false
        if (quiz.eliminatedOptionsByQuestion.containsKey(questionIndex)) return false
        if (studyPrefs.value.hintTokens <= 0) return false
        val question = quiz.questions.getOrNull(questionIndex) ?: return false

        val wrongIndices = question.options.indices
            .filter { it != question.correctIndex }
            .shuffled()
            .take(2)
            .toSet()
        if (wrongIndices.isEmpty()) return false

        updatePreferences { it.copy(hintTokens = (it.hintTokens - 1).coerceAtLeast(0)) }

        val updatedAnswers = quiz.answers.toMutableList()
        if (questionIndex in updatedAnswers.indices && updatedAnswers[questionIndex] in wrongIndices) {
            updatedAnswers[questionIndex] = -1
        }
        activeQuiz.value = quiz.copy(
            answers = updatedAnswers,
            eliminatedOptionsByQuestion = quiz.eliminatedOptionsByQuestion + (questionIndex to wrongIndices)
        )
        return true
    }

    fun recordCompletedStudyAction(isPositiveMilestone: Boolean) {
        reviewManager.incrementCompletedActions()
        if (isPositiveMilestone) {
            _reviewPromptEvents.tryEmit(true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.stop()
    }

    private suspend fun onAccountActivated(account: UserAccount) {
        currentAccount.value = account
        val loadedPrefs = appPrefs.load(account.id).copy(advocateName = account.fullName)
        studyPrefs.value = loadedPrefs
        appPrefs.save(loadedPrefs, account.id)
        PassiveRecallScheduler.scheduleOrCancelReminders(getApplication(), loadedPrefs)
        repository.checkAndRefreshStreak(account.id)
        refreshStreakState()
        screenState.value = ScreenState.HOME
        activeQuiz.value = null
        activeExam.value = null
        flashcardSession.value = null
    }

    private fun requireActiveAccountId(): Long? = currentAccount.value?.id

    // --- Offline Account & Authentication Actions ---

    fun clearAuthError() {
        authError.value = null
    }

    fun clearProfileMessage() {
        profileMessage.value = null
    }

    fun signUpOffline(
        fullName: String,
        identifier: String,
        password: String,
        campus: String,
        acceptedTerms: Boolean,
        skipEmailSync: Boolean = false
    ) {
        authError.value = null
        viewModelScope.launch {
            accountRepository.createAccount(fullName, identifier, password, campus, acceptedTerms)
                .onSuccess { created ->
                    if (OfflineEmailQueue.isValidEmail(created.identifier)) {
                        emailQueue.enqueueEmail(created.identifier, skipSync = skipEmailSync)
                        if (!skipEmailSync && isOnline.value) {
                            launch { emailQueue.syncIfNeeded(true) }
                        }
                    }
                    onAccountActivated(created)
                }
                .onFailure { err -> authError.value = err.message ?: "Could not create account." }
        }
    }

    fun signInOffline(identifier: String, password: String) {
        authError.value = null
        viewModelScope.launch {
            accountRepository.signIn(identifier, password)
                .onSuccess { account -> onAccountActivated(account) }
                .onFailure { err -> authError.value = err.message ?: "Sign in failed." }
        }
    }

    fun updateUserProfile(fullName: String, campus: String) {
        val account = currentAccount.value ?: return
        viewModelScope.launch {
            accountRepository.updateProfile(account, fullName, campus)
                .onSuccess { updated ->
                    currentAccount.value = updated
                    val updatedPrefs = studyPrefs.value.copy(advocateName = updated.fullName)
                    studyPrefs.value = updatedPrefs
                    profileMessage.value = "Profile updated offline."
                }
                .onFailure { err -> profileMessage.value = err.message }
        }
    }

    fun changeUserPassword(currentPassword: String, newPassword: String) {
        val account = currentAccount.value ?: return
        viewModelScope.launch {
            accountRepository.changePassword(account, currentPassword, newPassword)
                .onSuccess { updated ->
                    currentAccount.value = updated
                    profileMessage.value = "Password changed successfully."
                }
                .onFailure { err -> profileMessage.value = err.message }
        }
    }

    fun signOutOffline() {
        accountRepository.signOut()
        currentAccount.value = null
        currentStreak.value = 0
        longestStreak.value = 0
        activeQuiz.value = null
        activeExam.value = null
        flashcardSession.value = null
        showNotificationCenter.value = false
        showSettingsSheet.value = false
        screenState.value = ScreenState.HOME
        authError.value = null
    }

    fun deleteCurrentAccount() {
        val account = currentAccount.value ?: return
        viewModelScope.launch {
            accountRepository.deleteAccount(account.id)
            emailQueue.clearLocalQueue()
            signOutOffline()
        }
    }

    // --- Navigation & Preferences ---

    fun navigateTo(state: ScreenState) {
        screenState.value = state
    }

    fun switchCourse(course: String) {
        currentCourse.value = course.lowercase(Locale.ROOT)
    }

    fun setAnalyticsCourseFilter(course: String) {
        analyticsCourseFilter.value = course.lowercase(Locale.ROOT)
    }

    fun openNotificationCenter() {
        showNotificationCenter.value = true
    }

    fun closeNotificationCenter() {
        showNotificationCenter.value = false
    }

    fun openSettingsSheet() {
        showSettingsSheet.value = true
    }

    fun closeSettingsSheet() {
        showSettingsSheet.value = false
    }

    fun toggleTheme() {
        updatePreferences { it.copy(isLightTheme = !it.isLightTheme) }
    }

    fun updatePreferences(transform: (StudyPreferences) -> StudyPreferences) {
        val accountId = currentAccount.value?.id
        val updated = transform(studyPrefs.value)
        studyPrefs.value = updated
        appPrefs.save(updated, accountId)
        PassiveRecallScheduler.scheduleOrCancelReminders(getApplication(), updated)
    }

    fun daysUntilExam(): Int {
        val diffMs = studyPrefs.value.examTargetDateMs - System.currentTimeMillis()
        return maxOf(0, (diffMs / 86_400_000L).toInt())
    }

    fun toggleShuffleEnabled(enabled: Boolean) {
        isShuffleEnabled.value = enabled
    }

    fun toggleTimerEnabled(enabled: Boolean) {
        isTimerEnabled.value = enabled
    }

    fun incrementElapsedSeconds() {
        val quiz = activeQuiz.value ?: return
        if (quiz.completed) return
        elapsedSeconds.value += 1
        val limit = quiz.questions.size * 36
        if (elapsedSeconds.value > limit && !isTimeExceeded.value) {
            isTimeExceeded.value = true
            showTimeExceededAlert.value = true
        }
    }

    fun dismissTimeAlert() {
        showTimeExceededAlert.value = false
    }

    fun resetTimer() {
        elapsedSeconds.value = 0
        isTimeExceeded.value = false
        showTimeExceededAlert.value = false
    }

    private suspend fun refreshStreakState() {
        val accountId = requireActiveAccountId() ?: return
        val s = repository.getStreak(accountId)
        currentStreak.value = s.currentStreak
        longestStreak.value = s.longestStreak
    }

    fun toggleBookmark(quiz: VerbatimQuiz, onCompleted: (Boolean) -> Unit = {}) {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch {
            val isAdded = repository.toggleBookmark(accountId, quiz)
            onCompleted(isAdded)
        }
    }

    suspend fun isBookmarked(scenario: String): Boolean {
        val accountId = requireActiveAccountId() ?: return false
        return repository.isBookmarked(accountId, scenario)
    }

    // --- Quiz Starters (All Shuffle A-D Options) ---

    fun startDailyQuickRecall() {
        val pool = topics.flatMap { it.quizzes }.shuffled()
        val chosen = QuestionShuffler.shuffleAllOptions(pool.take(minOf(4, pool.size)))
        if (chosen.isNotEmpty()) {
            launchQuizSession("Daily Quick Recall (4 Qs)", chosen)
        }
    }

    fun startTopicQuiz(weekName: String, courseOverride: String? = null) {
        val targetCourse = courseOverride ?: currentCourse.value
        val topicBundle = topics.find {
            it.topicName.equals(weekName, ignoreCase = true) &&
                it.category.equals(targetCourse, ignoreCase = true)
        } ?: topics.find { it.topicName.equals(weekName, ignoreCase = true) }

        if (topicBundle != null && topicBundle.quizzes.isNotEmpty()) {
            val ordered = if (isShuffleEnabled.value) topicBundle.quizzes.shuffled() else topicBundle.quizzes
            launchQuizSession(topicBundle.topicName, QuestionShuffler.shuffleAllOptions(ordered))
        }
    }

    fun startSrsDueQuiz() {
        val attempts = allAttempts.value
        val allQuizzes = topics
            .filter { it.category.equals(currentCourse.value, ignoreCase = true) }
            .flatMap { it.quizzes }

        val dueQuizzes = allQuizzes.filter { quiz ->
            val quizAttempts = attempts.filter { it.scenario == quiz.scenario }.sortedBy { it.timestamp }
            if (quizAttempts.isEmpty()) true
            else {
                val latest = quizAttempts.last()
                if (!latest.isCorrect) true
                else {
                    var consecutive = 0
                    for (i in quizAttempts.indices.reversed()) {
                        if (quizAttempts[i].isCorrect) consecutive++ else break
                    }
                    val intervalDays = when (consecutive) {
                        1 -> 1L
                        2 -> 3L
                        3 -> 7L
                        else -> 14L
                    }
                    System.currentTimeMillis() - latest.timestamp > intervalDays * 86_400_000L
                }
            }
        }.shuffled()

        val chosen = if (dueQuizzes.isNotEmpty()) dueQuizzes.take(minOf(dueQuizzes.size, 15))
        else allQuizzes.shuffled().take(minOf(allQuizzes.size, 15))

        if (chosen.isNotEmpty()) {
            val title = if (dueQuizzes.isNotEmpty()) "Spaced Repetition (SRS) Drill" else "SRS Caught Up • Fresh Drill"
            launchQuizSession(title, QuestionShuffler.shuffleAllOptions(chosen))
        }
    }

    fun startWeakestPracticeQuiz() {
        val attempts = allAttempts.value
        val allQuizzes = topics
            .filter { it.category.equals(currentCourse.value, ignoreCase = true) }
            .flatMap { it.quizzes }

        val accuracyMap = attempts.groupBy { it.scenario }.mapValues { (_, atts) ->
            atts.count { it.isCorrect }.toFloat() / atts.size.toFloat()
        }

        val weakQuizzes = allQuizzes
            .filter { accuracyMap.containsKey(it.scenario) && (accuracyMap[it.scenario] ?: 1f) < 1f }
            .sortedBy { accuracyMap[it.scenario] ?: 0f }

        val chosen = if (weakQuizzes.isNotEmpty()) weakQuizzes.take(20)
        else allQuizzes.shuffled().take(minOf(allQuizzes.size, 20))

        if (chosen.isNotEmpty()) {
            launchQuizSession("Weakest Focus Practice", QuestionShuffler.shuffleAllOptions(chosen))
        }
    }

    fun startMistakeDrill(courseFilter: String = "all") {
        val unresolved = allMistakes.value.filter {
            !it.isMastered && (courseFilter == "all" || it.courseCategory.equals(courseFilter, ignoreCase = true))
        }
        if (unresolved.isEmpty()) return

        val scenarioSet = unresolved.map { it.scenario }.toSet()
        val matching = topics.flatMap { it.quizzes }.filter { it.scenario in scenarioSet }.shuffled()
        if (matching.isNotEmpty()) {
            val title = if (courseFilter == "all") "Mistake Notebook Drill (${matching.size})" else "${courseDisplayName(courseFilter)} Mistakes"
            launchQuizSession(title, QuestionShuffler.shuffleAllOptions(matching.take(25)))
        }
    }

    fun startSingleScenarioQuiz(scenario: String) {
        val quiz = topics.flatMap { it.quizzes }.find { it.scenario == scenario } ?: return
        launchQuizSession("Rule Verification", listOf(QuestionShuffler.shuffleOptions(quiz)))
    }

    fun startRandomQuiz() {
        val allQuizzes = topics
            .filter { it.category.equals(currentCourse.value, ignoreCase = true) }
            .flatMap { it.quizzes }
            .shuffled()
        val chosen = allQuizzes.take(minOf(allQuizzes.size, 15))
        if (chosen.isNotEmpty()) {
            launchQuizSession("Random Cross-Week Drill", QuestionShuffler.shuffleAllOptions(chosen))
        }
    }

    private fun launchQuizSession(title: String, questions: List<VerbatimQuiz>) {
        val totalSeconds = questions.size * 36
        activeQuiz.value = ActiveQuizState(
            title = title,
            questions = questions,
            answers = List(questions.size) { -1 },
            timeLeftSeconds = totalSeconds,
            totalTimeSeconds = totalSeconds,
            questionStartedAtMs = System.currentTimeMillis()
        )
        resetTimer()
        navigateTo(ScreenState.QUIZ)
    }

    // --- 100-Question Bar Exam Simulator ---

    fun start100QuestionExam() {
        val categories = listOf("civil", "corporate", "property", "ethics", "criminal")
        val examQuestions = mutableListOf<VerbatimQuiz>()
        for (category in categories) {
            val selected = topics
                .filter { it.category.equals(category, ignoreCase = true) }
                .flatMap { it.quizzes }
                .shuffled()
                .take(20)
            examQuestions.addAll(selected)
        }
        val finalQuestions = QuestionShuffler.shuffleAllOptions(examQuestions.shuffled())
        activeExam.value = ActiveExamState(
            questions = finalQuestions,
            userAnswers = List(finalQuestions.size) { -1 },
            isSubmitted = false,
            timeLeftSeconds = 3600,
            correctCount = 0,
            timeTakenSeconds = 0
        )
        navigateTo(ScreenState.EXAM)
    }

    fun selectExamOption(questionIndex: Int, optionIndex: Int) {
        val exam = activeExam.value ?: return
        if (exam.isSubmitted) return
        val newAnswers = exam.userAnswers.toMutableList()
        if (questionIndex !in newAnswers.indices) return
        newAnswers[questionIndex] = optionIndex

        val newElapsed = exam.elapsedAtClick.toMutableList()
        while (newElapsed.size <= questionIndex) newElapsed.add(0)
        newElapsed[questionIndex] = exam.timeTakenSeconds

        activeExam.value = exam.copy(userAnswers = newAnswers, elapsedAtClick = newElapsed)
    }

    fun decrementExamTime() {
        val exam = activeExam.value ?: return
        if (exam.isSubmitted) return
        if (exam.timeLeftSeconds > 0) {
            val nextTimeLeft = exam.timeLeftSeconds - 1
            activeExam.value = exam.copy(
                timeLeftSeconds = nextTimeLeft,
                timeTakenSeconds = exam.timeTakenSeconds + 1
            )
            if (nextTimeLeft == 0) submitExam()
        }
    }

    fun submitExam() {
        val exam = activeExam.value ?: return
        if (exam.isSubmitted) return
        val accountId = requireActiveAccountId() ?: return

        val questionsToSave = exam.questions.zip(exam.userAnswers)
        val computedCorrect = questionsToSave.count { (q, selected) -> selected == q.correctIndex }

        activeExam.value = exam.copy(
            isSubmitted = true,
            correctCount = computedCorrect
        )

        viewModelScope.launch {
            questionsToSave.forEachIndexed { qIdx, (question, selected) ->
                if (selected < 0) return@forEachIndexed
                var latencyMs = if (exam.elapsedAtClick.getOrElse(qIdx) { 0 } > 0) {
                    val currentClick = exam.elapsedAtClick[qIdx].toLong() * 1000L
                    val prevClick = if (qIdx > 0) exam.elapsedAtClick[qIdx - 1].toLong() * 1000L else 0L
                    val diff = currentClick - prevClick
                    if (diff > 0L) diff else 8000L
                } else {
                    if (exam.questions.isNotEmpty()) (exam.timeTakenSeconds.toLong() * 1000L / exam.questions.size).coerceAtLeast(3000L) else 6000L
                }
                latencyMs = latencyMs.coerceIn(1000L, 120_000L)
                repository.saveAttempt(accountId, question, selected, latencyMs)
            }
            refreshStreakState()
            val pct = if (exam.questions.isNotEmpty()) (computedCorrect * 100) / exam.questions.size else 0
            recordCompletedStudyAction(isPositiveMilestone = pct >= 70)
        }
    }

    fun resetExam() {
        activeExam.value = null
    }

    // --- Active Quiz Controls ---

    fun restartQuiz() {
        val state = activeQuiz.value ?: return
        val reshuffled = QuestionShuffler.shuffleAllOptions(state.questions)
        val totalSeconds = reshuffled.size * 36
        activeQuiz.value = ActiveQuizState(
            title = state.title,
            questions = reshuffled,
            answers = List(reshuffled.size) { -1 },
            timeLeftSeconds = totalSeconds,
            totalTimeSeconds = totalSeconds,
            questionStartedAtMs = System.currentTimeMillis()
        )
        resetTimer()
    }

    fun selectQuizOption(questionIndex: Int, optionIndex: Int) {
        val quiz = activeQuiz.value ?: return
        if (quiz.completed) return
        val newAnswers = quiz.answers.toMutableList()
        if (questionIndex !in newAnswers.indices) return
        newAnswers[questionIndex] = optionIndex

        val currentElapsed = (quiz.totalTimeSeconds - quiz.timeLeftSeconds).coerceAtLeast(1)
        val newElapsed = quiz.elapsedAtClick.toMutableList()
        while (newElapsed.size <= questionIndex) newElapsed.add(0)
        newElapsed[questionIndex] = currentElapsed

        activeQuiz.value = quiz.copy(answers = newAnswers, elapsedAtClick = newElapsed)
    }

    fun decrementQuizTime() {
        val quiz = activeQuiz.value ?: return
        if (quiz.completed) return
        if (quiz.timeLeftSeconds > 0) {
            val next = quiz.timeLeftSeconds - 1
            activeQuiz.value = quiz.copy(timeLeftSeconds = next)
            if (next == 0) submitQuiz()
        }
    }

    fun submitQuiz() {
        val quiz = activeQuiz.value ?: return
        if (quiz.completed) return
        val accountId = requireActiveAccountId() ?: return

        val pairs = quiz.questions.zip(quiz.answers)
        val computedCorrect = pairs.count { (q, sel) -> sel == q.correctIndex }

        activeQuiz.value = quiz.copy(
            completed = true,
            correctAnswersCount = computedCorrect
        )

        viewModelScope.launch {
            pairs.forEachIndexed { qIdx, (question, selected) ->
                if (selected < 0) return@forEachIndexed
                var latencyMs = if (quiz.elapsedAtClick.getOrElse(qIdx) { 0 } > 0) {
                    val cur = quiz.elapsedAtClick[qIdx].toLong() * 1000L
                    val prev = if (qIdx > 0) quiz.elapsedAtClick[qIdx - 1].toLong() * 1000L else 0L
                    val diff = cur - prev
                    if (diff > 0L) diff else 7000L
                } else {
                    val spent = (quiz.totalTimeSeconds - quiz.timeLeftSeconds).coerceAtLeast(1)
                    if (quiz.questions.isNotEmpty()) (spent.toLong() * 1000L / quiz.questions.size).coerceAtLeast(2000L) else 6000L
                }
                latencyMs = latencyMs.coerceIn(1000L, 120_000L)
                repository.saveAttempt(accountId, question, selected, latencyMs)
            }
            refreshStreakState()
            val pct = if (quiz.questions.isNotEmpty()) (computedCorrect * 100) / quiz.questions.size else 0
            recordCompletedStudyAction(isPositiveMilestone = pct >= 70)
        }
    }

    // --- Rule Flashcards Engine ---

    fun startFlashcards(source: String = "course", courseFilter: String = currentCourse.value) {
        val allQuizzes = topics.flatMap { it.quizzes }
        val (title, deck) = when (source) {
            "mistakes" -> {
                val mistakeSet = allMistakes.value.filter { !it.isMastered }.map { it.scenario }.toSet()
                "Mistake Rule Flashcards" to allQuizzes.filter { it.scenario in mistakeSet }.shuffled()
            }
            "bookmarks" -> {
                val bmSet = allBookmarks.value.map { it.scenario }.toSet()
                "Bookmarked Rule Flashcards" to allQuizzes.filter { it.scenario in bmSet }.shuffled()
            }
            else -> {
                val cards = if (courseFilter == "all") allQuizzes.shuffled().take(25)
                else allQuizzes.filter { it.courseCategory.equals(courseFilter, ignoreCase = true) }.shuffled().take(25)
                "${courseDisplayName(courseFilter)} Flashcards" to cards
            }
        }
        if (deck.isEmpty()) return
        flashcardSession.value = FlashcardSessionState(
            deckTitle = title,
            cards = QuestionShuffler.shuffleAllOptions(deck)
        )
        navigateTo(ScreenState.FLASHCARDS)
    }

    fun flipFlashcard() {
        val session = flashcardSession.value ?: return
        if (session.completed) return
        flashcardSession.value = session.copy(isFlipped = !session.isFlipped)
    }

    fun rateFlashcard(mastered: Boolean) {
        val session = flashcardSession.value ?: return
        val accountId = requireActiveAccountId() ?: return
        if (session.completed) return
        val card = session.cards.getOrNull(session.currentIndex) ?: return

        viewModelScope.launch {
            repository.recordFlashcardOutcome(accountId, card, mastered)
            refreshStreakState()
        }

        val nextMastered = session.masteredCount + if (mastered) 1 else 0
        val nextReview = session.reviewAgainCount + if (!mastered) 1 else 0

        if (session.currentIndex + 1 < session.cards.size) {
            flashcardSession.value = session.copy(
                currentIndex = session.currentIndex + 1,
                isFlipped = false,
                masteredCount = nextMastered,
                reviewAgainCount = nextReview
            )
        } else {
            flashcardSession.value = session.copy(
                isFlipped = false,
                masteredCount = nextMastered,
                reviewAgainCount = nextReview,
                completed = true
            )
            recordCompletedStudyAction(isPositiveMilestone = true)
        }
    }

    // --- Mistake Notebook Actions ---

    fun setMistakeMastered(scenario: String, mastered: Boolean) {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch { repository.setMistakeMastered(accountId, scenario, mastered) }
    }

    fun deleteMistake(scenario: String) {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch { repository.deleteMistake(accountId, scenario) }
    }

    // --- Notification Actions ---

    fun sendRecallNotificationNow() {
        val accountId = requireActiveAccountId() ?: return
        val prefs = studyPrefs.value
        val filteredQuizzes = if (prefs.notificationCourseFilter.equals("all", ignoreCase = true)) {
            topics.flatMap { it.quizzes }
        } else {
            topics
                .filter { it.category.equals(prefs.notificationCourseFilter, ignoreCase = true) }
                .flatMap { it.quizzes }
        }
        if (filteredQuizzes.isEmpty()) return

        val activeMistakeScenarios = allMistakes.value.filter { !it.isMastered }.map { it.scenario }.toSet()
        val pool = if (prefs.weakSpotsOnly && activeMistakeScenarios.isNotEmpty()) {
            filteredQuizzes.filter { it.scenario in activeMistakeScenarios }.ifEmpty { filteredQuizzes }
        } else filteredQuizzes

        val latestRule = allNotifications.value.firstOrNull()?.ruleFact
        val candidates = pool.filter { quiz ->
            val rule = quiz.verbatimCorrection.ifBlank { "Binding Rule: ${quiz.options.getOrElse(quiz.correctIndex) { "" }}" }
            rule != latestRule
        }.ifEmpty { pool }

        val chosen = candidates.random()
        val correctText = chosen.options.getOrElse(chosen.correctIndex) { "" }
        val ruleText = chosen.verbatimCorrection.ifBlank { "Binding Rule: $correctText" }
        val shortTag = chosen.weekName.replace("WEEK ", "W", ignoreCase = true).uppercase()
        val title = "Law School Primus • $shortTag"

        viewModelScope.launch {
            repository.saveNotification(
                PassiveNotification(
                    accountId = accountId,
                    scenario = chosen.scenario,
                    topicName = "${chosen.courseCategory.uppercase()} • ${chosen.weekName}",
                    ruleFact = ruleText,
                    timestamp = System.currentTimeMillis(),
                    isRead = false
                )
            )
            val posted = PassiveRecallScheduler.postRecallNotification(getApplication(), title, ruleText)
            notificationFeedback.value = if (posted) {
                "Recall card pushed to your notification tray and saved below."
            } else {
                "Saved to Notification Center. Enable Android notification permission above to receive system tray alerts."
            }
        }
    }

    fun clearNotificationFeedback() {
        notificationFeedback.value = null
    }

    fun markNotificationAsRead(id: Long) {
        viewModelScope.launch { repository.markNotificationAsRead(id) }
    }

    fun markAllNotificationsAsRead() {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch { repository.markAllNotificationsAsRead(accountId) }
    }

    fun clearNotifications() {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch { repository.clearNotifications(accountId) }
    }

    fun resetDatabase() {
        val accountId = requireActiveAccountId() ?: return
        viewModelScope.launch {
            repository.clearAllStudyData(accountId)
            refreshStreakState()
        }
    }

    // --- Honest & Accurate Analytics Engine ---

    private fun computeAnalyticsSnapshot(
        attempts: List<QuizAttempt>,
        filter: String,
        streak: Int
    ): AnalyticsSnapshot {
        val allCourses = listOf("corporate", "civil", "property", "ethics", "criminal")
        val topicCourseLookup = topics.associate { it.topicName.lowercase(Locale.ROOT) to it.category.lowercase(Locale.ROOT) }

        fun resolveCategory(attempt: QuizAttempt): String {
            if (attempt.courseCategory.isNotBlank()) return attempt.courseCategory.lowercase(Locale.ROOT)
            return topicCourseLookup[attempt.weekName.lowercase(Locale.ROOT)] ?: "corporate"
        }

        val courseBreakdowns = allCourses.map { courseKey ->
            val totalQ = topics.filter { it.category.equals(courseKey, ignoreCase = true) }.sumOf { it.quizzes.size }
            val cAttempts = attempts.filter { resolveCategory(it) == courseKey }
            val cCorrect = cAttempts.count { it.isCorrect }
            val acc = if (cAttempts.isNotEmpty()) (cCorrect.toFloat() / cAttempts.size) * 100f else 0f
            CourseAnalytic(
                courseKey = courseKey,
                displayName = courseDisplayName(courseKey),
                totalQuestions = totalQ,
                totalAnswered = cAttempts.size,
                correctCount = cCorrect,
                accuracyPercent = acc
            )
        }

        val filteredTopics = if (filter == "all") topics else topics.filter { it.category.equals(filter, ignoreCase = true) }
        val filteredAttempts = if (filter == "all") attempts else attempts.filter { resolveCategory(it) == filter }
        val totalBankQ = filteredTopics.sumOf { it.quizzes.size }

        val weekBreakdowns = filteredTopics.map { topic ->
            val wAttempts = filteredAttempts.filter { it.weekName.equals(topic.topicName, ignoreCase = true) }
            val wCorrect = wAttempts.count { it.isCorrect }
            val uniqueTested = wAttempts.map { it.scenario }.toSet().size
            val acc = if (wAttempts.isNotEmpty()) (wCorrect.toFloat() / wAttempts.size) * 100f else 0f
            WeekAnalytic(
                weekName = topic.topicName,
                courseCategory = topic.category,
                totalQuestionsInTopic = topic.quizzes.size,
                uniqueTestedCount = uniqueTested,
                totalAnswered = wAttempts.size,
                correctCount = wCorrect,
                accuracyPercent = acc
            )
        }

        val weakest = weekBreakdowns
            .filter { it.totalAnswered > 0 && it.accuracyPercent < 70f }
            .sortedBy { it.accuracyPercent }

        val totalAtt = filteredAttempts.size
        val correctAtt = filteredAttempts.count { it.isCorrect }
        val overallAcc = if (totalAtt > 0) (correctAtt.toFloat() / totalAtt) * 100f else 0f
        val uniqueTested = filteredAttempts.map { it.scenario }.toSet().size
        val coverage = if (totalBankQ > 0) (uniqueTested.toFloat() / totalBankQ) * 100f else 0f

        if (totalAtt == 0) {
            return AnalyticsSnapshot(
                courseFilter = filter,
                totalBankQuestions = totalBankQ,
                courseBreakdowns = courseBreakdowns,
                weekBreakdowns = weekBreakdowns
            )
        }

        val quizLookup = filteredTopics.flatMap { it.quizzes }.associateBy { it.scenario }
        val groupedByScenario = filteredAttempts.groupBy { it.scenario }

        var totalWeight = 0f
        var earnedWeight = 0f
        var retentionSum = 0f
        var retentionCount = 0
        val now = System.currentTimeMillis()

        groupedByScenario.forEach { (scenario, scAttempts) ->
            val ordered = scAttempts.sortedBy { it.timestamp }
            val latest = ordered.last()
            val quiz = quizLookup[scenario]
            var weight = 2.0f
            if ((quiz?.scenario?.length ?: 0) > 150) weight += 1.0f
            val failedBefore = ordered.count { !it.isCorrect }
            weight += minOf(1.5f, failedBefore * 0.4f)

            totalWeight += weight
            if (latest.isCorrect) earnedWeight += weight

            if (!latest.isCorrect) {
                retentionSum += 20f
            } else {
                var streakCorrect = 0
                for (i in ordered.indices.reversed()) {
                    if (ordered[i].isCorrect) streakCorrect++ else break
                }
                val elapsedDays = ((now - latest.timestamp).coerceAtLeast(0L)) / 86_400_000f
                val stabilityDays = when (streakCorrect) {
                    1 -> 2.5f
                    2 -> 6.0f
                    3 -> 14.0f
                    else -> 30.0f
                }
                val decayed = (100f * exp((-elapsedDays / stabilityDays).toDouble())).toFloat()
                retentionSum += decayed.coerceIn(20f, 100f)
            }
            retentionCount++
        }

        val testedMastery = if (totalWeight > 0f) (earnedWeight / totalWeight) * 100f else overallAcc
        val retentionAvg = if (retentionCount > 0) retentionSum / retentionCount else null

        val validTimed = filteredAttempts.filter { it.responseTimeMs > 0L }
        val avgRespSec = if (validTimed.isNotEmpty()) {
            (validTimed.map { it.responseTimeMs }.average() / 1000.0).toFloat()
        } else null

        val velocityScore = if (validTimed.isNotEmpty()) {
            val sum = validTimed.sumOf { att ->
                val sec = att.responseTimeMs / 1000f
                when {
                    att.isCorrect && sec in 3f..18f -> 100.0
                    att.isCorrect && sec > 18f -> maxOf(65.0, 100.0 - (sec - 18.0) * 1.5)
                    att.isCorrect -> 95.0
                    !att.isCorrect && sec < 4f -> 30.0
                    else -> 45.0
                }
            }
            (sum / validTimed.size).toFloat()
        } else null

        val confidenceFactor = minOf(1f, totalAtt / 25f)
        val rawPass = (testedMastery * 0.55f) + ((retentionAvg ?: testedMastery) * 0.25f) + ((velocityScore ?: 75f) * 0.20f)
        val streakBonus = if (streak >= 3) 4f else 0f
        val passProb = ((rawPass * confidenceFactor) + (overallAcc * (1f - confidenceFactor)) + streakBonus).coerceIn(5f, 99f)

        var procTotal = 0
        var procCorrect = 0
        var statTotal = 0
        var statCorrect = 0
        filteredAttempts.forEach { att ->
            val q = quizLookup[att.scenario]
            val text = ((q?.scenario ?: att.scenario) + " " + (q?.verbatimCorrection ?: "")).lowercase(Locale.ROOT)
            val isProc = listOf("court", "jurisdiction", "parties", "procedure", "suit", "motion", "pleading", "appeal", "judge", "writ", "summons").any { it in text }
            if (isProc) {
                procTotal++
                if (att.isCorrect) procCorrect++
            } else {
                statTotal++
                if (att.isCorrect) statCorrect++
            }
        }

        val recentSession = attempts.filter { now - it.timestamp < 2L * 3600L * 1000L }.sortedBy { it.timestamp }
        val fatigueMsg = if (recentSession.size >= 12) {
            val half = recentSession.size / 2
            val earlyErr = recentSession.take(half).count { !it.isCorrect }.toFloat() / half
            val lateErr = recentSession.takeLast(half).count { !it.isCorrect }.toFloat() / half
            val spike = ((lateErr - earlyErr) * 100f).toInt()
            if (spike >= 18) {
                "Fatigue alert: Error rate rose by $spike% in your last $half answers. Take a 10-minute breather."
            } else null
        } else null

        val chrono = filteredAttempts.sortedBy { it.timestamp }
        val bucketSize = maxOf(1, chrono.size / 10)
        val trendPoints = chrono.chunked(bucketSize).takeLast(10).map { chunk ->
            (chunk.count { it.isCorrect }.toFloat() / chunk.size) * 100f
        }

        return AnalyticsSnapshot(
            courseFilter = filter,
            totalAttempts = totalAtt,
            correctAttempts = correctAtt,
            overallAccuracy = overallAcc,
            uniqueTestedCount = uniqueTested,
            totalBankQuestions = totalBankQ,
            coveragePercent = coverage,
            testedMasteryPercent = testedMastery,
            ebbinghausRetentionPercent = retentionAvg,
            avgResponseSeconds = avgRespSec,
            cognitiveVelocityScore = velocityScore,
            examPassProbability = passProb,
            fatigueAlert = fatigueMsg,
            proceduralAccuracy = if (procTotal > 0) (procCorrect * 100) / procTotal else null,
            statutoryAccuracy = if (statTotal > 0) (statCorrect * 100) / statTotal else null,
            courseBreakdowns = courseBreakdowns,
            weekBreakdowns = weekBreakdowns,
            weakestWeeks = weakest,
            recentAccuracyPoints = trendPoints
        )
    }

    companion object {
        fun courseDisplayName(key: String): String = when (key.lowercase(Locale.ROOT)) {
            "civil" -> "Civil Litigation"
            "corporate" -> "Corporate Law"
            "property" -> "Property Law"
            "ethics" -> "Professional Ethics"
            "criminal" -> "Criminal Litigation"
            else -> "All 5 Courses"
        }

        fun courseShortName(key: String): String = when (key.lowercase(Locale.ROOT)) {
            "civil" -> "Civil"
            "corporate" -> "Corporate"
            "property" -> "Property"
            "ethics" -> "Ethics"
            "criminal" -> "Criminal"
            else -> "All"
        }
    }
}
