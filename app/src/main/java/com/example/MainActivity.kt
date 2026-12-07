package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.QuizViewModel
import com.example.data.ScreenState
import com.example.multiplayer.MultiplayerViewModel
import com.example.notifications.PassiveRecallScheduler
import com.example.services.ReviewAndTelemetryManager
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val openNotificationsSignal = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkNotificationIntent(intent)

        if (savedInstanceState == null) {
            ReviewAndTelemetryManager(applicationContext).incrementLaunchCount()
        }

        setContent {
            val quizModel: QuizViewModel = viewModel()
            val mpModel: MultiplayerViewModel = viewModel()
            val isLightTheme by quizModel.isLightTheme.collectAsStateWithLifecycle()
            val openNotifs by openNotificationsSignal.collectAsStateWithLifecycle()
            val isAuthInitialized by quizModel.isAuthInitialized.collectAsStateWithLifecycle()
            val currentAccount by quizModel.currentAccount.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        quizModel.onAppForegrounded()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(mpModel, quizModel) {
                mpModel.matchCompletedEvents.collect { isPositive ->
                    quizModel.recordCompletedStudyAction(isPositiveMilestone = isPositive)
                }
            }

            LaunchedEffect(quizModel) {
                quizModel.reviewPromptEvents.collect { isPositive ->
                    quizModel.reviewManager.maybeRequestInAppReview(
                        activity = this@MainActivity,
                        isOnline = quizModel.isOnline.value,
                        isPositiveMilestone = isPositive
                    )
                }
            }

            LaunchedEffect(openNotifs, currentAccount) {
                if (openNotifs && currentAccount != null) {
                    quizModel.openNotificationCenter()
                    openNotificationsSignal.value = false
                }
            }

            MyApplicationTheme(darkTheme = !isLightTheme) {
                if (!isAuthInitialized) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(BentoBg),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = BentoAccent)
                    }
                } else if (currentAccount == null) {
                    var preAuthLegalPage by remember { mutableStateOf<String?>(null) }
                    when (preAuthLegalPage) {
                        "terms" -> TermsAndConditionsScreen(onBack = { preAuthLegalPage = null })
                        "privacy" -> PrivacyPolicyScreen(onBack = { preAuthLegalPage = null })
                        else -> OnboardingAuthScreen(
                            model = quizModel,
                            onOpenTerms = { preAuthLegalPage = "terms" },
                            onOpenPrivacy = { preAuthLegalPage = "privacy" }
                        )
                    }
                } else {
                    MainAppShell(quizModel = quizModel, mpModel = mpModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        checkNotificationIntent(intent)
    }

    private fun checkNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(PassiveRecallScheduler.EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotificationsSignal.value = true
            intent.removeExtra(PassiveRecallScheduler.EXTRA_OPEN_NOTIFICATIONS)
        }
    }
}

