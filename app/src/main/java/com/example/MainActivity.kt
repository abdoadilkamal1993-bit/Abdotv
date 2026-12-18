package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.AbdotvRepository
import com.example.data.AdPlacement
import com.example.data.Channel
import com.example.data.UiState
import com.example.data.VideoItem
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.ChannelsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.theme.AbdotvTheme
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.AbdotvViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AbdotvTab(
    val routeTag: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("nav_home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    CHANNELS("nav_channels", R.string.nav_channels, Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions),
    REWARDS("nav_rewards", R.string.nav_rewards, Icons.Rounded.CardGiftcard, Icons.Outlined.CardGiftcard),
    ADMIN("nav_admin", R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val darkBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        enableEdgeToEdge(statusBarStyle = darkBarStyle, navigationBarStyle = darkBarStyle)
        setContent {
            AbdotvTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AbdotvRoot()
                }
            }
        }
    }
}

@Composable
private fun AbdotvRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val vm: AbdotvViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        AbdotvViewModel(
                            repository = AbdotvRepository(db),
                            currentUserId = user.uid,
                            currentUserDisplayName = user.displayName ?: "مستخدم Abdotv",
                            currentUserPhotoUrl = user.photoUrl?.toString(),
                        )
                    }
                },
            )
            AbdotvMainShell(viewModel = vm)
        }
    }
}

