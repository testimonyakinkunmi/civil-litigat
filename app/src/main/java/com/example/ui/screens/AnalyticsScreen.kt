package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun AnalyticsScreen(model: QuizViewModel) {
    BackHandler { model.navigateTo(ScreenState.PROFILE) }

    val snapshot by model.analyticsSnapshot.collectAsStateWithLifecycle()
    val filter by model.analyticsCourseFilter.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("analytics_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { model.navigateTo(ScreenState.PROFILE) },
                    modifier = Modifier.testTag("analytics_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Profile",
                        tint = BentoText
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Performance Data", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text(
                        text = "Accurate mastery, real 24h forgetting curve, and subject readiness",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext
                    )
                }
            }
        }

        // Subject Filter Strip (defaults to All 5 Courses!)
        item {
            CourseSelectorStrip(
                selectedCourse = filter,
                onSelect = { model.setAnalyticsCourseFilter(it) },
                includeAll = true
            )
        }

        if (snapshot.totalAttempts == 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = BentoAccent,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No attempts recorded for ${QuizViewModel.courseDisplayName(filter)} yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = BentoText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Complete a Quick Recall, Topic Quiz, Bar Exam, or Arena duel to populate live mastery, response latency, and retention insights.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoSubtext,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (filter != "all") model.switchCourse(filter)
                                model.startSrsDueQuiz()
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Start First Drill")
                        }
                    }
                }
            }
        } else {
            // Fatigue Warning if active
            snapshot.fatigueAlert?.let { alert ->
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftAmber),
                        border = BorderStroke(1.dp, WarmAmber)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = "Fatigue alert", tint = WarmAmber)
                            Text(alert, style = MaterialTheme.typography.bodySmall, color = BentoText)
                        }
                    }
                }
            }

            // Hero Readiness & Accuracy Card
            item {
                val passProb = snapshot.examPassProbability?.toInt() ?: 0
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("BAR EXAM PASS READINESS", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "$passProb%",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = if (passProb >= 70) CorrectGreen else if (passProb >= 50) WarmAmber else IncorrectRed
                                )
                                Text(
                                    text = "${snapshot.correctAttempts} / ${snapshot.totalAttempts} correct (${snapshot.overallAccuracy.toInt()}% accuracy)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoSubtext
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("BANK COVERAGE", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                                Text(
                                    text = "${snapshot.uniqueTestedCount} / ${snapshot.totalBankQuestions}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BentoText
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f%% explored", snapshot.coveragePercent),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoAccent
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { (passProb / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(100)),
                            color = if (passProb >= 70) CorrectGreen else if (passProb >= 50) WarmAmber else IncorrectRed,
                            trackColor = BentoSurfaceVariant
                        )
                    }
                }
            }

            // 2x2 Advanced Psychometric Grid (Honest, no fake baselines!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            modifier = Modifier.weight(1f),
                            label = "Tested Mastery (IRT)",
                            value = snapshot.testedMasteryPercent?.let { "${it.toInt()}%" } ?: "—",
                            caption = "Difficulty-weighted on attempted scenarios only",
                            valueColor = BentoText
                        )
                        MetricCard(
                            modifier = Modifier.weight(1f),
                            label = "24h Retention Curve",
                            value = snapshot.ebbinghausRetentionPercent?.let { "${it.toInt()}%" } ?: "—",
                            caption = "Real-day Ebbinghaus memory decay",
                            valueColor = if ((snapshot.ebbinghausRetentionPercent ?: 0f) >= 70f) CorrectGreen else WarmAmber
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            modifier = Modifier.weight(1f),
                            label = "Avg Response Time",
                            value = snapshot.avgResponseSeconds?.let { String.format(Locale.US, "%.1fs", it) } ?: "—",
                            caption = "Bar pace target: under 36s per question",
                            valueColor = BentoText
                        )
                        MetricCard(
                            modifier = Modifier.weight(1f),
                            label = "Cognitive Velocity",
                            value = snapshot.cognitiveVelocityScore?.let { "${it.toInt()} pts" } ?: "—",
                            caption = "Speed + accuracy efficiency score",
                            valueColor = BentoAccent
                        )
                    }
                }
            }

            // Rolling Accuracy Trend Canvas Chart
            if (snapshot.recentAccuracyPoints.size >= 2) {
                item {
                    AccuracyTrendCard(points = snapshot.recentAccuracyPoints)
                }
            }

            // Procedural vs Statutory Legal Domain Breakdown
            if (snapshot.proceduralAccuracy != null || snapshot.statutoryAccuracy != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LEGAL REASONING DOMAIN SPLIT", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            DomainProgressBar(
                                title = "Procedural & Court Practice",
                                percent = snapshot.proceduralAccuracy,
                                barColor = InfoCyan
                            )
                            DomainProgressBar(
                                title = "Substantive & Statutory Rules",
                                percent = snapshot.statutoryAccuracy,
                                barColor = BentoAccent
                            )
                        }
                    }
                }
            }

            // 5-Course Comparison Bars
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ALL 5 BAR SUBJECTS COMPARISON", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                        snapshot.courseBreakdowns.forEach { c ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(c.displayName, style = MaterialTheme.typography.bodyMedium, color = BentoText)
                                    Text(
                                        text = if (c.totalAnswered > 0) "${c.accuracyPercent.toInt()}% (${c.correctCount}/${c.totalAnswered})" else "Not tested",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (c.totalAnswered == 0) BentoSubtext else if (c.accuracyPercent >= 70f) CorrectGreen else WarmAmber
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { if (c.totalAnswered > 0) (c.accuracyPercent / 100f).coerceIn(0f, 1f) else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(100)),
                                    color = if (c.accuracyPercent >= 70f) CorrectGreen else if (c.accuracyPercent >= 50f) WarmAmber else IncorrectRed,
                                    trackColor = BentoSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Priority Weakest Weeks (One-Tap Drill!)
            if (snapshot.weakestWeeks.isNotEmpty()) {
                item {
                    Text("PRIORITY WEAK MODULES (<70%)", style = MaterialTheme.typography.labelSmall, color = IncorrectRed)
                }
                items(snapshot.weakestWeeks.take(8)) { week ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = week.weekName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BentoText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${QuizViewModel.courseShortName(week.courseCategory)} • ${week.correctCount}/${week.totalAnswered} (${week.accuracyPercent.toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = IncorrectRed
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { model.startTopicQuiz(week.weekName, week.courseCategory) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BentoAccent)
                            ) {
                                Text("Drill", color = BentoAccent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    modifier: Modifier,
    label: String,
    value: String,
    caption: String,
    valueColor: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = valueColor)
            Spacer(modifier = Modifier.height(4.dp))
            Text(caption, style = MaterialTheme.typography.bodySmall, color = BentoSubtext, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun AccuracyTrendCard(points: List<Float>) {
    val lineColor = BentoAccent
    val gridColor = BentoBorder
    val dotFill = CorrectGreen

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
                Text("RECENT ACCURACY TREND", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                Text("Latest: ${points.last().toInt()}%", style = MaterialTheme.typography.labelMedium, color = CorrectGreen)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val padX = 16f
                val padY = 14f
                val chartW = (size.width - padX * 2).coerceAtLeast(1f)
                val chartH = (size.height - padY * 2).coerceAtLeast(1f)

                // Horizontal 0%, 50%, 100% guidelines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = padY + chartH * (1f - frac)
                    drawLine(
                        color = gridColor.copy(alpha = 0.5f),
                        start = Offset(padX, y),
                        end = Offset(size.width - padX, y),
                        strokeWidth = 2f
                    )
                }

                val stepX = if (points.size > 1) chartW / (points.size - 1) else 0f
                val path = Path()
                points.forEachIndexed { idx, pct ->
                    val x = padX + idx * stepX
                    val y = padY + chartH * (1f - (pct / 100f).coerceIn(0f, 1f))
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                )
                points.forEachIndexed { idx, pct ->
                    val x = padX + idx * stepX
                    val y = padY + chartH * (1f - (pct / 100f).coerceIn(0f, 1f))
                    drawCircle(color = dotFill, radius = 8f, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
private fun DomainProgressBar(title: String, percent: Int?, barColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = BentoText)
            Text(percent?.let { "$it%" } ?: "No data", style = MaterialTheme.typography.labelMedium, color = BentoText)
        }
        LinearProgressIndicator(
            progress = { ((percent ?: 0) / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(100)),
            color = barColor,
            trackColor = BentoSurfaceVariant
        )
    }
}
