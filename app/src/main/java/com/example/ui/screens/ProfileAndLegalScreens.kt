package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.QuizViewModel
import com.example.data.ScreenState
import com.example.services.ReviewAndTelemetryManager
import com.example.ui.theme.*
import com.microsoft.clarity.modifiers.clarityMask
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileHubScreen(model: QuizViewModel) {
    BackHandler { model.navigateTo(ScreenState.HOME) }

    val account by model.currentAccount.collectAsStateWithLifecycle()
    val snapshot by model.analyticsSnapshot.collectAsStateWithLifecycle()
    val streak by model.currentStreak.collectAsStateWithLifecycle()
    val isLightTheme by model.isLightTheme.collectAsStateWithLifecycle()
    val profileMessage by model.profileMessage.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showResetDataDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val memberSince = remember(account?.createdAt) {
        account?.createdAt?.let {
            SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(it))
        } ?: "Offline Member"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("profile_hub_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Back Arrow
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { model.navigateTo(ScreenState.HOME) },
                    modifier = Modifier.testTag("profile_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = BentoText
                    )
                }
                Column {
                    Text("Account & Profile", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text("Offline profile, performance stats & legal terms", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                }
            }
        }

        // Inline Profile Feedback Banner
        if (!profileMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SoftAccent,
                    border = BorderStroke(1.dp, BentoAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = profileMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { model.clearProfileMessage() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = BentoSubtext, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Account Identity Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = account?.initials() ?: "LP",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account?.fullName ?: "Advocate",
                            style = MaterialTheme.typography.titleLarge,
                            color = BentoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = account?.identifier ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = BentoSubtext,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(100), color = SoftAccent) {
                                Text(
                                    text = account?.campus?.ifBlank { "Nigerian Law School" } ?: "Nigerian Law School",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BentoAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(100), color = BentoSurfaceVariant) {
                                Text(
                                    text = "Since $memberSince",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BentoSubtext,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Highlight Card: Performance Stats & Analytics (Moved from Bottom Bar)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { model.navigateTo(ScreenState.ANALYTICS) }
                    .testTag("profile_open_stats_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.5.dp, BentoAccent.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(SoftAccent, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = "Performance Stats",
                                    tint = BentoAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text("Performance Stats & Analytics", style = MaterialTheme.typography.titleMedium, color = BentoText)
                                Text("Mastery, forgetting curve & exam pass probability", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Stats",
                            tint = BentoAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfileMiniStat(
                            label = "Streak",
                            value = "${streak}d",
                            color = WarmAmber,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileMiniStat(
                            label = "Accuracy",
                            value = if (snapshot.totalAttempts > 0) "${snapshot.overallAccuracy.toInt()}%" else "—",
                            color = CorrectGreen,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileMiniStat(
                            label = "Pass Prob.",
                            value = snapshot.examPassProbability?.let { "${it.toInt()}%" } ?: "—",
                            color = BentoAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Account & Preferences Section
        item {
            Text(
                text = "ACCOUNT & PREFERENCES",
                style = MaterialTheme.typography.labelSmall,
                color = BentoSubtext,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column {
                    ProfileActionRow(
                        icon = Icons.Default.Edit,
                        tint = BentoAccent,
                        title = "Edit Profile Details",
                        subtitle = "Update full name and Law School campus",
                        testTag = "profile_edit_btn",
                        onClick = { showEditProfileDialog = true }
                    )
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                    ProfileActionRow(
                        icon = Icons.Default.Key,
                        tint = WarmAmber,
                        title = "Change Offline Password",
                        subtitle = "Secured locally with salted hashing",
                        testTag = "profile_change_password_btn",
                        onClick = { showChangePasswordDialog = true }
                    )
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                    ProfileActionRow(
                        icon = Icons.Default.Tune,
                        tint = InfoCyan,
                        title = "Study, Exam Date & Reminders",
                        subtitle = "Daily question goal, countdown & notifications",
                        testTag = "profile_settings_btn",
                        onClick = { model.openSettingsSheet() }
                    )
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                    ProfileActionRow(
                        icon = if (isLightTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                        tint = CorrectGreen,
                        title = if (isLightTheme) "Switch to Dark Bento Theme" else "Switch to Light Theme",
                        subtitle = "Personalize your reading contrast",
                        testTag = "profile_theme_btn",
                        onClick = { model.toggleTheme() }
                    )
                }
            }
        }

        // Legal Pages Section
        item {
            Text(
                text = "LEGAL & PRIVACY",
                style = MaterialTheme.typography.labelSmall,
                color = BentoSubtext,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column {
                    ProfileActionRow(
                        icon = Icons.Default.StarRate,
                        tint = WarmAmber,
                        title = "Rate on Google Play",
                        subtitle = "Share your review of Law School Primus",
                        testTag = "profile_rate_play_btn",
                        onClick = {
                            ReviewAndTelemetryManager.openPlayStoreListing(context)
                        }
                    )
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                    ProfileActionRow(
                        icon = Icons.Default.Description,
                        tint = BentoAccent,
                        title = "Terms & Conditions",
                        subtitle = "Educational disclaimer, offline usage & portal links",
                        testTag = "profile_terms_btn",
                        onClick = { model.navigateTo(ScreenState.TERMS) }
                    )
                    HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))
                    ProfileActionRow(
                        icon = Icons.Default.PrivacyTip,
                        tint = CorrectGreen,
                        title = "Privacy Policy",
                        subtitle = "Offline storage, optional sync, Clarity & AdMob disclosures",
                        testTag = "profile_privacy_btn",
                        onClick = { model.navigateTo(ScreenState.PRIVACY) }
                    )
                }
            }
        }

        // Session Controls (Switch Account / Sign Out / Reset / Delete)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { model.signOutOffline() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_signout_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = BentoText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Switch Account / Sign Out", color = BentoText)
                }

                OutlinedButton(
                    onClick = { showResetDataDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("profile_reset_data_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Reset / Clear Local Study Data", color = WarmAmber)
                }

                TextButton(
                    onClick = { showDeleteAccountDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_delete_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = IncorrectRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Delete This Offline Profile", color = IncorrectRed)
                }
            }
        }
    }

    if (showEditProfileDialog && account != null) {
        var nameInput by remember(account) { mutableStateOf(account!!.fullName) }
        var campusInput by remember(account) { mutableStateOf(account!!.campus) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = campusInput,
                        onValueChange = { campusInput = it },
                        label = { Text("Law School Campus") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    model.updateUserProfile(nameInput, campusInput)
                    showEditProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showChangePasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().clarityMask()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().clarityMask()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    model.changeUserPassword(currentPw, newPw)
                    showChangePasswordDialog = false
                }) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetDataDialog) {
        AlertDialog(
            onDismissRequest = { showResetDataDialog = false },
            title = { Text("Reset Local Study Data?") },
            text = {
                Text("This clears all quiz attempts, mistake notebook entries, and your study streak for this profile while keeping your local account active.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDataDialog = false
                        model.resetDatabase()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarmAmber)
                ) { Text("Reset Data", color = PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDataDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Offline Profile?") },
            text = {
                Text("This permanently removes this profile and all of its local quiz attempts, streaks, mistakes, bookmarks, and preferences from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        model.deleteCurrentAccount()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IncorrectRed)
                ) { Text("Delete Permanently", color = PureWhite) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ProfileMiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BentoBg,
        border = BorderStroke(1.dp, BentoBorder.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = BentoSubtext)
        }
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(tint.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = BentoText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = BentoSubtext, fontSize = 12.sp)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = BentoSubtext
        )
    }
}

@Composable
fun TermsAndConditionsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LegalDocumentScreen(
        title = "Terms & Conditions",
        effectiveDate = "Effective Offline Edition • Law School Primus",
        testTag = "terms_screen",
        sections = listOf(
            "1. Educational Purpose Only" to
                "Law School Primus is an independent Nigerian Bar Examination study companion covering Civil Litigation, Corporate Law Practice, Property Law Practice, Professional Ethics & Skills, and Criminal Litigation. Content is provided strictly for academic revision and does not constitute formal legal advice or create a lawyer-client relationship.",
            "2. 100% Offline & Local Account Ownership" to
                "User profiles created in Law School Primus are stored exclusively in encrypted-password local SQLite storage on your Android device. You are responsible for remembering your local password and maintaining physical security of your device. Because no cloud servers exist, lost local passwords cannot be recovered remotely.",
            "3. Zero-Cost Offline Multiplayer & Fair Use" to
                "The Multiplayer Arena operates entirely without paid servers using Local Wi-Fi / Hotspot LAN rooms, Pass-and-Play handoff, and offline Challenge Codes. Users agree to compete honestly and refrain from modifying or tampering with challenge codes.",
            "4. External Legal Portals Disclaimer" to
                "The Laws section provides curated outbound HTTPS links to third-party public legislation portals (including PLAC, NIPC, UNODC, Refworld, and Nigerian statutory repositories). Law School Primus does not own, host, or guarantee the uninterrupted availability or subsequent legislative amendments on external websites. Always verify current statutory amendments against official Federal Republic of Nigeria Gazettes.",
            "5. Intellectual Property & Personal License" to
                "You are granted a personal, non-commercial, revocable license to use Law School Primus for individual and study-group examination preparation. Unauthorized redistribution or commercial resale of compiled question banks is prohibited."
        ),
        onBack = onBack
    )
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LegalDocumentScreen(
        title = "Privacy Policy",
        effectiveDate = "Offline-First Transparency & NDPA Notice • Law School Primus",
        testTag = "privacy_screen",
        sections = listOf(
            "1. Offline-First Study & Local Profile Security" to
                "All core revision features in Law School Primus—including quizzes, Bar Exam simulations, Rule Flashcards, Mistake Notebook, Performance Analytics, and local user accounts—work 100% offline. Your local password is never stored in plain text; it is protected using PBKDF2-HMAC-SHA256 with a unique cryptographic salt per profile, and study records are isolated per profile inside your device's private storage.",
            "2. Zero-Server Multiplayer Arena (Local Wi-Fi & Offline Codes)" to
                "Multiplayer Arena runs without paid game servers. Local Wi-Fi / Hotspot LAN duels communicate strictly peer-to-peer between devices on the same local router or personal hotspot. Pass-and-Play runs on one device, and Async Challenge Codes are plain text codes you choose to copy or share yourself.",
            "3. Optional Online Services (Active Only When Connected)" to
                "When your device connects to the internet, three optional services may activate without affecting offline operation:\n• Optional Email Sync: During Sign Up, if you enter a valid email address and do not tap 'Skip' (and online sync is configured in the build), your normalized email, app version, and a random anonymous device UUID sync once over HTTPS to our study updates sheet (Google Apps Script).\n• Microsoft Clarity Behavioral Analytics: When online, Microsoft Clarity collects UI interactions and session replay diagnostics to improve usability. All password fields (Sign Up, Sign In, and Change Password) are explicitly masked so raw passwords are never captured.\n• Google AdMob & Google Play In-App Review: When online, non-intrusive banners (Study & Laws tabs) and optional Rewarded Ads (+2 offline Hint Tokens) are served via Google AdMob, and native Google Play In-App Review may trigger after positive study milestones. All ad surfaces collapse cleanly offline.",
            "4. Google Play Data Safety & NDPA Disclosure" to
                "In line with the Nigeria Data Protection Act (NDPA) and Google Play Data Safety standards, optional online features may process: Email address (only if entered and not skipped during Sign Up), App interactions & session replay diagnostics with password fields masked (Microsoft Clarity when online), and Device or other IDs (random UUID for deduplicated sync and Google AdMob advertising identifiers when online). You can avoid all online processing by staying offline or tapping 'Skip' on Sign Up. We never sell your study history or personal credentials.",
            "5. Device Permissions & External Legal Portals" to
                "Notifications (POST_NOTIFICATIONS) schedule optional local passive recall reminders via Android AlarmManager. Network/Wi-Fi state permissions detect connectivity and support local LAN duels. Tapping 'Open Portal' in the Laws tab or 'Rate on Google Play' opens external HTTPS links in your browser or Play Store, governed by those sites' respective policies.",
            "6. Full User Control, Reset & Account Deletion" to
                "You can opt out of email sync on Sign Up by tapping 'Skip'. Inside Profile & Account, you may edit your profile, clear local study history via 'Reset / Clear Local Study Data', or permanently erase your local profile and queued sync data via 'Delete This Offline Profile' at any time."
        ),
        onBack = onBack
    )
}

@Composable
private fun LegalDocumentScreen(
    title: String,
    effectiveDate: String,
    testTag: String,
    sections: List<Pair<String, String>>,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag(testTag),
        color = BentoBg
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("${testTag}_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = BentoText
                        )
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.headlineSmall, color = BentoText)
                        Text(effectiveDate, style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                    }
                }
            }

            sections.forEach { (heading, body) ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.titleMedium,
                                color = BentoAccent
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BentoText
                            )
                        }
                    }
                }
            }
        }
    }
}
