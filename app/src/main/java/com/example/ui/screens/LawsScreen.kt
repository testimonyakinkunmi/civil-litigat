package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EssentialLawItem
import com.example.data.LawsCatalog
import com.example.data.QuizViewModel
import com.example.ui.components.OfflineSafeBannerAd
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun LawsScreen(isOnline: Boolean = false) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }

    val filteredLaws = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        LawsCatalog.essentialLaws.filter { law ->
            val matchesCategory = selectedCategory == "all" || law.courseCategory.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                law.title.lowercase().contains(q) ||
                law.citation.lowercase().contains(q) ||
                law.summary.lowercase().contains(q) ||
                law.portalName.lowercase().contains(q)
            matchesCategory && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("laws_screen"),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Directory Info Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BentoSurface),
                    border = BorderStroke(1.dp, BentoBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(SoftAccent, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = "Nigerian Statutes",
                                tint = BentoAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "10 Essential Nigerian Laws",
                                style = MaterialTheme.typography.titleMedium,
                                color = BentoText
                            )
                            Text(
                                text = "Browse citations offline; tap any statute to open its verified official legal portal in your browser.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                        }
                    }
                }
            }

            // Offline Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search statutes, citations, or sections...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search laws") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("laws_search_input")
                )
            }

            // Subject Category Filter Strip
            item {
                CourseSelectorStrip(
                    selectedCourse = selectedCategory,
                    onSelect = { selectedCategory = it },
                    includeAll = true
                )
            }

            if (filteredLaws.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                            Icon(
                                imageVector = Icons.Default.SearchOff,
                                contentDescription = null,
                                tint = BentoSubtext,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No statutes match \"$searchQuery\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = BentoText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(onClick = {
                                searchQuery = ""
                                selectedCategory = "all"
                            }) {
                                Text("Reset filters")
                            }
                        }
                    }
                }
            } else {
                items(filteredLaws, key = { it.id }) { law ->
                    LawStatuteCard(
                        law = law,
                        onOpenPortal = {
                            LawsCatalog.openOfficialPortal(context, law.portalUrl)
                                .onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            err.message ?: "Unable to open external legal portal."
                                        )
                                    }
                                }
                        }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
        }
        OfflineSafeBannerAd(isOnline = isOnline)
    }
}

@Composable
private fun LawStatuteCard(
    law: EssentialLawItem,
    onOpenPortal: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("law_card_${law.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BentoSurface),
        border = BorderStroke(1.dp, BentoBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(100),
                    color = SoftAccent
                ) {
                    Text(
                        text = QuizViewModel.courseShortName(law.courseCategory).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = BentoAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = law.citation,
                    style = MaterialTheme.typography.labelSmall,
                    color = BentoSubtext,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = law.title,
                style = MaterialTheme.typography.titleMedium,
                color = BentoText
            )

            Text(
                text = law.summary,
                style = MaterialTheme.typography.bodySmall,
                color = BentoSubtext
            )

            HorizontalDivider(color = BentoBorder.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = CorrectGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = law.portalName,
                        style = MaterialTheme.typography.labelSmall,
                        color = BentoSubtext,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onOpenPortal,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("open_law_btn_${law.id}")
                ) {
                    Text("Open Portal", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open external portal",
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
