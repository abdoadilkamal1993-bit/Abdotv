package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdNetwork
import com.example.data.AdPlacement
import com.example.data.AdSlot
import com.example.data.DAILY_ADS_GOAL
import com.example.data.MonetizationConfig
import com.example.data.RewardClaim
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WithdrawalMethod
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.ui.components.AnimatedEarningsBar
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatUsd
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.AdTimerState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun RewardsScreen(
    profileState: UiState<UserProfile?>,
    adsState: UiState<List<AdSlot>>,
    claimsState: UiState<List<RewardClaim>>,
    withdrawalsState: UiState<List<WithdrawalRequest>>,
    monetizationConfig: MonetizationConfig,
    timerState: AdTimerState,
    busyAction: Boolean,
    onStartAd: (AdSlot) -> Unit,
    onStopTimer: () -> Unit,
    onClaimReward: () -> Unit,
    onRequestWithdrawal: (amountUsd: Double, method: WithdrawalMethod, destination: String, onDone: () -> Unit) -> Unit,
) {
    var showWithdrawDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val points = profile?.points ?: 0L
    val earningsUsd = profile?.earningsUsd ?: 0.0
    val adsWatched = profile?.dailyAdsWatched ?: 0L
    val videosRewarded = profile?.videosWatchedRewarded ?: 0L
    val dailyGoalProgress = (adsWatched.toFloat() / DAILY_ADS_GOAL.toFloat()).coerceIn(0f, 1f)

    val activeAds = (adsState as? UiState.Success)?.data.orEmpty()
    val rewardAds = activeAds.filter {
        it.placement == AdPlacement.REWARDS_TIMER.key || it.placement == AdPlacement.PREROLL_VIDEO.key
    }.ifEmpty { activeAds }
    val selectedAd = timerState.activeAd ?: rewardAds.firstOrNull()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()

    val ringTarget = if (timerState.totalSeconds > 0 && timerState.activeAd != null) {
        (timerState.totalSeconds - timerState.remainingSeconds).toFloat() / timerState.totalSeconds.toFloat()
    } else {
        0f
    }
    val ringProgress by animateFloatAsState(
        targetValue = ringTarget.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "timer_ring",
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "المحفظة وشاهد واربح",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        // User Profile & Wallet Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(R.drawable.img_rewards_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.35f,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF0A0D14).copy(alpha = 0.58f),
                                        Color(0xFF0A0D14).copy(alpha = 0.94f),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ChannelAvatar(
                                avatarKey = profile?.photoUrl?.ifBlank { "rewards" } ?: "rewards",
                                name = profile?.displayName ?: "مستخدم Abdotv",
                                size = 48.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.displayName ?: "مستخدم Abdotv",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = "شاهدت $videosRewarded فيديو و $adsWatched إعلان بمكافأة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.rewards_earnings_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmberGold,
                                )
                                Text(
                                    text = formatUsd(earningsUsd),
                                    style = MaterialTheme.typography.displayLarge,
                                    color = Color.White,
                                )
                            }
                            Surface(
                                color = AmberGold.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Stars, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "$points نقطة",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = AmberGold,
                                    )
                                }
                            }
                        }

                        AnimatedEarningsBar(
                            progress = dailyGoalProgress,
                            label = stringResource(R.string.rewards_daily_goal),
                            valueText = "$adsWatched / $DAILY_ADS_GOAL إعلان",
                            accentColor = AmberGold,
                        )

                        Button(
                            onClick = { showWithdrawDialog = true },
                            enabled = earningsUsd >= monetizationConfig.minWithdrawalUsd && !busyAction,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSuccess,
                                contentColor = Color(0xFF002418),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_withdraw_dialog_button"),
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (earningsUsd >= monetizationConfig.minWithdrawalUsd) {
                                    "طلب سحب الأرباح"
                                } else {
                                    "الحد الأدنى للسحب ${formatUsd(monetizationConfig.minWithdrawalUsd)}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }

        // Watch & Earn Ad-Watch Countdown Timer Card
        item {
            if (selectedAd == null) {
                EmptyStatePanel(
                    icon = Icons.Rounded.Timer,
                    title = stringResource(R.string.empty_ads_title),
                    description = stringResource(R.string.empty_ads_desc),
                )
            } else {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (timerState.isCompleted) EmeraldSuccess.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            color = AmberGold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "شاهد واربح 2X • ${AdNetwork.fromKey(selectedAd.adNetwork).labelAr} • +${selectedAd.rewardPoints} نقطة",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = AmberGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }

                        Text(
                            text = selectedAd.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Box(
                            modifier = Modifier.size(148.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 13.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            if (timerState.isCompleted) EmeraldSuccess else CrimsonPrimary,
                                            if (timerState.isCompleted) EmeraldSuccess else AmberGold,
                                            if (timerState.isCompleted) EmeraldSuccess else CrimsonPrimary,
                                        )
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = 360f * ringProgress,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (timerState.isCompleted) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = "مكتمل", tint = EmeraldSuccess, modifier = Modifier.size(42.dp))
                                    Text("جاهز!", style = MaterialTheme.typography.titleMedium, color = EmeraldSuccess)
                                } else {
                                    val displaySec = if (timerState.activeAd != null) timerState.remainingSeconds else selectedAd.durationSeconds.toInt()
                                    Text("${displaySec}ث", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        text = if (timerState.isRunning) "جاري المشاهدة" else "جاهز للبدء",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (timerState.isCompleted) {
                            Button(
                                onClick = onClaimReward,
                                enabled = !timerState.isClaiming,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002418)),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("claim_reward_button"),
                            ) {
                                if (timerState.isClaiming) {
                                    CircularProgressIndicator(color = Color(0xFF002418), strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                } else {
                                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${stringResource(R.string.rewards_claim)} (+${selectedAd.rewardPoints} نقطة)")
                                }
                            }
                        } else if (timerState.isRunning) {
                            OutlinedButton(
                                onClick = onStopTimer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pause_ad_timer_button"),
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("إيقاف المؤقت")
                            }
                        } else {
                            Button(
                                onClick = { onStartAd(selectedAd) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1F1600)),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_ad_timer_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.rewards_start_ad))
                            }
                        }
                    }
                }
            }
        }

        // Withdrawal History
        if (withdrawals.isNotEmpty()) {
            item {
                Text("طلبات السحب الخاصة بك", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            }
            items(withdrawals, key = { it.id }) { req ->
                val statusEnum = WithdrawalStatus.fromKey(req.status)
                val badgeColor = when (statusEnum) {
                    WithdrawalStatus.PAID -> EmeraldSuccess
                    WithdrawalStatus.APPROVED -> CyanAccent
                    WithdrawalStatus.REJECTED -> MaterialTheme.colorScheme.error
                    WithdrawalStatus.PENDING -> AmberGold
                }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${formatUsd(req.amountUsd)} • ${WithdrawalMethod.fromKey(req.method).labelAr}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(req.destination, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (req.adminNote.isNotBlank()) {
                                Text("ملاحظة: ${req.adminNote}", style = MaterialTheme.typography.bodySmall, color = badgeColor)
                            }
                        }
                        Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = statusEnum.labelAr,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // Reward Claims History
        item {
            Text(
                text = stringResource(R.string.rewards_history),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        when (claimsState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AmberGold)
                    }
                }
            }

            is UiState.Error -> {
                item { Text(claimsState.message, color = MaterialTheme.colorScheme.error) }
            }

            is UiState.Success -> {
                if (claimsState.data.isEmpty()) {
                    item {
                        Text(
                            text = "شاهد فيديو كاملاً أو إعلاناً ليظهر سجل أرباحك هنا.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(claimsState.data, key = { it.id }) { claim ->
                        val dateText = claim.createdAt?.toDate()?.let {
                            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(it)
                        } ?: "الآن"
                        val sourceLabel = when (claim.sourceType) {
                            "video" -> "مشاهدة فيديو"
                            "preroll" -> "إعلان قبل التشغيل"
                            else -> "إعلان مكافآت"
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(AmberGold.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (claim.sourceType == "video") Icons.Rounded.Movie else Icons.Rounded.CardGiftcard,
                                        contentDescription = null,
                                        tint = if (claim.sourceType == "video") CyanAccent else AmberGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(claim.adTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$sourceLabel • $dateText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = "+${claim.pointsEarned} (${formatUsd(claim.usdEarned)})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldSuccess,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWithdrawDialog) {
        WithdrawalRequestDialog(
            availableBalance = earningsUsd,
            minAmount = monetizationConfig.minWithdrawalUsd,
            busy = busyAction,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amount, method, dest ->
                onRequestWithdrawal(amount, method, dest) { showWithdrawDialog = false }
            },
        )
    }
}

@Composable
private fun WithdrawalRequestDialog(
    availableBalance: Double,
    minAmount: Double,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amountUsd: Double, method: WithdrawalMethod, destination: String) -> Unit,
) {
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", availableBalance)) }
    var method by remember { mutableStateOf(WithdrawalMethod.VODAFONE_CASH) }
    var destination by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("طلب سحب الأرباح", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "الرصيد المتاح: ${formatUsd(availableBalance)} • الحد الأدنى: ${formatUsd(minAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberGold,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ المطلوب ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_amount_input"),
                )
                Text("وسيلة السحب", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(WithdrawalMethod.entries) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.labelAr) },
                        )
                    }
                }
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("رقم المحفظة / البريد / IBAN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("withdraw_dest_input"),
                )
                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    when {
                        amt < minAmount -> errorText = "الحد الأدنى للسحب هو ${formatUsd(minAmount)}"
                        amt > availableBalance -> errorText = "المبلغ يتجاوز رصيدك المتاح."
                        destination.trim().length < 3 -> errorText = "يرجى إدخال بيانات استلام صحيحة."
                        else -> onSubmit(amt, method, destination)
                    }
                },
                modifier = Modifier.testTag("submit_withdraw_button"),
            ) {
                Text(if (busy) "جاري الإرسال..." else "إرسال الطلب")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
