package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(model: QuizViewModel) {
    val currentAccount by model.currentAccount.collectAsStateWithLifecycle()
    val currentCourse by model.currentCourse.collectAsStateWithLifecycle()
    val streak by model.currentStreak.collectAsStateWithLifecycle()
    val prefs by model.studyPrefs.collectAsStateWithLifecycle()
    val answeredToday by model.questionsAnsweredToday.collectAsStateWithLifecycle()
    val activeMistakes by model.activeMistakeCount.collectAsStateWithLifecycle()
    val masteredTopics by model.masteredTopicsCount.collectAsStateWithLifecycle()
    val cachedTip by model.cachedStudyTip.collectAsStateWithLifecycle()

    val firstName = remember(currentAccount?.fullName) {
        currentAccount?.fullName
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Counsel"
    }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val daysLeft = remember(prefs.examTargetDateMs) { model.daysUntilExam() }
    val targetDateLabel = remember(prefs.examTargetDateMs) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(prefs.examTargetDateMs))
    }
    val goalProgress = (answeredToday.toFloat() / prefs.dailyQuestionGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val hasMistakes = activeMistakes > 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("home_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Minimalist Focused Hero Card (Greeting, Streak, Countdown, Goal Ring, Single Next Best Action)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_countdown_goal_card"),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Personal Greeting + Active Streak Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$greeting, $firstName",
                                style = MaterialTheme.typography.titleLarge,
                                color = BentoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Stay focused on your next Bar Exam milestone",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(100),
                            color = SoftAmber,
                            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "Study streak",
                                    tint = WarmAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${streak}d",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmAmber
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Exam Countdown + Daily Goal Ring
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Event,
                                    contentDescription = "Exam countdown",
                                    tint = WarmAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "BAR EXAM COUNTDOWN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmAmber
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$daysLeft",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = BentoText
                                )
                                Text(
                                    text = if (daysLeft == 1) "day left" else "days left",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BentoSubtext,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Text(
                                text = "Target: $targetDateLabel • $masteredTopics/${model.topics.size} topics mastered",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Circular Daily Goal Ring
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(100))
                                .clickable { model.openSettingsSheet() }
                                .testTag("daily_goal_ring"),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { 1f },
                                modifier = Modifier.fillMaxSize(),
                                color = BentoSurfaceVariant,
                                strokeWidth = 7.dp,
                                strokeCap = StrokeCap.Round
                            )
                            CircularProgressIndicator(
                                progress = { goalProgress },
                                modifier = Modifier.fillMaxSize(),
                                color = if (goalProgress >= 1f) CorrectGreen else BentoAccent,
                                strokeWidth = 7.dp,
                                strokeCap = StrokeCap.Round
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$answeredToday/${prefs.dailyQuestionGoal}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoText
                                )
                                Text(
                                    text = "TODAY",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoSubtext
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(16.dp))

                    // Single Primary Next Best Action CTA
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column {
                            Text(
                                text = "NEXT BEST ACTION",
                                style = MaterialTheme.typography.labelSmall,
                                color = BentoAccent
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (hasMistakes) {
                                    "Redeem $activeMistakes unresolved mistake${if (activeMistakes == 1) "" else "s"} from your Mistake Notebook"
                                } else {
                                    "Complete your ${QuizViewModel.courseShortName(currentCourse)} Spaced Repetition review"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = BentoText
                            )
                        }
                        Button(
                            onClick = {
                                if (hasMistakes) model.startMistakeDrill("all")
                                else model.startSrsDueQuiz()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("next_best_action_btn")
                        ) {
                            Text(
                                text = if (hasMistakes) "Drill Missed Rules Now" else "Start Spaced Repetition",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Optional offline-cached Bar Study Tip (only shown if Apps Script returned one)
                    cachedTip?.let { tip ->
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BentoBg,
                            border = BorderStroke(1.dp, BentoBorder.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TipsAndUpdates,
                                    contentDescription = "Study tip",
                                    tint = WarmAmber,
                                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tip.title, style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                                    Text(tip.body, style = MaterialTheme.typography.bodySmall, color = BentoText)
                                }
                                IconButton(
                                    onClick = { model.dismissCachedStudyTip() },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss tip", tint = BentoSubtext, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Compact Daily Quick Recall Action Card (4 freshly shuffled questions)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { model.startDailyQuickRecall() }
                    .testTag("daily_quick_recall_btn"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(SoftAccent, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Daily Quick Recall",
                            tint = BentoAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Quick Recall",
                            style = MaterialTheme.typography.titleMedium,
                            color = BentoText
                        )
                        Text(
                            text = "4 shuffled Bar questions across all 5 courses • 2 min",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoSubtext
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SoftAccent
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Start",
                                style = MaterialTheme.typography.labelLarge,
                                color = BentoAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CourseSelectorStrip(
    selectedCourse: String,
    onSelect: (String) -> Unit,
    includeAll: Boolean = false
) {
    val items = buildList {
        if (includeAll) add("all" to "All 5 Courses")
        add("corporate" to "Corporate")
        add("civil" to "Civil Lit.")
        add("property" to "Property")
        add("ethics" to "Ethics")
        add("criminal" to "Criminal")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (key, label) ->
            val selected = selectedCourse.equals(key, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(100),
                color = if (selected) MaterialTheme.colorScheme.primary else BentoSurface,
                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else BentoBorder),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(100))
                    .clickable { onSelect(key) }
                    .testTag("course_chip_$key")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else BentoText
                    )
                }
            }
        }
    }
}