@Composable
fun MainAppShell(
    quizModel: QuizViewModel,
    mpModel: MultiplayerViewModel
) {
    val screenState by quizModel.screenState.collectAsStateWithLifecycle()
    val currentAccount by quizModel.currentAccount.collectAsStateWithLifecycle()
    val activeQuiz by quizModel.activeQuiz.collectAsStateWithLifecycle()
    val bookmarks by quizModel.allBookmarks.collectAsStateWithLifecycle()
    val unreadNotifs by quizModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val showNotifCenter by quizModel.showNotificationCenter.collectAsStateWithLifecycle()
    val showSettings by quizModel.showSettingsSheet.collectAsStateWithLifecycle()
    val isOnline by quizModel.isOnline.collectAsStateWithLifecycle()

    // Full-bleed standalone legal screens
    if (screenState == ScreenState.TERMS) {
        TermsAndConditionsScreen(onBack = { quizModel.navigateTo(ScreenState.PROFILE) })
        return
    }
    if (screenState == ScreenState.PRIVACY) {
        PrivacyPolicyScreen(onBack = { quizModel.navigateTo(ScreenState.PROFILE) })
        return
    }

    val primaryTabs = setOf(
        ScreenState.HOME,
        ScreenState.STUDY,
        ScreenState.LAWS,
        ScreenState.ARENA,
        ScreenState.EXAM
    )
    val showBottomBar = screenState in primaryTabs
    val showTopBar = screenState !in setOf(ScreenState.PROFILE, ScreenState.ANALYTICS)

    val topTitle = when (screenState) {
        ScreenState.HOME -> "Home"
        ScreenState.STUDY -> "Study"
        ScreenState.LAWS -> "Laws"
        ScreenState.ARENA -> "Arena"
        ScreenState.EXAM -> "Bar Exam"
        ScreenState.QUIZ -> "Practice"
        ScreenState.BOOKMARKS -> "Bookmarks"
        ScreenState.MISTAKES -> "Mistakes"
        ScreenState.FLASHCARDS -> "Flashcards"
        else -> ""
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BentoBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (showTopBar) {
                AppTopBar(
                    title = topTitle,
                    userInitials = currentAccount?.initials() ?: "LP",
                    unreadNotifs = unreadNotifs,
                    onOpenNotifications = { quizModel.openNotificationCenter() },
                    onOpenProfile = { quizModel.navigateTo(ScreenState.PROFILE) }
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = BentoSurface,
                    tonalElevation = 0.dp,
                    modifier = Modifier.border(BorderStroke(0.5.dp, BentoBorder))
                ) {
                    NavigationBarItem(
                        selected = screenState == ScreenState.HOME,
                        onClick = { quizModel.navigateTo(ScreenState.HOME) },
                        icon = {
                            Icon(
                                if (screenState == ScreenState.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = "Home"
                            )
                        },
                        label = { Text("Home", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_home")
                    )
                    NavigationBarItem(
                        selected = screenState == ScreenState.STUDY,
                        onClick = { quizModel.navigateTo(ScreenState.STUDY) },
                        icon = {
                            Icon(
                                if (screenState == ScreenState.STUDY) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = "Study"
                            )
                        },
                        label = { Text("Study", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_study")
                    )
                    NavigationBarItem(
                        selected = screenState == ScreenState.LAWS,
                        onClick = { quizModel.navigateTo(ScreenState.LAWS) },
                        icon = {
                            Icon(
                                if (screenState == ScreenState.LAWS) Icons.Filled.AccountBalance else Icons.Outlined.AccountBalance,
                                contentDescription = "Laws"
                            )
                        },
                        label = { Text("Laws", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_laws")
                    )
                    NavigationBarItem(
                        selected = screenState == ScreenState.ARENA,
                        onClick = { quizModel.navigateTo(ScreenState.ARENA) },
                        icon = {
                            Icon(
                                if (screenState == ScreenState.ARENA) Icons.Filled.Groups else Icons.Outlined.Groups,
                                contentDescription = "Arena"
                            )
                        },
                        label = { Text("Arena", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_arena")
                    )
                    NavigationBarItem(
                        selected = screenState == ScreenState.EXAM,
                        onClick = { quizModel.navigateTo(ScreenState.EXAM) },
                        icon = {
                            Icon(
                                if (screenState == ScreenState.EXAM) Icons.Filled.Gavel else Icons.Outlined.Gavel,
                                contentDescription = "Exam"
                            )
                        },
                        label = { Text("Exam", fontSize = 11.sp) },
                        modifier = Modifier.testTag("nav_exam")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .let { if (!showTopBar) it.statusBarsPadding() else it }
                .let { if (!showBottomBar) it.navigationBarsPadding() else it },
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                when (screenState) {
                    ScreenState.HOME -> HomeScreen(model = quizModel)
                    ScreenState.STUDY -> StudyHubScreen(model = quizModel)
                    ScreenState.LAWS -> LawsScreen(isOnline = isOnline)
                    ScreenState.ARENA -> MultiplayerArenaScreen(quizModel = quizModel, mpModel = mpModel)
                    ScreenState.EXAM -> ExamScreen(model = quizModel)
                    ScreenState.PROFILE -> ProfileHubScreen(model = quizModel)
                    ScreenState.ANALYTICS -> AnalyticsScreen(model = quizModel)
                    ScreenState.QUIZ -> ActiveQuizScreen(model = quizModel, state = activeQuiz)
                    ScreenState.BOOKMARKS -> BookmarksScreen(model = quizModel, bookmarks = bookmarks)
                    ScreenState.MISTAKES -> MistakeNotebookScreen(model = quizModel)
                    ScreenState.FLASHCARDS -> RuleFlashcardsScreen(model = quizModel)
                    ScreenState.TERMS, ScreenState.PRIVACY -> Unit
                }
            }
        }
    }

    if (showNotifCenter) {
        NotificationCenterSheet(
            model = quizModel,
            onDismiss = { quizModel.closeNotificationCenter() }
        )
    }

    if (showSettings) {
        SettingsSheet(
            model = quizModel,
            onDismiss = { quizModel.closeSettingsSheet() }
        )
    }
}

@Composable
private fun AppTopBar(
    title: String,
    userInitials: String,
    unreadNotifs: Int,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Surface(
        color = BentoBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Clean, minimal single-line contextual title (top-left clutter removed)
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = BentoText,
                modifier = Modifier.testTag("top_bar_title")
            )

            // Minimal right actions: Notification Bell + Profile Avatar Chip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(42.dp)
                            .background(BentoSurface, CircleShape)
                            .border(1.dp, BentoBorder, CircleShape)
                            .testTag("open_notifications_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notification Center",
                            tint = BentoText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    if (unreadNotifs > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 2.dp, y = (-2).dp)
                                .size(18.dp)
                                .background(IncorrectRed, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadNotifs > 9) "9+" else "$unreadNotifs",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onOpenProfile)
                        .testTag("open_profile_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userInitials,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
