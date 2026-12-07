package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.OfflineSafeBannerAd
import com.example.ui.components.RewardedHintTokenCard
import com.example.ui.theme.*

@Composable
fun StudyHubScreen(model: QuizViewModel) {
    val currentCourse by model.currentCourse.collectAsStateWithLifecycle()
    val isShuffleEnabled by model.isShuffleEnabled.collectAsStateWithLifecycle()
    val allAttempts by model.allAttempts.collectAsStateWithLifecycle()
    val activeMistakes by model.activeMistakeCount.collectAsStateWithLifecycle()
    val bookmarks by model.allBookmarks.collectAsStateWithLifecycle()
    val isOnline by model.isOnline.collectAsStateWithLifecycle()
    val studyPrefs by model.studyPrefs.collectAsStateWithLifecycle()

    val courseTopics = remember(model.topics, currentCourse) {
        model.topics.filter { it.category.equals(currentCourse, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            CourseSelectorStrip(
                selectedCourse = currentCourse,
                onSelect = { model.switchCourse(it) }
            )
        }

        // Quick Tools Strip: Mistakes, Flashcards, Bookmarks
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyToolChip(
                    modifier = Modifier.weight(1f).testTag("study_mistakes_chip"),
                    icon = Icons.Default.ErrorOutline,
                    tint = IncorrectRed,
                    title = "Mistakes",
                    countLabel = "$activeMistakes open",
                    onClick = { model.navigateTo(ScreenState.MISTAKES) }
                )
                StudyToolChip(
                    modifier = Modifier.weight(1f).testTag("study_flashcards_chip"),
                    icon = Icons.Default.Style,
                    tint = InfoCyan,
                    title = "Flashcards",
                    countLabel = "Rule deck",
                    onClick = { model.startFlashcards("course", currentCourse) }
                )
                StudyToolChip(
                    modifier = Modifier.weight(1f).testTag("study_bookmarks_chip"),
                    icon = Icons.Default.Bookmark,
                    tint = WarmAmber,
                    title = "Saved",
                    countLabel = "${bookmarks.size} items",
                    onClick = { model.navigateTo(ScreenState.BOOKMARKS) }
                )
            }
        }

        // Smart Drills Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SMART REVISION MODES", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            Text(
                                "All answer options A–D are automatically randomized every run.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Shuffle Qs", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(
                                checked = isShuffleEnabled,
                                onCheckedChange = { model.toggleShuffleEnabled(it) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { model.startSrsDueQuiz() },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("start_srs_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("SRS Due (15)", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { model.startWeakestPracticeQuiz() },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("start_weakest_btn"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BentoBorder)
                        ) {
                            Text("Weakest 20", style = MaterialTheme.typography.labelLarge, color = BentoText, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { model.startRandomQuiz() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("start_random_btn"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = null, tint = BentoAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Random Cross-Week Drill (15 Qs)", color = BentoText)
                    }
                }
            }
        }

        // Optional Online-Only Rewarded Ad Card (+2 Offline Hint Tokens)
        item {
            RewardedHintTokenCard(
                isOnline = isOnline,
                currentTokens = studyPrefs.hintTokens,
                contextTag = "study",
                onRewardEarned = { earned -> model.grantHintTokens(earned) }
            )
        }

        item {
            Text(
                text = "${QuizViewModel.courseDisplayName(currentCourse).uppercase()} • ${courseTopics.size} MODULES",
                style = MaterialTheme.typography.labelSmall,
                color = BentoSubtext,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(courseTopics, key = { "${it.category}_${it.topicName}" }) { topic ->
            val topicAttempts = allAttempts.filter { it.weekName.equals(topic.topicName, ignoreCase = true) }
            val uniqueTested = topicAttempts.map { it.scenario }.toSet().size
            val accuracy = if (topicAttempts.isNotEmpty()) {
                (topicAttempts.count { it.isCorrect } * 100) / topicAttempts.size
            } else null

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { model.startTopicQuiz(topic.topicName, topic.category) }
                    .testTag("topic_card_${topic.topicName}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = topic.topicName,
                                style = MaterialTheme.typography.titleMedium,
                                color = BentoText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${topic.quizzes.size} scenarios • $uniqueTested covered",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(
                                    color = when {
                                        accuracy == null -> BentoSurfaceVariant
                                        accuracy >= 75 -> SoftGreen
                                        accuracy >= 50 -> SoftAmber
                                        else -> SoftRed
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = accuracy?.let { "$it%" } ?: "New",
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    accuracy == null -> BentoSubtext
                                    accuracy >= 75 -> CorrectGreen
                                    accuracy >= 50 -> WarmAmber
                                    else -> IncorrectRed
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val cov = if (topic.quizzes.isNotEmpty()) (uniqueTested.toFloat() / topic.quizzes.size).coerceIn(0f, 1f) else 0f
                    LinearProgressIndicator(
                        progress = { cov },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(100)),
                        color = BentoAccent,
                        trackColor = BentoSurfaceVariant
                    )
                }
            }
        }
        }
        OfflineSafeBannerAd(isOnline = isOnline)
    }
}

@Composable
private fun StudyToolChip(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    title: String,
    countLabel: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, color = BentoText, maxLines = 1)
            Text(countLabel, style = MaterialTheme.typography.bodySmall, color = BentoSubtext, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
fun MistakeNotebookScreen(model: QuizViewModel) {
    BackHandler { model.navigateTo(ScreenState.STUDY) }

    val mistakes by model.allMistakes.collectAsStateWithLifecycle()
    var courseFilter by remember { mutableStateOf("all") }
    var showMastered by remember { mutableStateOf(false) }

    val filtered = remember(mistakes, courseFilter, showMastered) {
        mistakes.filter { m ->
            m.isMastered == showMastered &&
                (courseFilter == "all" || m.courseCategory.equals(courseFilter, ignoreCase = true))
        }
    }
    val openCount = remember(mistakes, courseFilter) {
        mistakes.count { !it.isMastered && (courseFilter == "all" || it.courseCategory.equals(courseFilter, ignoreCase = true)) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { model.navigateTo(ScreenState.STUDY) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BentoText)
                }
                Column {
                    Text("Mistake Notebook", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text("Every missed legal rule with one-tap retry", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                }
            }
            if (openCount > 0) {
                Button(
                    onClick = { model.startMistakeDrill(courseFilter) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("drill_all_mistakes_btn")
                ) {
                    Text("Drill ($openCount)")
                }
            }
        }

        CourseSelectorStrip(
            selectedCourse = courseFilter,
            onSelect = { courseFilter = it },
            includeAll = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !showMastered,
                onClick = { showMastered = false },
                label = { Text("Needs Review ($openCount)") }
            )
            FilterChip(
                selected = showMastered,
                onClick = { showMastered = true },
                label = { Text("Mastered (${mistakes.count { it.isMastered }})") }
            )
            if (openCount > 0) {
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { model.startFlashcards("mistakes") }) {
                    Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Flashcards")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(
                        imageVector = if (showMastered) Icons.Default.EmojiEvents else Icons.Default.Verified,
                        contentDescription = null,
                        tint = CorrectGreen,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (showMastered) "No mastered redemptions yet" else "Your Mistake Notebook is clean!",
                        style = MaterialTheme.typography.titleMedium,
                        color = BentoText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Any wrong answer during Quizzes, Bar Exams, Flashcards, or Arena battles is captured here automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filtered, key = { it.scenario }) { mistake ->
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
                                Box(
                                    modifier = Modifier
                                        .background(SoftAccent, RoundedCornerShape(100))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${QuizViewModel.courseShortName(mistake.courseCategory).uppercase()} • ${mistake.weekName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BentoAccent
                                    )
                                }
                                Text(
                                    text = "Missed ${mistake.missCount}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IncorrectRed
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(mistake.scenario, style = MaterialTheme.typography.bodyLarge, color = BentoText)
                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftRed,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Your pick: ${mistake.lastWrongOptionText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftGreen,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Correct: ${mistake.correctOptionText}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CorrectGreen
                                    )
                                    if (mistake.verbatimCorrection.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = mistake.verbatimCorrection,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BentoText
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { model.startSingleScenarioQuiz(mistake.scenario) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, BentoBorder)
                                ) {
                                    Text("Retry Q", color = BentoText)
                                }
                                Button(
                                    onClick = { model.setMistakeMastered(mistake.scenario, !mistake.isMastered) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (mistake.isMastered) BentoSurfaceVariant else CorrectGreen,
                                        contentColor = if (mistake.isMastered) BentoText else PureWhite
                                    )
                                ) {
                                    Text(if (mistake.isMastered) "Re-open" else "Mark Mastered")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RuleFlashcardsScreen(model: QuizViewModel) {
    BackHandler { model.navigateTo(ScreenState.STUDY) }

    val session by model.flashcardSession.collectAsStateWithLifecycle()
    val currentCourse by model.currentCourse.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { model.navigateTo(ScreenState.STUDY) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BentoText)
                }
                Column {
                    Text(session?.deckTitle ?: "Rule Flashcards", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text("Tap card to reveal binding rule & statutory authority", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                }
            }
        }

        // Deck quick switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { model.startFlashcards("course", currentCourse) },
                label = { Text(QuizViewModel.courseShortName(currentCourse)) }
            )
            AssistChip(
                onClick = { model.startFlashcards("course", "all") },
                label = { Text("Mixed Bar") }
            )
            AssistChip(
                onClick = { model.startFlashcards("mistakes") },
                label = { Text("Mistakes") }
            )
            AssistChip(
                onClick = { model.startFlashcards("bookmarks") },
                label = { Text("Saved") }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        val active = session
        if (active == null || active.cards.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Select a deck above to start memorizing rules.", color = BentoSubtext)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { model.startFlashcards("course", currentCourse) }) {
                        Text("Load ${QuizViewModel.courseShortName(currentCourse)} Deck")
                    }
                }
            }
            return
        }

        if (active.completed) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = CorrectGreen, modifier = Modifier.size(52.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Flashcard Deck Complete!", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${active.masteredCount} Mastered • ${active.reviewAgainCount} Flagged for Mistake Notebook",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BentoSubtext,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { model.startFlashcards("course", currentCourse) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Load Fresh 25 Cards")
                    }
                }
            }
            return
        }

        val card = active.cards[active.currentIndex]
        val progress = (active.currentIndex + 1).toFloat() / active.cards.size
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(100)),
            color = BentoAccent,
            trackColor = BentoSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Card ${active.currentIndex + 1} of ${active.cards.size}", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
            Text("Mastered: ${active.masteredCount}", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
        }

        Spacer(modifier = Modifier.height(14.dp))

        val rotation by animateFloatAsState(
            targetValue = if (active.isFlipped) 180f else 0f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 320f),
            label = "flashcardFlip"
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .clip(RoundedCornerShape(26.dp))
                .clickable { model.flipFlashcard() }
                .testTag("flashcard_surface"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = if (rotation <= 90f) BentoSurface else BentoSurfaceVariant),
            border = BorderStroke(1.5.dp, if (rotation <= 90f) BentoBorder else BentoAccent)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp)
                    .graphicsLayer {
                        rotationY = if (rotation > 90f) 180f else 0f
                    }
            ) {
                if (rotation <= 90f) {
                    // FRONT: Legal Scenario
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .background(SoftAccent, RoundedCornerShape(100))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "SCENARIO • ${QuizViewModel.courseShortName(card.courseCategory).uppercase()} • ${card.weekName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BentoAccent
                            )
                        }

                        Text(
                            text = card.scenario,
                            style = MaterialTheme.typography.titleLarge,
                            color = BentoText,
                            lineHeight = 28.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.TouchApp, contentDescription = null, tint = BentoSubtext, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tap card to reveal binding rule", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                        }
                    }
                } else {
                    // BACK: Binding Answer & Verbatim Authority
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .background(SoftGreen, RoundedCornerShape(100))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text("BINDING RULE & AUTHORITY", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = card.options.getOrElse(card.correctIndex) { "" },
                                style = MaterialTheme.typography.headlineSmall,
                                color = BentoText
                            )
                            if (card.verbatimCorrection.isNotBlank()) {
                                HorizontalDivider(color = BentoBorder)
                                Text(
                                    text = card.verbatimCorrection,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = BentoText
                                )
                            }
                        }

                        Text(
                            text = "Rate your recall honestly below to train your spaced repetition schedule.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoSubtext,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { model.rateFlashcard(mastered = false) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("flashcard_review_again_btn"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, IncorrectRed)
            ) {
                Icon(Icons.Default.Replay, contentDescription = null, tint = IncorrectRed, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Review Again", color = IncorrectRed, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { model.rateFlashcard(mastered = true) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("flashcard_mastered_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = PureWhite)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Got It", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BookmarksScreen(model: QuizViewModel, bookmarks: List<BookmarkedQuestion>) {
    BackHandler { model.navigateTo(ScreenState.STUDY) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { model.navigateTo(ScreenState.STUDY) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = BentoText)
                }
                Column {
                    Text("Saved Rules & Bookmarks", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text("${bookmarks.size} high-yield scenarios saved", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                }
            }
            if (bookmarks.isNotEmpty()) {
                TextButton(onClick = { model.startFlashcards("bookmarks") }) {
                    Text("Flashcards")
                }
            }
        }

        if (bookmarks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Default.BookmarkBorder, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("No saved bookmarks yet", style = MaterialTheme.typography.titleMedium, color = BentoText)
                    Text(
                        "Tap the bookmark icon during any quiz to save tricky statutes and exceptions here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(bookmarks, key = { it.scenario }) { bm ->
                    val options = remember(bm.optionsJson) { bm.optionsJson.split("|||") }
                    val correctText = options.getOrElse(bm.correctIndex) { "" }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(bm.weekName.uppercase(), style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                                IconButton(
                                    onClick = {
                                        model.toggleBookmark(
                                            VerbatimQuiz(
                                                scenario = bm.scenario,
                                                options = options,
                                                correctIndex = bm.correctIndex,
                                                verbatimCorrection = bm.verbatimCorrection,
                                                weekName = bm.weekName
                                            )
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.BookmarkRemove, contentDescription = "Remove bookmark", tint = IncorrectRed)
                                }
                            }
                            Text(bm.scenario, style = MaterialTheme.typography.bodyLarge, color = BentoText)
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(color = SoftGreen, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("Correct: $correctText", style = MaterialTheme.typography.labelMedium, color = CorrectGreen)
                                    if (bm.verbatimCorrection.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(bm.verbatimCorrection, style = MaterialTheme.typography.bodySmall, color = BentoText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
