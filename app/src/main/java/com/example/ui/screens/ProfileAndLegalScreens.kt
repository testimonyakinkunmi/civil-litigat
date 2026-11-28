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
import com.example.ui.theme.*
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

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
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
                        subtitle = "100% offline zero-collection privacy guarantee",
                        testTag = "profile_privacy_btn",
                        onClick = { model.navigateTo(ScreenState.PRIVACY) }
                    )
                }
            }
        }

        // Session Controls (Switch Account / Sign Out / Delete)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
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
        effectiveDate = "Effective Offline Edition • Law School Prius",
        testTag = "terms_screen",
        sections = listOf(
            "1. Educational Purpose Only" to
                "Law School Prius is an independent Nigerian Bar Examination study companion covering Civil Litigation, Corporate Law Practice, Property Law Practice, Professional Ethics & Skills, and Criminal Litigation. Content is provided strictly for academic revision and does not constitute formal legal advice or create a lawyer-client relationship.",
            "2. 100% Offline & Local Account Ownership" to
                "User profiles created in Law School Prius are stored exclusively in encrypted-password local SQLite storage on your Android device. You are responsible for remembering your local password and maintaining physical security of your device. Because no cloud servers exist, lost local passwords cannot be recovered remotely.",
            "3. Zero-Cost Offline Multiplayer & Fair Use" to
                "The Multiplayer Arena operates entirely without paid servers using Local Wi-Fi / Hotspot LAN rooms, Pass-and-Play handoff, and offline Challenge Codes. Users agree to compete honestly and refrain from modifying or tampering with challenge codes.",
            "4. External Legal Portals Disclaimer" to
                "The Laws section provides curated outbound HTTPS links to third-party public legislation portals (including PLAC, NIPC, UNODC, Refworld, and Nigerian statutory repositories). Law School Prius does not own, host, or guarantee the uninterrupted availability or subsequent legislative amendments on external websites. Always verify current statutory amendments against official Federal Republic of Nigeria Gazettes.",
            "5. Intellectual Property & Personal License" to
                "You are granted a personal, non-commercial, revocable license to use Law School Prius for individual and study-group examination preparation. Unauthorized redistribution or commercial resale of compiled question banks is prohibited."
        ),
        onBack = onBack
    )
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    LegalDocumentScreen(
        title = "Privacy Policy",
        effectiveDate = "Zero-Collection Offline Guarantee • Law School Prius",
        testTag = "privacy_screen",
        sections = listOf(
            "1. Zero Cloud Data Collection" to
                "Law School Prius is engineered to operate 100% offline. We do not collect, transmit, sell, rent, or store your personal information, quiz performance, or study analytics on any external server or third-party cloud service.",
            "2. Local Profile & Password Protection" to
                "When you create an offline profile (name, username/email, campus, and password), your password is never stored in plain text. It is transformed locally using PBKDF2-HMAC-SHA256 with a unique random cryptographic salt per user. All quiz attempts, streaks, bookmarks, and mistake logs are isolated per profile inside your device's private app storage.",
            "3. Device Permissions & Why They Exist" to
                "Notifications (POST_NOTIFICATIONS): Used solely to schedule optional passive recall reminders locally via Android AlarmManager. Local Network / Wi-Fi State: Used strictly when you voluntarily host or join a local Wi-Fi Arena duel with peers on the same router or hotspot. No external telemetry is transmitted.",
            "4. External Website Links" to
                "Tapping 'Open Portal' in the Laws tab launches your device's web browser to visit an external legislation website over HTTPS. Once you leave Law School Prius, that third-party portal's own privacy practices apply.",
            "5. Full User Control & Deletion" to
                "You retain 100% control over your study records. At any time, you may edit your profile, reset your study history, switch profiles, or permanently delete your offline account from Profile → Delete This Offline Profile, which immediately erases your records from device storage."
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
