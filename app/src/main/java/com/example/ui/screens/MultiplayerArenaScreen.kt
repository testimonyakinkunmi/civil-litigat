package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.QuizViewModel
import com.example.multiplayer.*
import com.example.ui.components.RewardedHintTokenCard
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun MultiplayerArenaScreen(
    quizModel: QuizViewModel,
    mpModel: MultiplayerViewModel
) {
    val arenaMode by mpModel.arenaMode.collectAsStateWithLifecycle()
    val activeRound by mpModel.activeRound.collectAsStateWithLifecycle()
    val studyPrefs by quizModel.studyPrefs.collectAsStateWithLifecycle()
    val isOnline by quizModel.isOnline.collectAsStateWithLifecycle()

    when (arenaMode) {
        ArenaMode.IDLE -> ArenaHubView(
            advocateName = studyPrefs.advocateName,
            isOnline = isOnline,
            hintTokens = studyPrefs.hintTokens,
            onRewardEarned = { earned -> quizModel.grantHintTokens(earned) },
            mpModel = mpModel
        )
        ArenaMode.LAN_HOST_LOBBY -> LanHostLobbyView(mpModel = mpModel)
        ArenaMode.LAN_JOIN_LOBBY -> LanJoinLobbyView(mpModel = mpModel)
        ArenaMode.LAN_LIVE_MATCH,
        ArenaMode.ASYNC_CREATE_PLAY,
        ArenaMode.ASYNC_ACCEPT_PLAY,
        ArenaMode.PASS_AND_PLAY_P1,
        ArenaMode.PASS_AND_PLAY_P2 -> {
            val round = activeRound
            if (round != null) {
                if (round.completed && round.mode == ArenaMode.LAN_LIVE_MATCH) {
                    LanFinalPodiumView(round = round, mpModel = mpModel)
                } else {
                    MultiplayerRoundView(round = round, mpModel = mpModel)
                }
            }
        }
        ArenaMode.ASYNC_VERDICT -> {
            activeRound?.let { AsyncVerdictView(round = it, mpModel = mpModel) }
        }
        ArenaMode.PASS_AND_PLAY_HANDOFF -> {
            activeRound?.let { PassAndPlayHandoffView(round = it, mpModel = mpModel) }
        }
        ArenaMode.PASS_AND_PLAY_VERDICT -> {
            activeRound?.let { PassAndPlayVerdictView(round = it, mpModel = mpModel) }
        }
    }
}

