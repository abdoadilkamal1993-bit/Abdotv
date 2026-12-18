package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdNetwork
import com.example.data.AdPlacement
import com.example.data.AdSlot
import com.example.data.Channel
import com.example.data.MonetizationConfig
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatUsd
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSuccess

@Composable
fun AdminScreen(
    isAdmin: Boolean,
    videosState: UiState<List<VideoItem>>,
    channelsState: UiState<List<Channel>>,
    adSlotsState: UiState<List<AdSlot>>,
    withdrawalsState: UiState<List<WithdrawalRequest>>,
    monetizationConfig: MonetizationConfig,
    busyAction: Boolean,
    onToggleVideoFeatured: (VideoItem) -> Unit,
    onToggleVideoVisibility: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onToggleChannelVerified: (Channel) -> Unit,
    onDeleteChannel: (Channel) -> Unit,
    onCreateAdSlot: (
        title: String,
        sponsor: String,
        ctaText: String,
        targetUrl: String,
        adNetwork: AdNetwork,
        adCode: String,
        placement: AdPlacement,
        durationSeconds: Long,
        rewardPoints: Long,
        rewardUsd: Double,
        onDone: () -> Unit,
    ) -> Unit,
    onToggleAdStatus: (AdSlot) -> Unit,
    onDeleteAdSlot: (AdSlot) -> Unit,
    onSaveMonetizationConfig: (MonetizationConfig) -> Unit,
    onReviewWithdrawal: (WithdrawalRequest, WithdrawalStatus, String) -> Unit,
    onSeedDemo: () -> Unit,
) {
    if (!isAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStatePanel(
                icon = Icons.Rounded.AdminPanelSettings,
                title = stringResource(R.string.admin_restricted_title),
                description = stringResource(R.string.admin_restricted_desc),
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddAdDialog by remember { mutableStateOf(false) }

    val videos = (videosState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val adSlots = (adSlotsState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val totalViews = videos.sumOf { it.viewsCount }
    val pendingWithdrawals = withdrawals.count { it.status == WithdrawalStatus.PENDING.key }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.admin_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OutlinedButton(
                    onClick = onSeedDemo,
                    enabled = !busyAction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("admin_seed_demo_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.admin_seed_demo), maxLines = 1)
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiCard(Icons.Rounded.VideoLibrary, "الفيديوهات", videos.size.toString(), CrimsonPrimary, Modifier.weight(1f))
                    AdminKpiCard(Icons.Rounded.Subscriptions, "القنوات", channels.size.toString(), CyanAccent, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AdminKpiCard(Icons.Rounded.Campaign, "مساحات الإعلانات", adSlots.size.toString(), AmberGold, Modifier.weight(1f))
                    AdminKpiCard(Icons.Rounded.Visibility, "المشاهدات / سحوبات معلقة", "${formatCompactCount(totalViews)} • $pendingWithdrawals", EmeraldSuccess, Modifier.weight(1f))
                }
            }
        }

        // 5-Tab Scrollable Admin Bar
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = CrimsonPrimary,
                edgePadding = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الفيديوهات") }, modifier = Modifier.testTag("admin_tab_videos"))
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("القنوات") }, modifier = Modifier.testTag("admin_tab_channels"))
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("الإعلانات") }, modifier = Modifier.testTag("admin_tab_ads"))
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("الأكواد والربح") }, modifier = Modifier.testTag("admin_tab_monetization"))
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("السحوبات ($pendingWithdrawals)") }, modifier = Modifier.testTag("admin_tab_withdrawals"))
            }
        }

        when (selectedTab) {
            0 -> {
                if (videos.isEmpty()) {
                    item {
                        EmptyStatePanel(Icons.Rounded.VideoLibrary, stringResource(R.string.empty_videos_title), "يمكنك تحميل محتوى بداية أو انتظار رفع الفيديوهات.")
                    }
                } else {
                    items(videos, key = { it.id }) { video ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(video.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${video.channelName} • ${video.viewsCount} مشاهدة • ${video.likesCount} إعجاب", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleVideoFeatured(video) }, modifier = Modifier.testTag("admin_feature_${video.id}")) {
                                    Icon(if (video.featured) Icons.Rounded.Star else Icons.Rounded.StarOutline, "تمييز الفيديو", tint = if (video.featured) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleVideoVisibility(video) }, modifier = Modifier.testTag("admin_visibility_${video.id}")) {
                                    Icon(if (video.visibility == "public") Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "تبديل الظهور", tint = if (video.visibility == "public") CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteVideo(video) }, modifier = Modifier.testTag("admin_delete_video_${video.id}")) {
                                    Icon(Icons.Rounded.Delete, "حذف الفيديو", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (channels.isEmpty()) {
                    item { EmptyStatePanel(Icons.Rounded.Subscriptions, stringResource(R.string.empty_channels_title), "لا توجد قنوات مسجلة بعد.") }
                } else {
                    items(channels, key = { it.id }) { channel ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ChannelAvatar(channel.avatarKey, channel.name, size = 44.dp, verified = channel.verified)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(channel.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${channel.handle} • ${channel.subscriberCount} مشترك • ${channel.videoCount} فيديو", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleChannelVerified(channel) }, modifier = Modifier.testTag("admin_verify_${channel.id}")) {
                                    Icon(Icons.Rounded.Verified, "توثيق القناة", tint = if (channel.verified) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteChannel(channel) }, modifier = Modifier.testTag("admin_delete_channel_${channel.id}")) {
                                    Icon(Icons.Rounded.Delete, "حذف القناة", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    Button(
                        onClick = { showAddAdDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1F1600)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_add_ad_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.admin_add_ad), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
                if (adSlots.isEmpty()) {
                    item { EmptyStatePanel(Icons.Rounded.Campaign, stringResource(R.string.empty_ads_title), stringResource(R.string.empty_ads_desc)) }
                } else {
                    items(adSlots, key = { it.id }) { ad ->
                        val active = ad.status == "active"
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (active) AmberGold.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(color = if (active) EmeraldSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                text = "${AdPlacement.fromKey(ad.placement).labelAr} • ${AdNetwork.fromKey(ad.adNetwork).labelAr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (active) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text("${ad.impressions} ظهور", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(ad.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${ad.sponsor} • ${ad.durationSeconds}ث • +${ad.rewardPoints} نقطة (${formatUsd(ad.rewardUsd)})", style = MaterialTheme.typography.bodySmall, color = AmberGold)
                                }
                                IconButton(onClick = { onToggleAdStatus(ad) }, modifier = Modifier.testTag("admin_toggle_ad_${ad.id}")) {
                                    Icon(if (active) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle, "تبديل حالة الإعلان", tint = if (active) AmberGold else EmeraldSuccess)
                                }
                                IconButton(onClick = { onDeleteAdSlot(ad) }, modifier = Modifier.testTag("admin_delete_ad_${ad.id}")) {
                                    Icon(Icons.Rounded.Delete, "حذف الإعلان", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    AdminMonetizationSettingsCard(
                        config = monetizationConfig,
                        busy = busyAction,
                        onSaveConfig = onSaveMonetizationConfig,
                    )
                }
            }

            4 -> {
                if (withdrawals.isEmpty()) {
                    item { AdminWithdrawalsEmptyState() }
                } else {
                    items(withdrawals, key = { it.id }) { req ->
                        AdminWithdrawalCard(
                            request = req,
                            busy = busyAction,
                            onReview = onReviewWithdrawal,
                        )
                    }
                }
            }
        }
    }

    if (showAddAdDialog) {
        AddAdSlotDialog(
            busy = busyAction,
            onDismiss = { showAddAdDialog = false },
            onCreate = { title, sponsor, cta, url, network, adCode, placement, duration, points, usd ->
                onCreateAdSlot(title, sponsor, cta, url, network, adCode, placement, duration, points, usd) {
                    showAddAdDialog = false
                }
            },
        )
    }
}

@Composable
private fun AdminKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AddAdSlotDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        sponsor: String,
        ctaText: String,
        targetUrl: String,
        adNetwork: AdNetwork,
        adCode: String,
        placement: AdPlacement,
        durationSeconds: Long,
        rewardPoints: Long,
        rewardUsd: Double,
    ) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf("") }
    var ctaText by remember { mutableStateOf("استكشف الآن") }
    var targetUrl by remember { mutableStateOf("") }
    var adNetwork by remember { mutableStateOf(AdNetwork.ADSENSE) }
    var adCode by remember { mutableStateOf("") }
    var placement by remember { mutableStateOf(AdPlacement.PREROLL_VIDEO) }
    var durationText by remember { mutableStateOf("15") }
    var pointsText by remember { mutableStateOf("50") }
    var usdText by remember { mutableStateOf("0.05") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.admin_add_ad), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الإعلان") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("ad_title_input"))
                OutlinedTextField(value = sponsor, onValueChange = { sponsor = it }, label = { Text("اسم المعلن") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("ad_sponsor_input"))
                OutlinedTextField(value = ctaText, onValueChange = { ctaText = it }, label = { Text("نص الزر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("الشبكة الإعلانية", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AdNetwork.entries) { net ->
                        FilterChip(selected = adNetwork == net, onClick = { adNetwork = net }, label = { Text(net.labelAr) })
                    }
                }
                Text("مكان الظهور", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AdPlacement.entries) { p ->
                        FilterChip(selected = placement == p, onClick = { placement = p }, label = { Text(p.labelAr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = durationText, onValueChange = { durationText = it }, label = { Text("المدة (ث)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = pointsText, onValueChange = { pointsText = it }, label = { Text("النقاط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = usdText, onValueChange = { usdText = it }, label = { Text("قيمة المكافأة ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adCode, onValueChange = { adCode = it }, label = { Text("كود الإعلان (اختياري)") }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = targetUrl, onValueChange = { targetUrl = it }, label = { Text("رابط اختياري (HTTPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val dur = durationText.toLongOrNull() ?: 15L
                    val pts = pointsText.toLongOrNull() ?: 50L
                    val usd = usdText.toDoubleOrNull() ?: 0.05
                    if (title.trim().length < 2 || sponsor.trim().length < 2) {
                        errorText = "يرجى إدخال عنوان الإعلان واسم المعلن."
                    } else {
                        onCreate(title, sponsor, ctaText, targetUrl, adNetwork, adCode, placement, dur, pts, usd)
                    }
                },
                modifier = Modifier.testTag("save_ad_slot_button"),
            ) {
                Text(if (busy) "جاري الإضافة..." else "إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}
