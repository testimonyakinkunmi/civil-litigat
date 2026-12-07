package com.example.multiplayer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ArenaMode {
    IDLE,
    LAN_HOST_LOBBY,
    LAN_JOIN_LOBBY,
    LAN_LIVE_MATCH,
    ASYNC_CREATE_PLAY,
    ASYNC_ACCEPT_PLAY,
    ASYNC_VERDICT,
    PASS_AND_PLAY_P1,
    PASS_AND_PLAY_HANDOFF,
    PASS_AND_PLAY_P2,
    PASS_AND_PLAY_VERDICT
}

data class ActiveMultiplayerRound(
    val mode: ArenaMode,
    val course: String,
    val seed: Long,
    val questions: List<VerbatimQuiz>,
    val currentIndex: Int = 0,
    val selectedOption: Int? = null,
    val isLocked: Boolean = false,
    val points: Int = 0,
    val correctCount: Int = 0,
    val startTimeMs: Long = System.currentTimeMillis(),
    val questionStartedAtMs: Long = System.currentTimeMillis(),
    val secondsPerQuestion: Int = 30,
    val questionTimeLeft: Int = 30,
    val isHost: Boolean = false,
    val isGroupMode: Boolean = false,
    val completed: Boolean = false,
    // Async challenge metadata
    val incomingChallenge: AsyncChallengePayload? = null,
    val generatedChallengeCode: String = "",
    val generatedShareText: String = "",
    // Pass-and-Play metadata
    val player1Name: String = "Counsel 1",
    val player2Name: String = "Counsel 2",
    val player1Score: Int = 0,
    val player1Seconds: Int = 0
)

data class LeaderboardEntry(
    val name: String,
    val matchesPlayed: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val avgAccuracy: Int,
    val rating: Int,
    val isSelf: Boolean = false
)

class MultiplayerViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = QuizRepository(application, db.quizDao())
    private val appPrefs = AppPreferences(application)
    private val topics: List<TopicBundle> = repository.loadVerbatimTopics()

    val lanEngine = LanArenaEngine(application)

    val arenaMode = MutableStateFlow(ArenaMode.IDLE)
    val activeRound = MutableStateFlow<ActiveMultiplayerRound?>(null)
    val asyncError = MutableStateFlow<String?>(null)

    private val _matchCompletedEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val matchCompletedEvents: SharedFlow<Boolean> = _matchCompletedEvents.asSharedFlow()

    // Room setup options
    val selectedCourse = MutableStateFlow("all")
    val selectedQuestionCount = MutableStateFlow(10)
    val selectedSecondsPerQ = MutableStateFlow(30)
    val selectedIsGroup = MutableStateFlow(false)

    val matchHistory: StateFlow<List<MultiplayerMatchRecord>> = repository.allMultiplayerMatches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leaderboard: StateFlow<List<LeaderboardEntry>> = matchHistory.map { matches ->
        buildLeaderboard(matches, appPrefs.load().advocateName)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            lanEngine.incomingMatchStart.collect { config ->
                if (config != null && arenaMode.value == ArenaMode.LAN_JOIN_LOBBY) {
                    lanEngine.consumeIncomingMatchStart()
                    launchLanMatchInternal(config, isHost = false)
                }
            }
        }
    }

    fun startLanDiscovery() {
        lanEngine.startDiscovery()
    }

    fun stopLanDiscovery() {
        lanEngine.stopDiscovery()
    }

    fun openHostLobby(hostName: String) {
        arenaMode.value = ArenaMode.LAN_HOST_LOBBY
        lanEngine.startHostRoom(
            hostName = hostName,
            course = selectedCourse.value,
            isGroupMode = selectedIsGroup.value
        )
    }

    fun joinDiscoveredRoom(room: DiscoveredLanRoom, playerName: String) {
        arenaMode.value = ArenaMode.LAN_JOIN_LOBBY
        lanEngine.joinRoom(room.hostIp, room.port, room.pin, playerName)
    }

    fun joinRoomByCode(code: String, playerName: String) {
        arenaMode.value = ArenaMode.LAN_JOIN_LOBBY
        lanEngine.joinRoomByCode(code, playerName)
    }

    fun hostStartLiveMatch() {
        val seed = System.currentTimeMillis() and 0x7FFFFFFFL
        val config = LanMatchConfig(
            seed = seed,
            course = selectedCourse.value,
            questionCount = selectedQuestionCount.value,
            secondsPerQuestion = selectedSecondsPerQ.value,
            isGroupMode = selectedIsGroup.value
        )
        lanEngine.hostBroadcastMatchStart(config)
        launchLanMatchInternal(config, isHost = true)
    }

    private fun launchLanMatchInternal(config: LanMatchConfig, isHost: Boolean) {
        val questions = QuestionShuffler.buildSeededMatchQuestions(
            topics = topics,
            course = config.course,
            count = config.questionCount,
            seed = config.seed
        )
        if (questions.isEmpty()) return
        val now = System.currentTimeMillis()
        activeRound.value = ActiveMultiplayerRound(
            mode = ArenaMode.LAN_LIVE_MATCH,
            course = config.course,
            seed = config.seed,
            questions = questions,
            startTimeMs = now,
            questionStartedAtMs = now,
            secondsPerQuestion = config.secondsPerQuestion,
            questionTimeLeft = config.secondsPerQuestion,
            isHost = isHost,
            isGroupMode = config.isGroupMode
        )
        arenaMode.value = ArenaMode.LAN_LIVE_MATCH
    }

    // Async Challenge Creation
    fun startAsyncChallengeCreator() {
        asyncError.value = null
        val seed = (System.currentTimeMillis() xor (1000..999999).random().toLong()) and 0x7FFFFFFFL
        val questions = QuestionShuffler.buildSeededMatchQuestions(
            topics = topics,
            course = selectedCourse.value,
            count = selectedQuestionCount.value,
            seed = seed
        )
        if (questions.isEmpty()) {
            asyncError.value = "No questions available for this course."
            return
        }
        val now = System.currentTimeMillis()
        activeRound.value = ActiveMultiplayerRound(
            mode = ArenaMode.ASYNC_CREATE_PLAY,
            course = selectedCourse.value,
            seed = seed,
            questions = questions,
            startTimeMs = now,
            questionStartedAtMs = now,
            secondsPerQuestion = 35,
            questionTimeLeft = 35
        )
        arenaMode.value = ArenaMode.ASYNC_CREATE_PLAY
    }

    // Async Challenge Acceptance
    fun acceptAsyncChallengeCode(rawCode: String) {
        asyncError.value = null
        val decoded = AsyncChallengeCodec.decode(rawCode)
        decoded.onFailure { err ->
            asyncError.value = err.message ?: "Invalid challenge code."
        }.onSuccess { payload ->
            val questions = QuestionShuffler.buildSeededMatchQuestions(
                topics = topics,
                course = payload.courseCode,
                count = payload.questionCount,
                seed = payload.seed
            )
            if (questions.isEmpty()) {
                asyncError.value = "Could not load questions for this challenge."
                return
            }
            val now = System.currentTimeMillis()
            activeRound.value = ActiveMultiplayerRound(
                mode = ArenaMode.ASYNC_ACCEPT_PLAY,
                course = payload.courseCode,
                seed = payload.seed,
                questions = questions,
                startTimeMs = now,
                questionStartedAtMs = now,
                secondsPerQuestion = 35,
                questionTimeLeft = 35,
                incomingChallenge = payload
            )
            arenaMode.value = ArenaMode.ASYNC_ACCEPT_PLAY
        }
    }

    // Pass-and-Play 1v1 Local Match
    fun startPassAndPlay(player1Name: String, player2Name: String) {
        val seed = (System.currentTimeMillis() xor (100..99999).random().toLong()) and 0x7FFFFFFFL
        val questions = QuestionShuffler.buildSeededMatchQuestions(
            topics = topics,
            course = selectedCourse.value,
            count = selectedQuestionCount.value,
            seed = seed
        )
        if (questions.isEmpty()) return
        val now = System.currentTimeMillis()
        activeRound.value = ActiveMultiplayerRound(
            mode = ArenaMode.PASS_AND_PLAY_P1,
            course = selectedCourse.value,
            seed = seed,
            questions = questions,
            startTimeMs = now,
            questionStartedAtMs = now,
            secondsPerQuestion = 30,
            questionTimeLeft = 30,
            player1Name = player1Name.trim().ifBlank { "Counsel 1" },
            player2Name = player2Name.trim().ifBlank { "Counsel 2" }
        )
        arenaMode.value = ArenaMode.PASS_AND_PLAY_P1
    }

    fun startPassAndPlayPlayer2() {
        val current = activeRound.value ?: return
        val now = System.currentTimeMillis()
        activeRound.value = current.copy(
            mode = ArenaMode.PASS_AND_PLAY_P2,
            currentIndex = 0,
            selectedOption = null,
            isLocked = false,
            points = 0,
            correctCount = 0,
            startTimeMs = now,
            questionStartedAtMs = now,
            questionTimeLeft = current.secondsPerQuestion,
            completed = false
        )
        arenaMode.value = ArenaMode.PASS_AND_PLAY_P2
    }

    fun selectAnswer(optionIndex: Int) {
        val round = activeRound.value ?: return
        if (round.isLocked || round.completed) return
        val question = round.questions.getOrNull(round.currentIndex) ?: return

        val elapsedMs = (System.currentTimeMillis() - round.questionStartedAtMs).coerceIn(500L, 60_000L)
        val isCorrect = (optionIndex == question.correctIndex)
        val speedBonus = if (isCorrect) {
            ((round.questionTimeLeft.toFloat() / round.secondsPerQuestion.coerceAtLeast(1)) * 50f).toInt().coerceIn(0, 50)
        } else 0
        val newPoints = round.points + if (isCorrect) (100 + speedBonus) else 0
        val newCorrect = round.correctCount + if (isCorrect) 1 else 0

        // Also persist attempt into Room so multiplayer study counts toward daily goal & mistakes!
        if (round.mode != ArenaMode.PASS_AND_PLAY_P2) {
            val activeId = appPrefs.getActiveAccountId()
            if (activeId != null) {
                viewModelScope.launch {
                    repository.saveAttempt(activeId, question, optionIndex, elapsedMs)
                }
            }
        }

        val updated = round.copy(
            selectedOption = optionIndex,
            isLocked = true,
            points = newPoints,
            correctCount = newCorrect
        )
        activeRound.value = updated

        if (round.mode == ArenaMode.LAN_LIVE_MATCH) {
            lanEngine.reportLocalProgress(
                points = newPoints,
                correct = newCorrect,
                answered = round.currentIndex + 1,
                finished = (round.currentIndex + 1 >= round.questions.size),
                isHost = round.isHost
            )
        }
    }

    fun tickQuestionTimer() {
        val round = activeRound.value ?: return
        if (round.isLocked || round.completed) return
        if (round.questionTimeLeft > 1) {
            activeRound.value = round.copy(questionTimeLeft = round.questionTimeLeft - 1)
        } else {
            // Time expired: lock with -1
            selectAnswer(-1)
        }
    }

    fun nextQuestion() {
        val round = activeRound.value ?: return
        if (round.currentIndex + 1 < round.questions.size) {
            activeRound.value = round.copy(
                currentIndex = round.currentIndex + 1,
                selectedOption = null,
                isLocked = false,
                questionStartedAtMs = System.currentTimeMillis(),
                questionTimeLeft = round.secondsPerQuestion
            )
        } else {
            finishCurrentRound(round)
        }
    }

    private fun finishCurrentRound(round: ActiveMultiplayerRound) {
        val durationSec = ((System.currentTimeMillis() - round.startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        val selfName = appPrefs.load().advocateName

        val activeId = appPrefs.getActiveAccountId() ?: 1L
        when (round.mode) {
            ArenaMode.LAN_LIVE_MATCH -> {
                lanEngine.reportLocalProgress(
                    points = round.points,
                    correct = round.correctCount,
                    answered = round.questions.size,
                    finished = true,
                    isHost = round.isHost
                )
                val ranked = lanEngine.players.value.sortedByDescending { it.points }
                val myRank = (ranked.indexOfFirst { it.name.equals(selfName, ignoreCase = true) }.takeIf { it >= 0 } ?: 0) + 1
                val topOpp = ranked.firstOrNull { !it.name.equals(selfName, ignoreCase = true) }
                val won = myRank == 1 && ranked.size > 1 && (topOpp == null || round.points > topOpp.points)
                val draw = topOpp != null && round.points == topOpp.points

                activeRound.value = round.copy(completed = true)
                viewModelScope.launch {
                    repository.saveMultiplayerMatch(
                        activeId,
                        MultiplayerMatchRecord(
                            mode = if (round.isGroupMode) "WIFI_GROUP" else "WIFI_DUEL",
                            courseCategory = round.course,
                            seed = round.seed,
                            playerName = selfName,
                            playerScore = round.correctCount,
                            totalQuestions = round.questions.size,
                            opponentName = topOpp?.name ?: "Solo Room",
                            opponentScore = topOpp?.correctCount ?: 0,
                            rank = myRank,
                            totalPlayers = maxOf(1, ranked.size),
                            durationSeconds = durationSec,
                            won = won,
                            isDraw = draw
                        )
                    )
                    val accPct = if (round.questions.isNotEmpty()) (round.correctCount * 100) / round.questions.size else 0
                    _matchCompletedEvents.tryEmit(won || accPct >= 70)
                }
            }

            ArenaMode.ASYNC_CREATE_PLAY -> {
                val payload = AsyncChallengePayload(
                    courseCode = round.course,
                    seed = round.seed,
                    questionCount = round.questions.size,
                    challengerScore = round.correctCount,
                    challengerSeconds = durationSec,
                    challengerName = selfName
                )
                val code = AsyncChallengeCodec.encode(payload)
                val shareText = AsyncChallengeCodec.buildShareText(payload, code)
                activeRound.value = round.copy(
                    completed = true,
                    generatedChallengeCode = code,
                    generatedShareText = shareText
                )
                arenaMode.value = ArenaMode.ASYNC_VERDICT
            }

            ArenaMode.ASYNC_ACCEPT_PLAY -> {
                val opp = round.incomingChallenge
                val won = opp != null && (
                    round.correctCount > opp.challengerScore ||
                        (round.correctCount == opp.challengerScore && durationSec < opp.challengerSeconds)
                    )
                val draw = opp != null && round.correctCount == opp.challengerScore && durationSec == opp.challengerSeconds

                val rematchSeed = (System.currentTimeMillis() xor 0x5A5A5AL) and 0x7FFFFFFFL
                val replyPayload = AsyncChallengePayload(
                    courseCode = round.course,
                    seed = round.seed,
                    questionCount = round.questions.size,
                    challengerScore = round.correctCount,
                    challengerSeconds = durationSec,
                    challengerName = selfName
                )
                val replyCode = AsyncChallengeCodec.encode(replyPayload)
                val shareText = AsyncChallengeCodec.buildShareText(replyPayload, replyCode)

                activeRound.value = round.copy(
                    completed = true,
                    generatedChallengeCode = replyCode,
                    generatedShareText = shareText
                )
                arenaMode.value = ArenaMode.ASYNC_VERDICT

                if (opp != null) {
                    viewModelScope.launch {
                        repository.saveMultiplayerMatch(
                            activeId,
                            MultiplayerMatchRecord(
                                mode = "ASYNC_CODE",
                                courseCategory = round.course,
                                seed = round.seed,
                                playerName = selfName,
                                playerScore = round.correctCount,
                                totalQuestions = round.questions.size,
                                opponentName = opp.challengerName,
                                opponentScore = opp.challengerScore,
                                rank = if (won || draw) 1 else 2,
                                totalPlayers = 2,
                                durationSeconds = durationSec,
                                won = won,
                                isDraw = draw
                            )
                        )
                        val accPct = if (round.questions.isNotEmpty()) (round.correctCount * 100) / round.questions.size else 0
                        _matchCompletedEvents.tryEmit(won || accPct >= 70)
                    }
                }
            }

            ArenaMode.PASS_AND_PLAY_P1 -> {
                activeRound.value = round.copy(
                    mode = ArenaMode.PASS_AND_PLAY_HANDOFF,
                    player1Score = round.correctCount,
                    player1Seconds = durationSec,
                    completed = false
                )
                arenaMode.value = ArenaMode.PASS_AND_PLAY_HANDOFF
            }

            ArenaMode.PASS_AND_PLAY_P2 -> {
                val p1Won = round.player1Score > round.correctCount ||
                    (round.player1Score == round.correctCount && round.player1Seconds < durationSec)
                val draw = round.player1Score == round.correctCount && round.player1Seconds == durationSec
                activeRound.value = round.copy(completed = true, mode = ArenaMode.PASS_AND_PLAY_VERDICT)
                arenaMode.value = ArenaMode.PASS_AND_PLAY_VERDICT

                viewModelScope.launch {
                    repository.saveMultiplayerMatch(
                        activeId,
                        MultiplayerMatchRecord(
                            mode = "PASS_AND_PLAY",
                            courseCategory = round.course,
                            seed = round.seed,
                            playerName = round.player1Name,
                            playerScore = round.player1Score,
                            totalQuestions = round.questions.size,
                            opponentName = round.player2Name,
                            opponentScore = round.correctCount,
                            rank = if (p1Won || draw) 1 else 2,
                            totalPlayers = 2,
                            durationSeconds = round.player1Seconds,
                            won = p1Won,
                            isDraw = draw
                        )
                    )
                    val accPct = if (round.questions.isNotEmpty()) (round.player1Score * 100) / round.questions.size else 0
                    _matchCompletedEvents.tryEmit(p1Won || accPct >= 70)
                }
            }

            else -> Unit
        }
    }

    fun exitArenaFlow() {
        lanEngine.shutdownSession()
        activeRound.value = null
        asyncError.value = null
        arenaMode.value = ArenaMode.IDLE
    }

    override fun onCleared() {
        super.onCleared()
        lanEngine.destroy()
    }

    private fun buildLeaderboard(matches: List<MultiplayerMatchRecord>, selfName: String): List<LeaderboardEntry> {
        if (matches.isEmpty()) return emptyList()
        data class Acc(
            var name: String,
            var played: Int = 0,
            var wins: Int = 0,
            var draws: Int = 0,
            var losses: Int = 0,
            var correctSum: Int = 0,
            var totalQSum: Int = 0,
            var isSelf: Boolean = false
        )

        val map = LinkedHashMap<String, Acc>()
        matches.forEach { m ->
            val pKey = m.playerName.lowercase()
            val pAcc = map.getOrPut(pKey) { Acc(m.playerName, isSelf = m.playerName.equals(selfName, ignoreCase = true)) }
            pAcc.played++
            when {
                m.isDraw -> pAcc.draws++
                m.won -> pAcc.wins++
                else -> pAcc.losses++
            }
            pAcc.correctSum += m.playerScore
            pAcc.totalQSum += m.totalQuestions

            if (m.opponentName.isNotBlank() && m.opponentName != "Solo Room") {
                val oKey = m.opponentName.lowercase()
                val oAcc = map.getOrPut(oKey) { Acc(m.opponentName, isSelf = m.opponentName.equals(selfName, ignoreCase = true)) }
                oAcc.played++
                when {
                    m.isDraw -> oAcc.draws++
                    m.won -> oAcc.losses++
                    else -> oAcc.wins++
                }
                oAcc.correctSum += m.opponentScore
                oAcc.totalQSum += m.totalQuestions
            }
        }

        return map.values.map { acc ->
            val accuracy = if (acc.totalQSum > 0) (acc.correctSum * 100) / acc.totalQSum else 0
            val rating = 1000 + (acc.wins * 35) + (acc.draws * 10) - (acc.losses * 15) + (accuracy * 2)
            LeaderboardEntry(
                name = acc.name,
                matchesPlayed = acc.played,
                wins = acc.wins,
                draws = acc.draws,
                losses = acc.losses,
                avgAccuracy = accuracy,
                rating = maxOf(600, rating),
                isSelf = acc.isSelf
            )
        }.sortedByDescending { it.rating }
    }
}