@Composable
private fun ArenaHubView(
    advocateName: String,
    isOnline: Boolean,
    hintTokens: Int,
    onRewardEarned: (Int) -> Unit,
    mpModel: MultiplayerViewModel
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Wi-Fi LAN, 1 = Async Code, 2 = Leaderboard
    val selectedCourse by mpModel.selectedCourse.collectAsStateWithLifecycle()
    val selectedCount by mpModel.selectedQuestionCount.collectAsStateWithLifecycle()
    val selectedSecs by mpModel.selectedSecondsPerQ.collectAsStateWithLifecycle()
    val isGroupMode by mpModel.selectedIsGroup.collectAsStateWithLifecycle()
    val discoveredRooms by mpModel.lanEngine.discoveredRooms.collectAsStateWithLifecycle()
    val lanError by mpModel.lanEngine.connectionError.collectAsStateWithLifecycle()
    val asyncError by mpModel.asyncError.collectAsStateWithLifecycle()
    val leaderboard by mpModel.leaderboard.collectAsStateWithLifecycle()
    val history by mpModel.matchHistory.collectAsStateWithLifecycle()

    var manualJoinCode by remember { mutableStateOf("") }
    var asyncCodeInput by remember { mutableStateOf("") }
    var p1Name by remember(advocateName) { mutableStateOf(advocateName) }
    var p2Name by remember { mutableStateOf("Classmate") }

    DisposableEffect(selectedTab) {
        if (selectedTab == 0) {
            mpModel.startLanDiscovery()
        } else {
            mpModel.stopLanDiscovery()
        }
        onDispose { mpModel.stopLanDiscovery() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("multiplayer_arena_hub"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Zero-Kobo Arena Header
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                border = BorderStroke(1.dp, BentoBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("100% ZERO-KOBO MULTIPLAYER", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                            Text("Advocate Arena", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                        }
                        Box(
                            modifier = Modifier
                                .background(SoftGreen, RoundedCornerShape(100))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text("₦0 • No Server", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Compete live with classmates over campus Wi-Fi or your phone's offline Hotspot, challenge friends via WhatsApp codes, or battle 1v1 on one phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext
                    )
                }
            }
        }

        // Optional Online-Only Rewarded Ad Card (+2 Offline Hint Tokens)
        item {
            RewardedHintTokenCard(
                isOnline = isOnline,
                currentTokens = hintTokens,
                contextTag = "arena",
                onRewardEarned = onRewardEarned
            )
        }

        // 3 Mode Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArenaTabPill(Modifier.weight(1f), "Wi-Fi / LAN", selectedTab == 0) { selectedTab = 0 }
                ArenaTabPill(Modifier.weight(1f), "Async Code", selectedTab == 1) { selectedTab = 1 }
                ArenaTabPill(Modifier.weight(1f), "Leaderboard", selectedTab == 2) { selectedTab = 2 }
            }
        }

        // Shared Match Rules Card (for Wi-Fi & Async tabs)
        if (selectedTab != 2) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("MATCH SETTINGS", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                        CourseSelectorStrip(
                            selectedCourse = selectedCourse,
                            onSelect = { mpModel.selectedCourse.value = it },
                            includeAll = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Questions", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(5, 10, 15, 20).forEach { q ->
                                    FilterChip(
                                        selected = selectedCount == q,
                                        onClick = { mpModel.selectedQuestionCount.value = q },
                                        label = { Text("$q") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            // TAB 0: LIVE WI-FI / HOTSPOT LAN + PASS-AND-PLAY
            0 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("HOST A LIVE WI-FI / HOTSPOT ROOM", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            Text(
                                "Turn on Mobile Hotspot (no mobile data needed!) or join the same hostel Wi-Fi, then tap Host.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !isGroupMode,
                                    onClick = { mpModel.selectedIsGroup.value = false },
                                    label = { Text("1v1 Duel (2 max)") }
                                )
                                FilterChip(
                                    selected = isGroupMode,
                                    onClick = { mpModel.selectedIsGroup.value = true },
                                    label = { Text("Study Room (2–8)") }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Timer per Q", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(20, 30, 45).forEach { sec ->
                                        FilterChip(
                                            selected = selectedSecs == sec,
                                            onClick = { mpModel.selectedSecondsPerQ.value = sec },
                                            label = { Text("${sec}s") }
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { mpModel.openHostLobby(advocateName) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("host_lan_room_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isGroupMode) "Host Group Study Room" else "Host 1v1 Live Duel")
                            }
                        }
                    }
                }

                // Join Nearby or Code
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("JOIN NEARBY WI-FI ROOM", style = MaterialTheme.typography.labelSmall, color = InfoCyan)
                                TextButton(onClick = { mpModel.startLanDiscovery() }) {
                                    Text("Scan", fontSize = 12.sp)
                                }
                            }

                            if (discoveredRooms.isEmpty()) {
                                Text(
                                    "Scanning local Wi-Fi/Hotspot... If a room doesn't appear automatically, paste the Host's Room Code below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoSubtext
                                )
                            } else {
                                discoveredRooms.forEach { room ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = BentoBg,
                                        border = BorderStroke(1.dp, BentoAccent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { mpModel.joinDiscoveredRoom(room, advocateName) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("${room.hostName}'s ${room.modeLabel}", style = MaterialTheme.typography.titleMedium, color = BentoText)
                                                Text("${AsyncChallengeCodec.courseDisplayName(room.course)} • ${room.hostIp}", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                                            }
                                            Text("JOIN", style = MaterialTheme.typography.labelLarge, color = BentoAccent)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = manualJoinCode,
                                onValueChange = {
                                    manualJoinCode = it
                                    mpModel.lanEngine.clearError()
                                },
                                label = { Text("Host Room Code (e.g. 192.168.43.1:50123#4821)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            lanError?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = IncorrectRed)
                            }

                            OutlinedButton(
                                onClick = { mpModel.joinRoomByCode(manualJoinCode, advocateName) },
                                enabled = manualJoinCode.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Join by Room Code", color = BentoText)
                            }
                        }
                    }
                }

                // Pass-and-Play Single-Device 1v1
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("PASS-AND-PLAY 1v1 (ONE PHONE)", style = MaterialTheme.typography.labelSmall, color = WarmAmber)
                            Text(
                                "Sitting next to a study partner? Both players answer the exact same shuffled questions back-to-back on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = p1Name,
                                    onValueChange = { p1Name = it },
                                    label = { Text("Player 1") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = p2Name,
                                    onValueChange = { p2Name = it },
                                    label = { Text("Player 2") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = { mpModel.startPassAndPlay(p1Name, p2Name) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .testTag("start_pass_and_play_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = PureWhite)
                            ) {
                                Text("Start Pass-and-Play Duel")
                            }
                        }
                    }
                }
            }

            // TAB 1: ZERO-SERVER ASYNC WHATSAPP CHALLENGE CODES
            1 -> {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = BentoSurface),
                        border = BorderStroke(1.dp, BentoBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("CREATE A 'BEAT MY SCORE' CHALLENGE", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                            Text(
                                "Play a seeded round and get a short Challenge Code to send on WhatsApp or Telegram. Your friend plays the exact same questions offline!",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                            Button(
                                onClick = { mpModel.startAsyncChallengeCreator() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("create_async_challenge_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play & Generate Challenge Code")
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
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ACCEPT A FRIEND'S CHALLENGE CODE", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                            OutlinedTextField(
                                value = asyncCodeInput,
                                onValueChange = {
                                    asyncCodeInput = it
                                    mpModel.asyncError.value = null
                                },
                                label = { Text("Paste WhatsApp message or LEX1-... code") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("async_code_input")
                            )
                            asyncError?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = IncorrectRed)
                            }
                            Button(
                                onClick = { mpModel.acceptAsyncChallengeCode(asyncCodeInput) },
                                enabled = asyncCodeInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("accept_async_challenge_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CorrectGreen, contentColor = PureWhite)
                            ) {
                                Text("Accept & Beat Their Score")
                            }
                        }
                    }
                }
            }

            // TAB 2: STUDY GROUP LEADERBOARD & HISTORY
            2 -> {
                if (leaderboard.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = BentoSurface),
                            border = BorderStroke(1.dp, BentoBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(46.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Study Group Hall of Fame", style = MaterialTheme.typography.titleMedium, color = BentoText)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Finish a Wi-Fi Duel, Group Room, Async Challenge, or Pass-and-Play match to rank yourself and your classmates here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BentoSubtext,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    item {
                        Text("ADVOCATE STANDINGS", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                    }
                    itemsIndexed(leaderboard) { idx, entry ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = if (entry.isSelf) SoftAccent else BentoSurface),
                            border = BorderStroke(1.dp, if (entry.isSelf) BentoAccent else BentoBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(if (idx == 0) WarmAmber else BentoSurfaceVariant, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "#${idx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (idx == 0) PureWhite else BentoText
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = if (entry.isSelf) "${entry.name} (You)" else entry.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = BentoText
                                        )
                                        Text(
                                            text = "${entry.wins}W • ${entry.draws}D • ${entry.losses}L • ${entry.avgAccuracy}% avg",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BentoSubtext
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${entry.rating}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BentoAccent)
                                    Text("RATING", fontSize = 9.sp, color = BentoSubtext, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (history.isNotEmpty()) {
                        item {
                            Text("RECENT MATCHES", style = MaterialTheme.typography.labelSmall, color = BentoSubtext, modifier = Modifier.padding(top = 6.dp))
                        }
                        items(history.take(10)) { m ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = BentoSurface),
                                border = BorderStroke(1.dp, BentoBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${m.playerName} vs ${m.opponentName}", style = MaterialTheme.typography.labelLarge, color = BentoText)
                                        Text("${m.mode.replace("_", " ")} • ${AsyncChallengeCodec.courseDisplayName(m.courseCategory)}", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                                    }
                                    Text(
                                        text = "${m.playerScore} - ${m.opponentScore}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (m.won) CorrectGreen else if (m.isDraw) WarmAmber else IncorrectRed
                                    )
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
private fun ArenaTabPill(modifier: Modifier, label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else BentoSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else BentoBorder)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else BentoText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LanHostLobbyView(mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }

    val context = LocalContext.current
    val joinCode by mpModel.lanEngine.roomJoinCode.collectAsStateWithLifecycle()
    val players by mpModel.lanEngine.players.collectAsStateWithLifecycle()
    val error by mpModel.lanEngine.connectionError.collectAsStateWithLifecycle()
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { mpModel.exitArenaFlow() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close room", tint = BentoText)
            }
            Text("Wi-Fi / Hotspot Host Lobby", style = MaterialTheme.typography.headlineSmall, color = BentoText)
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.dp, BentoAccent)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ROOM JOIN CODE (SAME WI-FI / HOTSPOT)", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                Text(
                    text = joinCode.ifBlank { "Starting local server..." },
                    style = MaterialTheme.typography.titleLarge,
                    color = BentoText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Law School Primus Room Code", joinCode)
                            copied = true
                        },
                        enabled = joinCode.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (copied) "Copied!" else "Copy Code", color = BentoText)
                    }
                    OutlinedButton(
                        onClick = { sharePlainText(context, "Join my Law School Primus Wi-Fi room! Code: $joinCode") },
                        enabled = joinCode.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Share Code", color = BentoText)
                    }
                }
            }
        }

        error?.let { Text(it, color = IncorrectRed, style = MaterialTheme.typography.bodySmall) }

        Text("JOINED ADVOCATES (${players.size})", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(players) { p ->
                Card(
                    shape = RoundedCornerShape(14.dp),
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
                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = BentoText)
                        Text(if (p.isHost) "HOST" else "READY", style = MaterialTheme.typography.labelSmall, color = CorrectGreen)
                    }
                }
            }
        }

        Button(
            onClick = { mpModel.hostStartLiveMatch() },
            enabled = joinCode.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (players.size > 1) "Start Live Match (${players.size} Players)" else "Start Match (Solo / Practice)")
        }
    }
}

@Composable
private fun LanJoinLobbyView(mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }

    val players by mpModel.lanEngine.players.collectAsStateWithLifecycle()
    val connected by mpModel.lanEngine.isConnected.collectAsStateWithLifecycle()
    val error by mpModel.lanEngine.connectionError.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { mpModel.exitArenaFlow() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Leave room", tint = BentoText)
            }
            Text("Joining Wi-Fi Room", style = MaterialTheme.typography.headlineSmall, color = BentoText)
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.dp, BentoBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (error != null) {
                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = IncorrectRed, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(error!!, style = MaterialTheme.typography.bodyMedium, color = IncorrectRed, textAlign = TextAlign.Center)
                } else if (!connected) {
                    CircularProgressIndicator(color = BentoAccent)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Connecting to Host over local Wi-Fi...", color = BentoSubtext)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CorrectGreen, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Connected! Waiting for Host to start...", style = MaterialTheme.typography.titleMedium, color = BentoText)
                }
            }
        }

        if (players.isNotEmpty()) {
            Text("PLAYERS IN ROOM (${players.size})", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
            players.forEach { p ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(p.name, color = BentoText)
                        Text(if (p.isHost) "HOST" else "CONNECTED", style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiplayerRoundView(
    round: ActiveMultiplayerRound,
    mpModel: MultiplayerViewModel
) {
    BackHandler { mpModel.exitArenaFlow() }

    val question = round.questions.getOrNull(round.currentIndex) ?: return
    val lanPlayers by mpModel.lanEngine.players.collectAsStateWithLifecycle()
    val letters = listOf("A", "B", "C", "D")

    LaunchedEffect(round.currentIndex, round.isLocked, round.completed) {
        while (!round.isLocked && !round.completed) {
            delay(1000L)
            mpModel.tickQuestionTimer()
        }
    }

    val headerLabel = when (round.mode) {
        ArenaMode.LAN_LIVE_MATCH -> "LIVE WI-FI ARENA"
        ArenaMode.ASYNC_CREATE_PLAY -> "CREATING CHALLENGE"
        ArenaMode.ASYNC_ACCEPT_PLAY -> "VS ${round.incomingChallenge?.challengerName ?: "CHALLENGER"}"
        ArenaMode.PASS_AND_PLAY_P1 -> "TURN: ${round.player1Name.uppercase()}"
        ArenaMode.PASS_AND_PLAY_P2 -> "TURN: ${round.player2Name.uppercase()}"
        else -> "ARENA"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(headerLabel, style = MaterialTheme.typography.labelSmall, color = BentoAccent)
                Text(
                    "Q${round.currentIndex + 1} / ${round.questions.size} • ${round.points} pts",
                    style = MaterialTheme.typography.titleMedium,
                    color = BentoText
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .background(if (round.questionTimeLeft <= 7) SoftRed else SoftAccent, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${round.questionTimeLeft}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (round.questionTimeLeft <= 7) IncorrectRed else BentoAccent
                    )
                }
                TextButton(onClick = { mpModel.exitArenaFlow() }) {
                    Text("Quit", color = IncorrectRed)
                }
            }
        }

        // Live LAN standings pill strip
        if (round.mode == ArenaMode.LAN_LIVE_MATCH && lanPlayers.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                lanPlayers.take(4).forEachIndexed { idx, p ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BentoSurface,
                        border = BorderStroke(1.dp, BentoBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("#${idx + 1} ${p.name}", fontSize = 10.sp, color = BentoSubtext, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${p.points}", style = MaterialTheme.typography.labelMedium, color = BentoText)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(question.weekName.uppercase(), style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(question.scenario, style = MaterialTheme.typography.bodyLarge, color = BentoText)
                    }
                }
            }

            itemsIndexed(question.options) { oIdx, optText ->
                val isSelected = round.selectedOption == oIdx
                val isRight = oIdx == question.correctIndex
                val bg = when {
                    round.isLocked && isRight -> SoftGreen
                    round.isLocked && isSelected && !isRight -> SoftRed
                    isSelected -> SoftAccent
                    else -> BentoSurface
                }
                val borderCol = when {
                    round.isLocked && isRight -> CorrectGreen
                    round.isLocked && isSelected && !isRight -> IncorrectRed
                    isSelected -> BentoAccent
                    else -> BentoBorder
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(if (round.isLocked && (isRight || isSelected)) 1.5.dp else 1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !round.isLocked) { mpModel.selectAnswer(oIdx) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(BentoSurfaceVariant, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(letters.getOrElse(oIdx) { "${oIdx + 1}" }, style = MaterialTheme.typography.labelMedium, color = BentoText)
                        }
                        Text(optText, style = MaterialTheme.typography.bodyMedium, color = BentoText, modifier = Modifier.weight(1f))
                    }
                }
            }

            if (round.isLocked) {
                item {
                    val correct = round.selectedOption == question.correctIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (correct) SoftGreen else SoftRed,
                        border = BorderStroke(1.dp, if (correct) CorrectGreen else IncorrectRed)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = when {
                                    correct -> "Correct! Speed bonus awarded."
                                    round.selectedOption == -1 -> "Time Expired!"
                                    else -> "Incorrect — Verbatim Rule:"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (correct) CorrectGreen else IncorrectRed
                            )
                            Spacer(modifier = Modifier.height(4.dp))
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

        if (round.isLocked) {
            Button(
                onClick = { mpModel.nextQuestion() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (round.currentIndex + 1 < round.questions.size) "Next Question" else "See Final Verdict")
            }
        }
    }
}

@Composable
private fun LanFinalPodiumView(round: ActiveMultiplayerRound, mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }
    val players by mpModel.lanEngine.players.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Live Wi-Fi Arena Podium", style = MaterialTheme.typography.displayMedium, color = BentoText)
        Text("You answered ${round.correctCount}/${round.questions.size} right (${round.points} pts).", style = MaterialTheme.typography.bodyMedium, color = BentoSubtext)

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(players) { idx, p ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (idx == 0) SoftAmber else BentoSurface),
                    border = BorderStroke(1.dp, if (idx == 0) WarmAmber else BentoBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("#${idx + 1} ${p.name}", style = MaterialTheme.typography.titleMedium, color = BentoText)
                            Text("${p.correctCount}/${round.questions.size} correct • ${if (p.finished) "Finished" else "Playing..."}", style = MaterialTheme.typography.bodySmall, color = BentoSubtext)
                        }
                        Text("${p.points} pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BentoAccent)
                    }
                }
            }
        }

        Button(
            onClick = { mpModel.exitArenaFlow() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Back to Arena Hub")
        }
    }
}

@Composable
private fun AsyncVerdictView(round: ActiveMultiplayerRound, mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val opp = round.incomingChallenge

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.5.dp, BentoAccent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(8.dp))
                if (opp == null) {
                    Text("Challenge Ready to Share!", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                    Text(
                        "You scored ${round.correctCount}/${round.questions.size}. Send this code via WhatsApp so classmates play the exact same questions!",
                        style = MaterialTheme.typography.bodySmall,
                        color = BentoSubtext,
                        textAlign = TextAlign.Center
                    )
                } else {
                    val won = round.correctCount > opp.challengerScore
                    val draw = round.correctCount == opp.challengerScore
                    Text(
                        text = when {
                            won -> "Victory Over ${opp.challengerName}!"
                            draw -> "Deadlock Tie with ${opp.challengerName}!"
                            else -> "${opp.challengerName} Holds the Bench"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (won) CorrectGreen else if (draw) WarmAmber else IncorrectRed,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("YOU", style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                            Text("${round.correctCount}/${round.questions.size}", style = MaterialTheme.typography.displayMedium, color = BentoText)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(opp.challengerName.uppercase(), style = MaterialTheme.typography.labelSmall, color = BentoSubtext)
                            Text("${opp.challengerScore}/${opp.questionCount}", style = MaterialTheme.typography.displayMedium, color = BentoText)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BentoBg,
                    border = BorderStroke(1.dp, BentoBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = round.generatedChallengeCode,
                        style = MaterialTheme.typography.labelLarge,
                        color = BentoAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Law School Primus Challenge", round.generatedChallengeCode)
                            copied = true
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (copied) "Copied!" else "Copy Code", color = BentoText)
                    }
                    Button(
                        onClick = { sharePlainText(context, round.generatedShareText) },
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Share WhatsApp")
                    }
                }
            }
        }

        Button(
            onClick = { mpModel.exitArenaFlow() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Done • Return to Arena")
        }
    }
}

@Composable
private fun PassAndPlayHandoffView(round: ActiveMultiplayerRound, mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.5.dp, WarmAmber)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(52.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("${round.player1Name}'s Score Locked!", style = MaterialTheme.typography.headlineSmall, color = BentoText)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Hand the device to ${round.player2Name} to answer the exact same ${round.questions.size} legal scenarios.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BentoSubtext,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = { mpModel.startPassAndPlayPlayer2() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Start ${round.player2Name}'s Turn")
                }
            }
        }
    }
}

@Composable
private fun PassAndPlayVerdictView(round: ActiveMultiplayerRound, mpModel: MultiplayerViewModel) {
    BackHandler { mpModel.exitArenaFlow() }
    val p1 = round.player1Score
    val p2 = round.correctCount
    val winnerText = when {
        p1 > p2 -> "${round.player1Name} Wins the Bench!"
        p2 > p1 -> "${round.player2Name} Wins the Bench!"
        else -> "Honourable Draw!"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.5.dp, CorrectGreen)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(54.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text(winnerText, style = MaterialTheme.typography.headlineSmall, color = BentoText, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(round.player1Name, style = MaterialTheme.typography.labelLarge, color = BentoSubtext)
                        Text("$p1 / ${round.questions.size}", style = MaterialTheme.typography.displayMedium, color = BentoAccent)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(round.player2Name, style = MaterialTheme.typography.labelLarge, color = BentoSubtext)
                        Text("$p2 / ${round.questions.size}", style = MaterialTheme.typography.displayMedium, color = CorrectGreen)
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { mpModel.exitArenaFlow() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save to Leaderboard & Return")
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun sharePlainText(context: Context, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Share Law School Primus Challenge"))
}
