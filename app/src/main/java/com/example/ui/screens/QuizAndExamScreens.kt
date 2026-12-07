package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun ActiveQuizScreen(model: QuizViewModel, state: ActiveQuizState?) {
    BackHandler { model.navigateTo(ScreenState.STUDY) }

    if (state == null || state.questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No active quiz session.", color = BentoSubtext)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = { model.navigateTo(ScreenState.STUDY) }) { Text("Back to Study Hub") }
            }
        }
        return
    }

    val isTimerEnabled by model.isTimerEnabled.collectAsStateWithLifecycle()
    val showTimeExceededAlert by model.showTimeExceededAlert.collectAsStateWithLifecycle()
    val studyPrefs by model.studyPrefs.collectAsStateWithLifecycle()

    LaunchedEffect(state.completed, isTimerEnabled) {
        while (!state.completed && isTimerEnabled) {
            delay(1000L)
            model.decrementQuizTime()
            model.incrementElapsedSeconds()
        }
    }

    if (showTimeExceededAlert) {
        AlertDialog(
            onDismissRequest = { model.dismissTimeAlert() },
            title = { Text("Pace Alert") },
            text = { Text("You have exceeded the recommended 36 seconds per question Bar Exam pace.") },
            confirmButton = {
                TextButton(onClick = { model.dismissTimeAlert() }) { Text("Continue") }
            }
        )
    }

    val answeredCount = state.answers.count { it >= 0 }
    val minutes = state.timeLeftSeconds / 60
    val seconds = state.timeLeftSeconds % 60
    val letters = listOf("A", "B", "C", "D")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = { model.navigateTo(ScreenState.STUDY) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BentoText)
                }
                Column {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = BentoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.completed) {
                            "Score: ${state.correctAnswersCount}/${state.questions.size} (${if (state.questions.isNotEmpty()) (state.correctAnswersCount * 100) / state.questions.size else 0}%)"
                        } else {
                            "$answeredCount / ${state.questions.size} answered • Options shuffled A–D"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.completed) CorrectGreen else BentoSubtext
                    )
                }
            }

            if (!state.completed) {
                FilterChip(
                    selected = isTimerEnabled,
                    onClick = { model.toggleTimerEnabled(!isTimerEnabled) },
                    label = {
                        Text(
                            if (isTimerEnabled) String.format("%02d:%02d", minutes, seconds) else "Timer",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                )
            }
        }

        LinearProgressIndicator(
            progress = {
                if (state.questions.isNotEmpty()) answeredCount.toFloat() / state.questions.size else 0f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(100)),
            color = if (state.completed) CorrectGreen else BentoAccent,
            trackColor = BentoSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (state.completed) {
                item {
                    val pct = if (state.questions.isNotEmpty()) (state.correctAnswersCount * 100) / state.questions.size else 0
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.5.dp, if (pct >= 70) CorrectGreen else WarmAmber)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("SESSION RESULT", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${state.correctAnswersCount} / ${state.questions.size} ($pct%)",
                                style = MaterialTheme.typography.displayMedium,
                                color = if (pct >= 70) CorrectGreen else WarmAmber
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (pct >= 70) "Strong Bar recall! Missed questions were added to your Mistake Notebook."
                                else "Review the verbatim corrections below and retry from your Mistake Notebook.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { model.restartQuiz() },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Reshuffle & Retry", color = BentoText)
                                }
                                Button(
                                    onClick = { model.navigateTo(ScreenState.STUDY) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Done")
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(state.questions) { qIdx, question ->
                val selectedAnswer = state.answers.getOrElse(qIdx) { -1 }
                val eliminatedSet = state.eliminatedOptionsByQuestion[qIdx].orEmpty()
                var isBookmarked by remember(question.scenario) { mutableStateOf(false) }
                LaunchedEffect(question.scenario) {
                    isBookmarked = model.isBookmarked(question.scenario)
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "QUESTION ${qIdx + 1} • ${question.weekName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BentoAccent,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!state.completed && eliminatedSet.isEmpty() && studyPrefs.hintTokens > 0) {
                                Surface(
                                    shape = RoundedCornerShape(100),
                                    color = SoftAmber,
                                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100))
                                        .clickable { model.useHintOnQuestion(qIdx) }
                                        .testTag("use_hint_q_$qIdx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lightbulb,
                                            contentDescription = "Use 50/50 hint",
                                            tint = WarmAmber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "50/50 (${studyPrefs.hintTokens})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = WarmAmber
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            IconButton(
                                onClick = { model.toggleBookmark(question) { isBookmarked = it } },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = "Bookmark question",
                                    tint = if (isBookmarked) WarmAmber else BentoSubtext,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(question.scenario, style = MaterialTheme.typography.bodyLarge, color = BentoText)
                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            question.options.forEachIndexed { oIdx, optionText ->
                                val isEliminated = !state.completed && oIdx in eliminatedSet
                                val isPicked = selectedAnswer == oIdx
                                val isRight = oIdx == question.correctIndex
                                val bg = when {
                                    state.completed && isRight -> SoftGreen
                                    state.completed && isPicked && !isRight -> SoftRed
                                    isPicked -> SoftAccent
                                    else -> BentoBg
                                }
                                val borderCol = when {
                                    state.completed && isRight -> CorrectGreen
                                    state.completed && isPicked && !isRight -> IncorrectRed
                                    isPicked -> BentoAccent
                                    else -> BentoBorder
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    border = BorderStroke(if (isPicked || (state.completed && isRight)) 1.5.dp else 1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(if (isEliminated) 0.35f else 1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !state.completed && !isEliminated) {
                                            model.selectQuizOption(qIdx, oIdx)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(
                                                    if (isPicked) MaterialTheme.colorScheme.primary else BentoSurfaceVariant,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = letters.getOrElse(oIdx) { "${oIdx + 1}" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPicked) MaterialTheme.colorScheme.onPrimary else BentoText
                                            )
                                        }
                                        Text(
                                            text = optionText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = if (isEliminated) TextDecoration.LineThrough else TextDecoration.None,
                                            color = if (isEliminated) BentoSubtext else BentoText,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        if (state.completed) {
                            Spacer(modifier = Modifier.height(10.dp))
                            val isCorrect = selectedAnswer == question.correctIndex
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCorrect) SoftGreen else SoftRed,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (isCorrect) "Correct Answer" else "Verbatim Rule Correction",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isCorrect) CorrectGreen else IncorrectRed
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = question.verbatimCorrection.ifBlank {
                                            "Correct Answer: ${question.options.getOrElse(question.correctIndex) { "" }}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BentoText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!state.completed) {
            Button(
                onClick = { model.submitQuiz() },
                enabled = answeredCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .heightIn(min = 50.dp)
                    .testTag("submit_quiz_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Submit Quiz ($answeredCount/${state.questions.size} Answered)", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ExamScreen(model: QuizViewModel) {
    val activeExam by model.activeExam.collectAsStateWithLifecycle()

    if (activeExam == null) {
        // Launch Lobby
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Box(
                            modifier = Modifier
                                .background(SoftAmber, RoundedCornerShape(100))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text("BAR FINALS SIMULATION", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("100-Question Full Bar Exam", style = MaterialTheme.typography.displayMedium, color = BentoText)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "20 randomized questions from each of the 5 Nigerian Law School courses. Every question's answer choices A–D are freshly shuffled, timed at 60 minutes, with instant grading and statutory corrections.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BentoSubtext
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExamMetaChip(Modifier.weight(1f), "100", "Questions")
                            ExamMetaChip(Modifier.weight(1f), "60 min", "Time Limit")
                            ExamMetaChip(Modifier.weight(1f), "A–D", "Shuffled")
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { model.start100QuestionExam() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("start_100q_exam_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Begin Timed Bar Exam", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SUBJECT DISTRIBUTION", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                        listOf(
                            "Civil Litigation" to "20 Questions",
                            "Corporate Law Practice" to "20 Questions",
                            "Property Law Practice" to "20 Questions",
                            "Professional Ethics & Skills" to "20 Questions",
                            "Criminal Litigation" to "20 Questions"
                        ).forEach { (course, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(course, style = MaterialTheme.typography.bodyMedium, color = BentoText)
                                Text(count, style = MaterialTheme.typography.labelMedium, color = BentoSubtext)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val exam = activeExam!!
    LaunchedEffect(exam.isSubmitted) {
        while (!exam.isSubmitted) {
            delay(1000L)
            model.decrementExamTime()
        }
    }

    val answeredCount = exam.userAnswers.count { it >= 0 }
    val mins = exam.timeLeftSeconds / 60
    val secs = exam.timeLeftSeconds % 60
    val letters = listOf("A", "B", "C", "D")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("100-Q Bar Exam", style = MaterialTheme.typography.titleMedium, color = BentoText)
                Text(
                    text = if (exam.isSubmitted) "Graded: ${exam.correctCount}/${exam.questions.size}" else "$answeredCount / ${exam.questions.size} answered",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (exam.isSubmitted) CorrectGreen else BentoSubtext
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!exam.isSubmitted) {
                    Box(
                        modifier = Modifier
                            .background(if (exam.timeLeftSeconds < 300) SoftRed else SoftAccent, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = String.format("%02d:%02d", mins, secs),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (exam.timeLeftSeconds < 300) IncorrectRed else BentoAccent
                        )
                    }
                }
                TextButton(onClick = { model.resetExam() }) {
                    Text(if (exam.isSubmitted) "New Exam" else "Exit", color = IncorrectRed)
                }
            }
        }

        LinearProgressIndicator(
            progress = { if (exam.questions.isNotEmpty()) answeredCount.toFloat() / exam.questions.size else 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(100)),
            color = if (exam.isSubmitted) CorrectGreen else BentoAccent,
            trackColor = BentoSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (exam.isSubmitted) {
                item {
                    val pct = if (exam.questions.isNotEmpty()) (exam.correctCount * 100) / exam.questions.size else 0
                    val grade = when {
                        pct >= 70 -> "First Class Distinction"
                        pct >= 60 -> "Second Class Upper"
                        pct >= 50 -> "Pass"
                        else -> "Needs Intensive Review"
                    }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.5.dp, if (pct >= 50) CorrectGreen else IncorrectRed)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("OFFICIAL EXAM VERDICT", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            Text(
                                text = "${exam.correctCount} / ${exam.questions.size} ($pct%)",
                                style = MaterialTheme.typography.displayMedium,
                                color = if (pct >= 50) CorrectGreen else IncorrectRed
                            )
                            Text(grade, style = MaterialTheme.typography.titleMedium, color = BentoText)
                            Spacer(modifier = Modifier.height(10.dp))
                            // Per-course breakdown
                            val byCourse = exam.questions.zip(exam.userAnswers).groupBy { it.first.courseCategory }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                byCourse.forEach { (course, pairs) ->
                                    val cRight = pairs.count { (q, sel) -> sel == q.correctIndex }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(QuizViewModel.courseDisplayName(course), style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                                        Text("$cRight / ${pairs.size}", style = MaterialTheme.typography.labelMedium, color = BentoText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(exam.questions) { qIdx, question ->
                val userSelected = exam.userAnswers.getOrElse(qIdx) { -1 }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Q${qIdx + 1} • ${QuizViewModel.courseShortName(question.courseCategory).uppercase()} • ${question.weekName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BentoAccent
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(question.scenario, style = MaterialTheme.typography.bodyLarge, color = BentoText)
                        Spacer(modifier = Modifier.height(10.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            question.options.forEachIndexed { oIdx, optionText ->
                                val isPicked = userSelected == oIdx
                                val isRight = oIdx == question.correctIndex
                                val bg = when {
                                    exam.isSubmitted && isRight -> SoftGreen
                                    exam.isSubmitted && isPicked && !isRight -> SoftRed
                                    isPicked -> SoftAccent
                                    else -> BentoBg
                                }
                                val borderCol = when {
                                    exam.isSubmitted && isRight -> CorrectGreen
                                    exam.isSubmitted && isPicked && !isRight -> IncorrectRed
                                    isPicked -> BentoAccent
                                    else -> BentoBorder
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg,
                                    border = BorderStroke(if (isPicked || (exam.isSubmitted && isRight)) 1.5.dp else 1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !exam.isSubmitted) {
                                            model.selectExamOption(qIdx, oIdx)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(if (isPicked) MaterialTheme.colorScheme.primary else BentoSurfaceVariant, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                letters.getOrElse(oIdx) { "${oIdx + 1}" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPicked) MaterialTheme.colorScheme.onPrimary else BentoText
                                            )
                                        }
                                        Text(optionText, style = MaterialTheme.typography.bodyMedium, color = BentoText, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        if (exam.isSubmitted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val isCorrect = userSelected == question.correctIndex
                            Surface(color = if (isCorrect) SoftGreen else SoftRed, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = question.verbatimCorrection.ifBlank {
                                        "Correct Answer: ${question.options.getOrElse(question.correctIndex) { "" }}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!exam.isSubmitted) {
            Button(
                onClick = { model.submitExam() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .heightIn(min = 50.dp)
                    .testTag("submit_exam_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Submit Bar Exam ($answeredCount/${exam.questions.size})", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ExamMetaChip(modifier: Modifier, value: String, label: String) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = BentoBg,
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BentoText)
            Text(label, style = MaterialTheme.typography.bodySmall, color = BentoSubtext, fontSize = 11.sp)
        }
    }
}
