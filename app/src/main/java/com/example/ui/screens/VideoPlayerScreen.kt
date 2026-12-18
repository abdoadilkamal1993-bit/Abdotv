package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.AdNetwork
import com.example.data.AdSlot
import com.example.data.Channel
import com.example.data.MonetizationConfig
import com.example.data.VideoCategory
import com.example.data.VideoItem
import com.example.ui.components.AbdotvThumbnailImage
import com.example.ui.components.AdSlotBannerCard
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatUsd
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.delay

@Composable
fun VideoPlayerScreen(
    video: VideoItem,
    channel: Channel?,
    relatedVideos: List<VideoItem>,
    inlineAd: AdSlot?,
    preRollAd: AdSlot?,
    monetizationConfig: MonetizationConfig,
    isLiked: Boolean,
    isSubscribed: Boolean,
    onBack: () -> Unit,
    onViewLogged: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onChannelClick: (Channel) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOpenRewards: () -> Unit,
    onAdImpression: (String) -> Unit,
    onPreRollCompleted: (AdSlot) -> Unit,
    onVideoWatchRewardEarned: (VideoItem, Long) -> Unit,
) {
    BackHandler(onBack = onBack)

    // Mandatory 15s Pre-roll Ad State
    val showPreRollInitially = monetizationConfig.preRollMandatory && preRollAd != null
    var preRollActive by remember(video.id) { mutableStateOf(showPreRollInitially) }
    val preRollDuration = remember(video.id, monetizationConfig.preRollDurationSeconds, preRollAd?.durationSeconds) {
        (preRollAd?.durationSeconds ?: monetizationConfig.preRollDurationSeconds).toInt().coerceIn(5, 60)
    }
    var preRollRemaining by remember(video.id) { mutableIntStateOf(preRollDuration) }
    var preRollRewardSent by remember(video.id) { mutableStateOf(false) }

    // Smart Watch-to-Earn Progress State (counts only real active playback seconds)
    val requiredWatchSeconds = remember(video.id, video.durationLabel) {
        parseRequiredWatchSeconds(video.durationLabel)
    }
    var activeWatchedSeconds by remember(video.id) { mutableIntStateOf(0) }
    var videoRewardClaimed by remember(video.id) { mutableStateOf(false) }
    var isVideoPlaying by remember(video.id) { mutableStateOf(!showPreRollInitially) }

    val hasPlayableUri = remember(video.videoUrl) {
        val url = video.videoUrl.trim()
        url.startsWith("http://") || url.startsWith("https://") || url.startsWith("content://")
    }

    LaunchedEffect(video.id) {
        onViewLogged(video.id)
    }

    LaunchedEffect(inlineAd?.id) {
        inlineAd?.id?.let(onAdImpression)
    }

    // Run mandatory pre-roll countdown
    LaunchedEffect(video.id, preRollActive) {
        if (preRollActive && preRollAd != null) {
            onAdImpression(preRollAd.id)
            while (preRollRemaining > 0) {
                delay(1000L)
                preRollRemaining--
            }
            if (!preRollRewardSent) {
                preRollRewardSent = true
                onPreRollCompleted(preRollAd)
            }
        }
    }

    // Smart Watch Timer (ticks strictly while playing and NOT in pre-roll!)
    LaunchedEffect(video.id, preRollActive, isVideoPlaying, videoRewardClaimed) {
        if (!preRollActive && isVideoPlaying && !videoRewardClaimed) {
            while (activeWatchedSeconds < requiredWatchSeconds && isVideoPlaying && !preRollActive) {
                delay(1000L)
                activeWatchedSeconds++
            }
            if (activeWatchedSeconds >= requiredWatchSeconds && !videoRewardClaimed) {
                videoRewardClaimed = true
                onVideoWatchRewardEarned(video, requiredWatchSeconds.toLong())
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("player_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        text = VideoCategory.fromKey(video.category).labelAr,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!preRollActive) {
                    Surface(
                        color = if (videoRewardClaimed) EmeraldSuccess.copy(alpha = 0.18f) else AmberGold.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text(
                            text = if (videoRewardClaimed) "✓ تم كسب +${monetizationConfig.rewardPerVideoPoints}"
                            else "+${monetizationConfig.rewardPerVideoPoints} نقطة عند الإكمال",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (videoRewardClaimed) EmeraldSuccess else AmberGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Video Player OR Mandatory 15s Pre-Roll Video Ad Overlay
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
            ) {
                if (preRollActive && preRollAd != null) {
                    MandatoryPreRollAdOverlay(
                        adSlot = preRollAd,
                        totalSeconds = preRollDuration,
                        remainingSeconds = preRollRemaining,
                        onSkipToVideo = {
                            preRollActive = false
                            isVideoPlaying = true
                        },
                    )
                } else if (hasPlayableUri) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.parse(video.videoUrl))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    isVideoPlaying = true
                                    start()
                                }
                                setOnCompletionListener {
                                    isVideoPlaying = false
                                }
                            }
                        },
                        update = { vv ->
                            vv.tag = video.videoUrl
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val infinite = rememberInfiniteTransition(label = "preview_bar")
                    val simulatedProgress by infinite.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 18000, easing = LinearEasing)
                        ),
                        label = "sim_progress",
                    )
                    AbdotvThumbnailImage(
                        thumbnailKey = video.thumbnailKey,
                        contentDescription = video.title,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.2f),
                                    1f to Color.Black.copy(alpha = 0.72f),
                                )
                            )
                            .clickable { isVideoPlaying = !isVideoPlaying },
                    )
                    IconButton(
                        onClick = { isVideoPlaying = !isVideoPlaying },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(CrimsonPrimary.copy(alpha = 0.9f))
                            .testTag("preview_play_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (isVideoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isVideoPlaying) "إيقاف مؤقت" else "تشغيل",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = CrimsonPrimary.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = if (isVideoPlaying) "جاري التشغيل • يحتسب الربح" else "متوقف مؤقتاً • العداد متوقف",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = video.durationLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (isVideoPlaying) simulatedProgress else (activeWatchedSeconds.toFloat() / requiredWatchSeconds.toFloat()) },
                            color = CrimsonPrimary,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }
            }
        }

        // Smart Watch-to-Earn Progress Bar Card
        item {
            SmartWatchProgressCard(
                watchedSeconds = activeWatchedSeconds,
                requiredSeconds = requiredWatchSeconds,
                isPlaying = isVideoPlaying && !preRollActive,
                rewardClaimed = videoRewardClaimed,
                rewardPoints = monetizationConfig.rewardPerVideoPoints,
                rewardUsd = monetizationConfig.rewardPerVideoUsd,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Video Metadata & Actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${formatCompactCount(video.viewsCount)} ${stringResource(R.string.views_suffix)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${formatCompactCount(video.likesCount)} ${stringResource(R.string.likes_suffix)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onToggleLike(video.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiked) CrimsonPrimary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isLiked) Color.White else MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("player_like_button"),
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isLiked) "أعجبني" else "إعجاب")
                    }

                    OutlinedButton(
                        onClick = { onToggleSubscribe(video.channelId) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSubscribed) CyanAccent else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("player_subscribe_button"),
                    ) {
                        if (isSubscribed) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = stringResource(if (isSubscribed) R.string.subscribed else R.string.subscribe),
                            color = if (isSubscribed) CyanAccent else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (video.description.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = video.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }

        // Banner Ad below the player (Dual Ad System)
        if (inlineAd != null) {
            item {
                AdSlotBannerCard(
                    adSlot = inlineAd,
                    onActionClick = onOpenRewards,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // Channel Card
        if (channel != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onChannelClick(channel) }
                        .testTag("player_channel_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ChannelAvatar(
                            avatarKey = channel.avatarKey,
                            name = channel.name,
                            size = 48.dp,
                            verified = channel.verified,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${channel.handle} • ${formatCompactCount(channel.subscriberCount)} ${stringResource(R.string.subscribers_suffix)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "عرض القناة",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CrimsonPrimary,
                        )
                    }
                }
            }
        }

        if (relatedVideos.isNotEmpty()) {
            item {
                Text(
                    text = "فيديوهات مقترحة",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            items(relatedVideos, key = { it.id }) { related ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onVideoClick(related) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        ) {
                            AbdotvThumbnailImage(
                                thumbnailKey = related.thumbnailKey,
                                contentDescription = related.title,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = related.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${related.channelName} • ${formatCompactCount(related.viewsCount)} ${stringResource(R.string.views_suffix)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MandatoryPreRollAdOverlay(
    adSlot: AdSlot,
    totalSeconds: Int,
    remainingSeconds: Int,
    onSkipToVideo: () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "preroll_progress",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A0B14), Color(0xFF0A0D14), Color(0xFF1E1706))
                )
            )
            .padding(16.dp)
            .testTag("preroll_ad_overlay"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = AmberGold.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                    Text(
                        text = "إعلان قبل التشغيل • ${AdNetwork.fromKey(adSlot.adNetwork).labelAr}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AmberGold,
                    )
                }
            }
            Text(
                text = "+${adSlot.rewardPoints} نقطة (${formatUsd(adSlot.rewardUsd)})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = EmeraldSuccess,
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = if (remainingSeconds == 0) EmeraldSuccess else AmberGold,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = if (remainingSeconds == 0) "✓" else "${remainingSeconds}ث",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (remainingSeconds == 0) EmeraldSuccess else Color.White,
                )
            }
            Text(
                text = adSlot.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = adSlot.sponsor,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(
                progress = { progress },
                color = AmberGold,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onSkipToVideo,
                enabled = remainingSeconds == 0,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldSuccess,
                    contentColor = Color(0xFF002418),
                    disabledContainerColor = Color.White.copy(alpha = 0.14f),
                    disabledContentColor = Color.White.copy(alpha = 0.65f),
                ),
                modifier = Modifier.testTag("preroll_continue_button"),
            ) {
                if (remainingSeconds > 0) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("انتظر ${remainingSeconds}ث", style = MaterialTheme.typography.labelSmall)
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تشغيل الفيديو", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
private fun SmartWatchProgressCard(
    watchedSeconds: Int,
    requiredSeconds: Int,
    isPlaying: Boolean,
    rewardClaimed: Boolean,
    rewardPoints: Long,
    rewardUsd: Double,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = (watchedSeconds.toFloat() / requiredSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "watch_reward_progress",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_watch_progress_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            when {
                rewardClaimed -> EmeraldSuccess.copy(alpha = 0.55f)
                isPlaying -> AmberGold.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (rewardClaimed) Icons.Rounded.CheckCircle else Icons.Rounded.Stars,
                        contentDescription = null,
                        tint = if (rewardClaimed) EmeraldSuccess else AmberGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = when {
                            rewardClaimed -> "تم إضافة مكافأة المشاهدة إلى محفظتك!"
                            isPlaying -> "مؤقت الربح الذكي نشط"
                            else -> "المؤقت متوقف — شغّل الفيديو لمتابعة الربح"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = if (rewardClaimed) EmeraldSuccess else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = if (rewardClaimed) "+$rewardPoints" else "$watchedSeconds/${requiredSeconds}ث",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (rewardClaimed) EmeraldSuccess else AmberGold,
                )
            }
            LinearProgressIndicator(
                progress = { if (rewardClaimed) 1f else progress },
                color = if (rewardClaimed) EmeraldSuccess else AmberGold,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Text(
                text = "المكافأة عند الإكمال: +$rewardPoints نقطة (${formatUsd(rewardUsd)}) • يحتسب وقت المشاهدة الفعلي فقط",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun parseRequiredWatchSeconds(durationLabel: String): Int {
    val parts = durationLabel.trim().split(":")
    val total = if (parts.size == 2) {
        val m = parts[0].toIntOrNull() ?: 0
        val s = parts[1].toIntOrNull() ?: 0
        m * 60 + s
    } else {
        20
    }
    // Fair anti-skip watch verification threshold: 15s minimum, 25s max for responsive UX
    return total.coerceIn(15, 25)
}
