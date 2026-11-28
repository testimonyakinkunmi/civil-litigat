package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.QuizViewModel
import com.example.notifications.PassiveRecallScheduler
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    model: QuizViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val notifications by model.allNotifications.collectAsStateWithLifecycle()
    val feedback by model.notificationFeedback.collectAsStateWithLifecycle()
    val prefs by model.studyPrefs.collectAsStateWithLifecycle()

    var hasSystemPermission by remember {
        mutableStateOf(PassiveRecallScheduler.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSystemPermission = granted || PassiveRecallScheduler.hasNotificationPermission(context)
        if (granted) {
            PassiveRecallScheduler.scheduleOrCancelReminders(context, prefs)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BentoBg,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
                .testTag("notification_center_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Notification Center", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text(
                        text = if (prefs.notificationsEnabled) "${prefs.notificationsPerDay}x daily • ${QuizViewModel.courseDisplayName(prefs.notificationCourseFilter)}"
                        else "Background reminders paused",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext
                    )
                }
                Row {
                    IconButton(onClick = {
                        onDismiss()
                        model.openSettingsSheet()
                    }) {
                        Icon(Icons.Default.Tune, contentDescription = "Notification settings", tint = BentoAccent)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = BentoText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Android 13+ System Permission Prompt Banner
            if (!hasSystemPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftAmber),
                    border = BorderStroke(1.dp, WarmAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("System Push Alerts Blocked", style = MaterialTheme.typography.labelLarge, color = BentoText)
                            Text(
                                "Allow Android notification permission so scheduled rule cards appear in your status bar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = PureWhite),
                            modifier = Modifier.testTag("enable_notif_permission_btn")
                        ) {
                            Text("Allow")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Primary Action Strip: Send Recall Card Now + Mark All Read + Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (!hasSystemPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        model.sendRecallNotificationNow()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("send_recall_now_btn"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Recall Card Now")
                }
                if (notifications.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { model.markAllNotificationsAsRead() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text("Read All", color = BentoText)
                    }
                }
            }

            feedback?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftGreen,
                    border = BorderStroke(1.dp, CorrectGreen),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = BentoText, modifier = Modifier.weight(1f))
                        IconButton(onClick = { model.clearNotificationFeedback() }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BentoText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = BentoAccent, modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No recall notifications yet", style = MaterialTheme.typography.titleMedium, color = BentoText)
                        Text(
                            "Tap 'Send Recall Card Now' above to test instantly, or configure your automatic daily schedule in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoSubtext,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("RECENT RULE CARDS (NEWEST FIRST)", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                    TextButton(onClick = { model.clearNotifications() }) {
                        Text("Clear History", color = IncorrectRed, fontSize = 12.sp)
                    }
                }

                // FIXED: DAO already returns ORDER BY timestamp DESC (newest first) — do NOT reverse!
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        val timeStr = remember(notif.timestamp) {
                            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(notif.timestamp))
                        }
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = if (notif.isRead) BentoSurface else SoftAccent),
                            border = BorderStroke(1.dp, if (notif.isRead) BentoBorder else BentoAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { model.markNotificationAsRead(notif.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!notif.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(BentoAccent, CircleShape)
                                            )
                                        }
                                        Text(
                                            text = notif.topicName.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BentoAccent
                                        )
                                    }
                                    Text(timeStr, style = MaterialTheme.typography.bodySmall, color = BentoSubtext, fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(notif.ruleFact, style = MaterialTheme.typography.bodyMedium, color = BentoText)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    TextButton(
                                        onClick = {
                                            model.markNotificationAsRead(notif.id)
                                            onDismiss()
                                            model.startSingleScenarioQuiz(notif.scenario)
                                        }
                                    ) {
                                        Text("Test This Rule", style = MaterialTheme.typography.labelMedium, color = BentoAccent)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    model: QuizViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val prefs by model.studyPrefs.collectAsStateWithLifecycle()
    var nameDraft by remember(prefs.advocateName) { mutableStateOf(prefs.advocateName) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val formattedExamDate = remember(prefs.examTargetDateMs) {
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()).format(Date(prefs.examTargetDateMs))
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Study Data?") },
            text = { Text("This clears quiz attempts, analytics, streaks, and your Mistake Notebook. Bookmarks and Arena history remain safe.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        model.resetDatabase()
                        showResetConfirm = false
                    }
                ) {
                    Text("Reset", color = IncorrectRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BentoBg,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
                .testTag("settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Study & App Settings", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close settings", tint = BentoText)
                    }
                }
            }

            // Advocate Name (for Multiplayer & Leaderboard)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ADVOCATE DISPLAY NAME", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it },
                                label = { Text("Used in Wi-Fi & WhatsApp Arena") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { model.updatePreferences { it.copy(advocateName = nameDraft.trim().ifBlank { "Counsel" }) } },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // Bar Exam Target Date & Daily Question Goal
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("BAR EXAM COUNTDOWN & DAILY GOAL", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Target Exam Date", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                                Text(formattedExamDate, style = MaterialTheme.typography.titleMedium, color = BentoText)
                            }
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { timeInMillis = prefs.examTargetDateMs }
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            val chosen = Calendar.getInstance().apply {
                                                set(y, m, d, 9, 0, 0)
                                            }
                                            model.updatePreferences { it.copy(examTargetDateMs = chosen.timeInMillis) }
                                        },
                                        cal.get(Calendar.YEAR),
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    ).apply {
                                        datePicker.minDate = System.currentTimeMillis()
                                    }.show()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Pick Date", color = BentoText)
                            }
                        }

                        HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))

                        Text("Daily Question Quota: ${prefs.dailyQuestionGoal} questions", style = MaterialTheme.typography.bodyMedium, color = BentoText)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 25, 40, 60, 100).forEach { goal ->
                                FilterChip(
                                    selected = prefs.dailyQuestionGoal == goal,
                                    onClick = { model.updatePreferences { it.copy(dailyQuestionGoal = goal) } },
                                    label = { Text("$goal") }
                                )
                            }
                        }
                    }
                }
            }

            // Background Recall Notification Schedule
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("BACKGROUND RECALL NOTIFICATIONS", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Scheduled Reminders", style = MaterialTheme.typography.titleMedium, color = BentoText)
                                Text("Works offline in background with zero cost", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            }
                            Switch(
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    model.updatePreferences { it.copy(notificationsEnabled = enabled) }
                                }
                            )
                        }

                        Text("Daily Frequency", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 4, 6).forEach { freq ->
                                FilterChip(
                                    selected = prefs.notificationsPerDay == freq,
                                    onClick = { model.updatePreferences { it.copy(notificationsPerDay = freq) } },
                                    label = { Text("${freq}x / day") }
                                )
                            }
                        }

                        Text("Topic / Course Filter", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                        CourseSelectorStrip(
                            selectedCourse = prefs.notificationCourseFilter,
                            onSelect = { course ->
                                model.updatePreferences { it.copy(notificationCourseFilter = course) }
                            },
                            includeAll = true
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Prioritize Weak Spots & Mistakes", style = MaterialTheme.typography.bodyMedium, color = BentoText)
                                Text("Focus alerts on missed rules first", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            }
                            Switch(
                                checked = prefs.weakSpotsOnly,
                                onCheckedChange = { weak ->
                                    model.updatePreferences { it.copy(weakSpotsOnly = weak) }
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quiet Hours (10 PM – 7 AM)", style = MaterialTheme.typography.bodyMedium, color = BentoText)
                                Text("Silences overnight background alerts", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            }
                            Switch(
                                checked = prefs.quietStartHour != prefs.quietEndHour,
                                onCheckedChange = { enabled ->
                                    model.updatePreferences {
                                        if (enabled) it.copy(quietStartHour = 22, quietEndHour = 7)
                                        else it.copy(quietStartHour = 0, quietEndHour = 0)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Appearance & Reset
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Light Bento Mode", style = MaterialTheme.typography.titleMedium, color = BentoText)
                                Text("High-contrast daylight reading theme", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            }
                            Switch(
                                checked = prefs.isLightTheme,
                                onCheckedChange = { light ->
                                    model.updatePreferences { it.copy(isLightTheme = light) }
                                }
                            )
                        }
                        HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, IncorrectRed)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = IncorrectRed, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Study Attempts & Mistakes", color = IncorrectRed)
                        }
                    }
                }
            }
        }
    }
}
