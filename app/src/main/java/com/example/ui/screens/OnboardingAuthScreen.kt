package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.QuizViewModel
import com.example.data.UserAccount
import com.example.ui.theme.*
import com.microsoft.clarity.modifiers.clarityMask

private val NlsCampuses = listOf(
    "Abuja Campus",
    "Lagos Campus",
    "Kano Campus",
    "Enugu Campus",
    "Yenagoa Campus",
    "Yola Campus",
    "Port Harcourt Campus"
)

@Composable
fun OnboardingAuthScreen(
    model: QuizViewModel,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val savedAccounts by model.savedAccounts.collectAsStateWithLifecycle()
    val authError by model.authError.collectAsStateWithLifecycle()

    // Default to Create Account if no offline profiles exist yet; otherwise Sign In
    var isCreateMode by remember(savedAccounts.isEmpty()) { mutableStateOf(savedAccounts.isEmpty()) }

    var fullName by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedCampus by remember { mutableStateOf("Abuja Campus") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var skipEmailSync by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BentoBg
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Hero Onboarding Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_prius_emblem_1795901377653),
                        contentDescription = "Law School Primus Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.5.dp, WarmAmber.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Law School Primus",
                        style = MaterialTheme.typography.displayMedium,
                        color = BentoText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Primus Inter Pares • 100% Offline Bar Prep",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BentoSubtext,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = SoftGreen,
                        border = BorderStroke(1.dp, CorrectGreen.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.OfflinePin,
                                contentDescription = null,
                                tint = CorrectGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Stored privately on this device • Zero internet needed",
                                style = MaterialTheme.typography.labelSmall,
                                color = CorrectGreen
                            )
                        }
                    }
                }

                // Segmented Mode Toggle (Sign In / Create Account)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BentoSurface,
                    border = BorderStroke(1.dp, BentoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModeTab(
                            label = "Sign In",
                            selected = !isCreateMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_tab_signin"),
                            onClick = {
                                isCreateMode = false
                                model.clearAuthError()
                            }
                        )
                        AuthModeTab(
                            label = "Create Account",
                            selected = isCreateMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_tab_signup"),
                            onClick = {
                                isCreateMode = true
                                model.clearAuthError()
                            }
                        )
                    }
                }

                // Saved Offline Profiles Switcher (visible on Sign In if accounts exist)
                if (!isCreateMode && savedAccounts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SAVED OFFLINE PROFILES ON THIS DEVICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = BentoSubtext
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            savedAccounts.forEach { acct ->
                                SavedProfileChip(
                                    account = acct,
                                    selected = identifier.equals(acct.identifier, ignoreCase = true),
                                    onClick = {
                                        identifier = acct.identifier
                                        model.clearAuthError()
                                    }
                                )
                            }
                        }
                    }
                }

                // Main Auth Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isCreateMode) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = {
                                    fullName = it
                                    model.clearAuthError()
                                },
                                label = { Text("Full Name") },
                                placeholder = { Text("e.g. Chidi Okonkwo") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_fullname_input")
                            )
                        }

                        OutlinedTextField(
                            value = identifier,
                            onValueChange = {
                                identifier = it
                                model.clearAuthError()
                            },
                            label = { Text("Username or Email") },
                            placeholder = { Text("e.g. counsel_ada or ada@nls.edu.ng") },
                            leadingIcon = { Icon(Icons.Default.AlternateEmail, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_identifier_input")
                        )

                        if (isCreateMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (skipEmailSync) {
                                        "Sync skipped — your profile stays 100% local on this device."
                                    } else {
                                        "Stored locally for your profile. When online, valid emails sync once for Bar study updates."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    color = BentoSubtext,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(
                                    onClick = { skipEmailSync = !skipEmailSync },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("auth_skip_email_sync_btn")
                                ) {
                                    Text(
                                        text = if (skipEmailSync) "Enable" else "Skip",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BentoAccent
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                model.clearAuthError()
                            },
                            label = { Text("Password") },
                            placeholder = { Text(if (isCreateMode) "At least 6 characters" else "Enter your password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clarityMask()
                                .testTag("auth_password_input")
                        )

                        if (isCreateMode) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "LAW SCHOOL CAMPUS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BentoSubtext
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NlsCampuses.forEach { campus ->
                                        val isSel = selectedCampus == campus
                                        FilterChip(
                                            selected = isSel,
                                            onClick = { selectedCampus = campus },
                                            label = { Text(campus.removeSuffix(" Campus"), fontSize = 12.sp) }
                                        )
                                    }
                                }
                            }

                            // Terms & Privacy Consent Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { acceptedTerms = !acceptedTerms }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = acceptedTerms,
                                    onCheckedChange = { acceptedTerms = it },
                                    modifier = Modifier.testTag("auth_accept_terms_checkbox")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "I accept the offline Terms & Conditions and Privacy Policy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoText
                                )
                            }
                        }

                        if (!authError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftRed,
                                border = BorderStroke(1.dp, IncorrectRed.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = IncorrectRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = authError ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = IncorrectRed
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (isCreateMode) {
                                    model.signUpOffline(
                                        fullName = fullName,
                                        identifier = identifier,
                                        password = password,
                                        campus = selectedCampus,
                                        acceptedTerms = acceptedTerms,
                                        skipEmailSync = skipEmailSync
                                    )
                                } else {
                                    model.signInOffline(
                                        identifier = identifier,
                                        password = password
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("auth_submit_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (isCreateMode) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCreateMode) "Create Offline Account" else "Sign In Offline",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Legal Footer Links (Accessible pre-login)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onOpenTerms,
                        modifier = Modifier.testTag("auth_terms_link")
                    ) {
                        Text("Terms & Conditions", style = MaterialTheme.typography.labelMedium, color = BentoAccent)
                    }
                    Text("•", color = BentoSubtext)
                    TextButton(
                        onClick = onOpenPrivacy,
                        modifier = Modifier.testTag("auth_privacy_link")
                    ) {
                        Text("Privacy Policy", style = MaterialTheme.typography.labelMedium, color = BentoAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else BentoSurface,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else BentoSubtext
            )
        }
    }
}

@Composable
private fun SavedProfileChip(
    account: UserAccount,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) SoftAccent else BentoSurface,
        border = BorderStroke(1.dp, if (selected) BentoAccent else BentoBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("saved_profile_${account.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = account.initials(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
            Column {
                Text(
                    text = account.fullName,
                    style = MaterialTheme.typography.labelMedium,
                    color = BentoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = account.identifier,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = BentoSubtext,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
