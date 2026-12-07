package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.config.AppConfig
import com.example.services.ReviewAndTelemetryManager
import com.example.ui.theme.*
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Offline-safe Google AdMob Banner container.
 * - Renders AndroidView(AdView) with fillMaxWidth().wrapContentHeight() only when online
 *   so AdView width/viewability measurement succeeds reliably.
 * - Completely removes the composable on offline state or ad load failure (zero blank white boxes).
 */
@Composable
fun OfflineSafeBannerAd(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var adFailed by remember { mutableStateOf(false) }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            ReviewAndTelemetryManager.initAdMobIfOnline(context, true)
            adFailed = false
        } else {
            adFailed = false
        }
    }

    if (!isOnline || adFailed) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(vertical = 4.dp)
            .testTag("admob_banner_slot"),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            factory = { ctx ->
                AdView(ctx).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = AppConfig.ADMOB_BANNER_ID
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            adFailed = false
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            adFailed = true
                        }
                    }
                    try {
                        loadAd(AdRequest.Builder().build())
                    } catch (_: Exception) {
                        adFailed = true
                    }
                }
            },
            onRelease = { adView ->
                try {
                    adView.destroy()
                } catch (_: Exception) {
                    // Safe ignore
                }
            }
        )
    }
}

/**
 * Policy-compliant offline-safe Rewarded Ad card.
 * - Preloads RewardedAd.load(...) automatically whenever Study or Arena opens online.
 * - Only displays the card when rewardedAd != null (ready in memory).
 * - Grants +2 offline Hint Tokens (50/50 eliminator) and preloads the next ad after completion.
 */
@Composable
fun RewardedHintTokenCard(
    isOnline: Boolean,
    currentTokens: Int,
    contextTag: String,
    onRewardEarned: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var rewardedAd by remember { mutableStateOf<RewardedAd?>(null) }
    var isPreloading by remember { mutableStateOf(false) }
    var isShowing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun preloadRewardedAd() {
        if (!isOnline || isPreloading || rewardedAd != null) return
        isPreloading = true
        try {
            ReviewAndTelemetryManager.initAdMobIfOnline(context, true)
            RewardedAd.load(
                context,
                AppConfig.ADMOB_REWARDED_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isPreloading = false
                        rewardedAd = ad
                    }

                    override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                        isPreloading = false
                        rewardedAd = null
                    }
                }
            )
        } catch (_: Exception) {
            isPreloading = false
            rewardedAd = null
        }
    }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            preloadRewardedAd()
        } else {
            rewardedAd = null
            isPreloading = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            rewardedAd?.fullScreenContentCallback = null
        }
    }

    AnimatedVisibility(visible = isOnline && rewardedAd != null) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("rewarded_ad_card_$contextTag"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BentoSurface),
            border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(SoftAmber, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "Hint Tokens",
                                tint = WarmAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Earn +2 Hint Tokens (50/50)",
                                style = MaterialTheme.typography.titleSmall,
                                color = BentoText
                            )
                            Text(
                                text = "Watch a short ad to eliminate 2 wrong options offline during hard drills.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BentoSubtext
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(100),
                        color = SoftAmber
                    ) {
                        Text(
                            text = "$currentTokens left",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmAmber,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = CorrectGreen
                    )
                }

                Button(
                    onClick = {
                        val activity = context.findActivity() ?: return@Button
                        val readyAd = rewardedAd ?: return@Button
                        if (isShowing) return@Button
                        isShowing = true
                        statusMessage = null

                        readyAd.fullScreenContentCallback = object : FullScreenContentCallback() {
                            override fun onAdDismissedFullScreenContent() {
                                rewardedAd = null
                                isShowing = false
                                preloadRewardedAd()
                            }

                            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                                rewardedAd = null
                                isShowing = false
                                statusMessage = "Ad unavailable right now. Your offline study continues uninterrupted."
                                preloadRewardedAd()
                            }
                        }

                        try {
                            readyAd.show(activity) {
                                onRewardEarned(2)
                                statusMessage = "+2 Hint Tokens unlocked for offline drills!"
                            }
                        } catch (_: Exception) {
                            rewardedAd = null
                            isShowing = false
                            statusMessage = "Ad service unavailable offline."
                        }
                    },
                    enabled = !isShowing && rewardedAd != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .testTag("watch_rewarded_ad_btn_$contextTag"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WarmAmber,
                        contentColor = PureWhite
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch Ad for +2 Hint Tokens", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