@Composable
private fun AbdotvMainShell(viewModel: AbdotvViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(AbdotvTab.HOME) }
    var activeVideoId by remember { mutableStateOf<String?>(null) }
    var activeChannelId by remember { mutableStateOf<String?>(null) }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val claimsState by viewModel.rewardClaims.collectAsStateWithLifecycle()
    val myWithdrawalsState by viewModel.myWithdrawals.collectAsStateWithLifecycle()
    val monetizationConfig by viewModel.monetizationConfig.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedVideoIds.collectAsStateWithLifecycle()
    val subscribedIds by viewModel.subscribedChannelIds.collectAsStateWithLifecycle()
    val videosState by viewModel.publicVideos.collectAsStateWithLifecycle()
    val channelsState by viewModel.publicChannels.collectAsStateWithLifecycle()
    val myChannelsState by viewModel.myChannels.collectAsStateWithLifecycle()
    val activeAdsState by viewModel.activeAdSlots.collectAsStateWithLifecycle()
    val adminVideosState by viewModel.adminVideos.collectAsStateWithLifecycle()
    val adminChannelsState by viewModel.adminChannels.collectAsStateWithLifecycle()
    val adminAdsState by viewModel.adminAdSlots.collectAsStateWithLifecycle()
    val adminWithdrawalsState by viewModel.adminWithdrawals.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val busyAction by viewModel.busyAction.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val allPublicVideos = (videosState as? UiState.Success)?.data.orEmpty()
    val allPublicChannels = (channelsState as? UiState.Success)?.data.orEmpty()
    val activeAds = (activeAdsState as? UiState.Success)?.data.orEmpty()
    val selectedVideo: VideoItem? = activeVideoId?.let { id -> allPublicVideos.firstOrNull { it.id == id } }
    val selectedChannel: Channel? = activeChannelId?.let { id -> allPublicChannels.firstOrNull { it.id == id } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AbdotvTab.entries.forEach { tab ->
                            val selected = activeTab == tab && selectedVideo == null && selectedChannel == null
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    activeVideoId = null
                                    activeChannelId = null
                                    activeTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = CrimsonPrimary,
                                    indicatorColor = CrimsonPrimary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(tab.routeTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        AbdotvTab.entries.forEach { tab ->
                            val selected = activeTab == tab && selectedVideo == null && selectedChannel == null
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    activeVideoId = null
                                    activeChannelId = null
                                    activeTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("${tab.routeTag}_rail"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp),
                    ) {
                        when {
                            selectedVideo != null -> {
                                val ownerChannel = allPublicChannels.firstOrNull { it.id == selectedVideo.channelId }
                                val inlineAd = activeAds.firstOrNull { it.placement == AdPlacement.VIDEO_INLINE.key }
                                    ?: activeAds.firstOrNull { it.placement == AdPlacement.HOME_BANNER.key }
                                val preRollAd = activeAds.firstOrNull { it.placement == AdPlacement.PREROLL_VIDEO.key }
                                    ?: activeAds.firstOrNull { it.placement == AdPlacement.REWARDS_TIMER.key }
                                VideoPlayerScreen(
                                    video = selectedVideo,
                                    channel = ownerChannel,
                                    relatedVideos = allPublicVideos.filter { it.id != selectedVideo.id }.take(5),
                                    inlineAd = inlineAd,
                                    preRollAd = preRollAd,
                                    monetizationConfig = monetizationConfig,
                                    isLiked = likedIds.contains(selectedVideo.id),
                                    isSubscribed = subscribedIds.contains(selectedVideo.channelId),
                                    onBack = { activeVideoId = null },
                                    onViewLogged = viewModel::logVideoView,
                                    onToggleLike = viewModel::toggleLike,
                                    onToggleSubscribe = viewModel::toggleSubscribe,
                                    onChannelClick = { ch ->
                                        activeVideoId = null
                                        activeChannelId = ch.id
                                    },
                                    onVideoClick = { v -> activeVideoId = v.id },
                                    onOpenRewards = {
                                        activeVideoId = null
                                        activeTab = AbdotvTab.REWARDS
                                    },
                                    onAdImpression = viewModel::logAdImpressionOnce,
                                    onPreRollCompleted = viewModel::claimPreRollReward,
                                    onVideoWatchRewardEarned = { v, secs -> viewModel.claimVideoWatchReward(v, secs) },
                                )
                            }

                            selectedChannel != null -> {
                                ChannelDetailScreen(
                                    channel = selectedChannel,
                                    videos = allPublicVideos.filter { it.channelId == selectedChannel.id },
                                    likedIds = likedIds,
                                    isSubscribed = subscribedIds.contains(selectedChannel.id),
                                    isOwner = selectedChannel.ownerId == viewModel.currentUserId,
                                    busyAction = busyAction,
                                    onBack = { activeChannelId = null },
                                    onToggleSubscribe = { viewModel.toggleSubscribe(selectedChannel.id) },
                                    onToggleLike = viewModel::toggleLike,
                                    onVideoClick = { v ->
                                        activeChannelId = null
                                        activeVideoId = v.id
                                    },
                                    onPublishVideo = viewModel::publishVideo,
                                )
                            }

                            else -> when (activeTab) {
                                AbdotvTab.HOME -> HomeScreen(
                                    profileState = profileState,
                                    videosState = videosState,
                                    adsState = activeAdsState,
                                    likedIds = likedIds,
                                    selectedCategory = selectedCategory,
                                    searchQuery = searchQuery,
                                    onSelectCategory = viewModel::selectCategory,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onVideoClick = { v -> activeVideoId = v.id },
                                    onToggleLike = viewModel::toggleLike,
                                    onOpenRewards = { activeTab = AbdotvTab.REWARDS },
                                    onOpenChannels = { activeTab = AbdotvTab.CHANNELS },
                                    onAdImpression = viewModel::logAdImpressionOnce,
                                    onSignOutClick = {
                                        signOut(credentialManager, scope)
                                    },
                                )

                                AbdotvTab.CHANNELS -> ChannelsScreen(
                                    myChannelsState = myChannelsState,
                                    publicChannelsState = channelsState,
                                    subscribedChannelIds = subscribedIds,
                                    busyAction = busyAction,
                                    onCreateChannel = viewModel::createChannel,
                                    onUpdateChannel = viewModel::updateChannel,
                                    onPublishVideo = viewModel::publishVideo,
                                    onToggleSubscribe = viewModel::toggleSubscribe,
                                    onChannelClick = { ch -> activeChannelId = ch.id },
                                )

                                AbdotvTab.REWARDS -> RewardsScreen(
                                    profileState = profileState,
                                    adsState = activeAdsState,
                                    claimsState = claimsState,
                                    withdrawalsState = myWithdrawalsState,
                                    monetizationConfig = monetizationConfig,
                                    timerState = timerState,
                                    busyAction = busyAction,
                                    onStartAd = viewModel::startAdTimer,
                                    onStopTimer = viewModel::stopAdTimer,
                                    onClaimReward = viewModel::claimCurrentReward,
                                    onRequestWithdrawal = viewModel::submitWithdrawalRequest,
                                )

                                AbdotvTab.ADMIN -> AdminScreen(
                                    isAdmin = isAdmin,
                                    videosState = adminVideosState,
                                    channelsState = adminChannelsState,
                                    adSlotsState = adminAdsState,
                                    withdrawalsState = adminWithdrawalsState,
                                    monetizationConfig = monetizationConfig,
                                    busyAction = busyAction,
                                    onToggleVideoFeatured = viewModel::toggleVideoFeatured,
                                    onToggleVideoVisibility = viewModel::toggleVideoVisibility,
                                    onDeleteVideo = { v -> viewModel.deleteVideo(v, decrementChannel = v.ownerId == viewModel.currentUserId) },
                                    onToggleChannelVerified = viewModel::toggleChannelVerified,
                                    onDeleteChannel = viewModel::deleteChannel,
                                    onCreateAdSlot = viewModel::createAdSlot,
                                    onToggleAdStatus = viewModel::toggleAdSlotStatus,
                                    onDeleteAdSlot = viewModel::deleteAdSlot,
                                    onSaveMonetizationConfig = viewModel::saveMonetizationConfig,
                                    onReviewWithdrawal = viewModel::reviewWithdrawalRequest,
                                    onSeedDemo = viewModel::seedDemoContent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
