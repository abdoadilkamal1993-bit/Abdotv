package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AbdotvRepository
import com.example.data.AdNetwork
import com.example.data.AdPlacement
import com.example.data.AdSlot
import com.example.data.Channel
import com.example.data.MonetizationConfig
import com.example.data.RewardClaim
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VideoCategory
import com.example.data.VideoItem
import com.example.data.WithdrawalMethod
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdTimerState(
    val activeAd: AdSlot? = null,
    val totalSeconds: Int = 15,
    val remainingSeconds: Int = 15,
    val isRunning: Boolean = false,
    val isCompleted: Boolean = false,
    val isClaiming: Boolean = false,
)

class AbdotvViewModel(
    private val repository: AbdotvRepository,
    val currentUserId: String,
    private val currentUserDisplayName: String,
    private val currentUserPhotoUrl: String?,
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(repository.isCurrentUserAdmin())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _selectedCategory = MutableStateFlow(VideoCategory.ALL)
    val selectedCategory: StateFlow<VideoCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _timerState = MutableStateFlow(AdTimerState())
    val timerState: StateFlow<AdTimerState> = _timerState.asStateFlow()

    private val _busyAction = MutableStateFlow(false)
    val busyAction: StateFlow<Boolean> = _busyAction.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var timerJob: Job? = null

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("userProfile")

    val rewardClaims: StateFlow<UiState<List<RewardClaim>>> =
        repository.observeRewardClaims(currentUserId).toUiState("rewardClaims")

    val likedVideoIds: StateFlow<Set<String>> =
        repository.observeLikedVideoIds(currentUserId)
            .catch { error ->
                unwrapAndRethrowIfPureCancellation(error, "likedVideoIds")
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val subscribedChannelIds: StateFlow<Set<String>> =
        repository.observeSubscribedChannelIds(currentUserId)
            .catch { error ->
                unwrapAndRethrowIfPureCancellation(error, "subscribedChannelIds")
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val publicVideos: StateFlow<UiState<List<VideoItem>>> =
        repository.observePublicVideos(currentUserId).toUiState("publicVideos")

    val publicChannels: StateFlow<UiState<List<Channel>>> =
        repository.observePublicChannels(currentUserId).toUiState("publicChannels")

    val myChannels: StateFlow<UiState<List<Channel>>> =
        repository.observeMyChannels(currentUserId).toUiState("myChannels")

    val activeAdSlots: StateFlow<UiState<List<AdSlot>>> =
        repository.observeActiveAdSlots(currentUserId).toUiState("activeAdSlots")

    val monetizationConfig: StateFlow<MonetizationConfig> =
        repository.observeMonetizationConfig(currentUserId)
            .catch { error ->
                unwrapAndRethrowIfPureCancellation(error, "monetizationConfig")
                emit(MonetizationConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MonetizationConfig())

    val myWithdrawals: StateFlow<UiState<List<WithdrawalRequest>>> =
        repository.observeMyWithdrawalRequests(currentUserId).toUiState("myWithdrawals")

    private val _adminVideos = MutableStateFlow<UiState<List<VideoItem>>>(UiState.Loading)
    val adminVideos: StateFlow<UiState<List<VideoItem>>> = _adminVideos.asStateFlow()

    private val _adminChannels = MutableStateFlow<UiState<List<Channel>>>(UiState.Loading)
    val adminChannels: StateFlow<UiState<List<Channel>>> = _adminChannels.asStateFlow()

    private val _adminAdSlots = MutableStateFlow<UiState<List<AdSlot>>>(UiState.Loading)
    val adminAdSlots: StateFlow<UiState<List<AdSlot>>> = _adminAdSlots.asStateFlow()

    private val _adminWithdrawals = MutableStateFlow<UiState<List<WithdrawalRequest>>>(UiState.Loading)
    val adminWithdrawals: StateFlow<UiState<List<WithdrawalRequest>>> = _adminWithdrawals.asStateFlow()

    private var adminCollectorsStarted = false
    private val loggedImpressionSlotIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                userId = currentUserId,
                displayName = currentUserDisplayName,
                photoUrl = currentUserPhotoUrl,
            )
            val adminGranted = repository.checkAdminDocument(currentUserId)
            _isAdmin.value = adminGranted
            if (adminGranted) {
                startAdminStreams()
                repository.seedInitialContentIfEmpty(currentUserId, force = false)
            }
        }
    }

    private fun startAdminStreams() {
        if (adminCollectorsStarted) return
        adminCollectorsStarted = true
        viewModelScope.launch {
            repository.observeAllVideosAdmin(currentUserId).toUiStateFlow("adminVideos").collect {
                _adminVideos.value = it
            }
        }
        viewModelScope.launch {
            repository.observeAllChannelsAdmin(currentUserId).toUiStateFlow("adminChannels").collect {
                _adminChannels.value = it
            }
        }
        viewModelScope.launch {
            repository.observeAllAdSlotsAdmin(currentUserId).toUiStateFlow("adminAdSlots").collect {
                _adminAdSlots.value = it
            }
        }
        viewModelScope.launch {
            repository.observeAllWithdrawalRequestsAdmin(currentUserId).toUiStateFlow("adminWithdrawals").collect {
                _adminWithdrawals.value = it
            }
        }
    }

    fun selectCategory(category: VideoCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun logVideoView(videoId: String) {
        viewModelScope.launch {
            repository.incrementVideoView(videoId)
        }
    }

    fun logAdImpressionOnce(slotId: String) {
        if (slotId.isBlank() || !loggedImpressionSlotIds.add(slotId)) return
        viewModelScope.launch {
            repository.recordAdImpression(slotId)
        }
    }

    fun toggleLike(videoId: String) {
        val liked = likedVideoIds.value.contains(videoId)
        viewModelScope.launch {
            repository.toggleVideoLike(videoId, liked).onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث الإعجاب.")
            }
        }
    }

    fun toggleSubscribe(channelId: String) {
        val subscribed = subscribedChannelIds.value.contains(channelId)
        viewModelScope.launch {
            repository.toggleSubscription(channelId, subscribed)
                .onSuccess {
                    _messages.tryEmit(if (subscribed) "تم إلغاء الاشتراك." else "تم الاشتراك في القناة بنجاح!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث الاشتراك.")
                }
        }
    }

    fun createChannel(
        name: String,
        handle: String,
        bio: String,
        avatarKey: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.createChannel(name, handle, bio, avatarKey)
                .onSuccess {
                    _messages.tryEmit("تم إنشاء قناتك بنجاح!")
                    onSuccess()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر إنشاء القناة.")
                }
            _busyAction.value = false
        }
    }

    fun updateChannel(
        channelId: String,
        name: String,
        handle: String,
        bio: String,
        avatarKey: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.updateChannel(channelId, name, handle, bio, avatarKey)
                .onSuccess {
                    _messages.tryEmit("تم تحديث بيانات القناة.")
                    onSuccess()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر تعديل القناة.")
                }
            _busyAction.value = false
        }
    }

    fun publishVideo(
        channel: Channel,
        title: String,
        description: String,
        category: VideoCategory,
        videoUrl: String,
        thumbnailKey: String,
        durationLabel: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.publishVideo(
                channel = channel,
                title = title,
                description = description,
                category = category,
                videoUrl = videoUrl,
                thumbnailKey = thumbnailKey,
                durationLabel = durationLabel,
            ).onSuccess {
                _messages.tryEmit("تم نشر الفيديو وحفظه في Firebase!")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر رفع الفيديو.")
            }
            _busyAction.value = false
        }
    }

    // --- REWARDS AD TIMER ---

    fun startAdTimer(adSlot: AdSlot) {
        timerJob?.cancel()
        val duration = adSlot.durationSeconds.toInt().coerceIn(5, 120)
        _timerState.value = AdTimerState(
            activeAd = adSlot,
            totalSeconds = duration,
            remainingSeconds = duration,
            isRunning = true,
            isCompleted = false,
            isClaiming = false,
        )
        logAdImpressionOnce(adSlot.id)
        timerJob = viewModelScope.launch {
            var remaining = duration
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _timerState.value = _timerState.value.copy(
                    remainingSeconds = remaining,
                    isRunning = remaining > 0,
                    isCompleted = remaining == 0,
                )
            }
        }
    }

    fun stopAdTimer() {
        timerJob?.cancel()
        timerJob = null
        _timerState.value = _timerState.value.copy(isRunning = false)
    }

    fun claimCurrentReward() {
        val state = _timerState.value
        val ad = state.activeAd ?: return
        if (!state.isCompleted || state.isClaiming) return
        viewModelScope.launch {
            _timerState.value = state.copy(isClaiming = true)
            repository.claimAdReward(ad, sourceType = "ad")
                .onSuccess {
                    _messages.tryEmit("🎉 تمت إضافة +${ad.rewardPoints} نقطة إلى رصيدك!")
                    _timerState.value = AdTimerState()
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر استلام المكافأة.")
                    _timerState.value = state.copy(isClaiming = false)
                }
        }
    }

    fun claimPreRollReward(adSlot: AdSlot) {
        viewModelScope.launch {
            repository.claimAdReward(adSlot, sourceType = "preroll")
                .onSuccess {
                    _messages.tryEmit("🎁 مكافأة إعلان قبل التشغيل: +${adSlot.rewardPoints} نقطة!")
                }
                .onFailure { err ->
                    Log.w(TAG, "Pre-roll reward claim failed", err)
                }
        }
    }

    fun claimVideoWatchReward(video: VideoItem, watchedSeconds: Long, onDone: () -> Unit = {}) {
        val config = monetizationConfig.value
        viewModelScope.launch {
            repository.claimVideoWatchReward(
                video = video,
                rewardPoints = config.rewardPerVideoPoints,
                rewardUsd = config.rewardPerVideoUsd,
                watchedSeconds = watchedSeconds,
            ).onSuccess {
                _messages.tryEmit("🎉 ربحت +${config.rewardPerVideoPoints} نقطة من إكمال الفيديو!")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر احتساب مكافأة الفيديو.")
            }
        }
    }

    fun submitWithdrawalRequest(
        amountUsd: Double,
        method: WithdrawalMethod,
        destination: String,
        onSuccess: () -> Unit = {},
    ) {
        val profile = (userProfile.value as? UiState.Success)?.data
        val balance = profile?.earningsUsd ?: 0.0
        val name = profile?.displayName ?: currentUserDisplayName
        val minUsd = monetizationConfig.value.minWithdrawalUsd
        viewModelScope.launch {
            _busyAction.value = true
            repository.requestWithdrawal(
                userName = name,
                currentBalanceUsd = balance,
                minWithdrawalUsd = minUsd,
                amountUsd = amountUsd,
                method = method,
                destination = destination,
            ).onSuccess {
                _messages.tryEmit("تم إرسال طلب السحب للمراجعة بنجاح!")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر إرسال طلب السحب.")
            }
            _busyAction.value = false
        }
    }

    fun saveMonetizationConfig(config: MonetizationConfig) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.saveMonetizationConfig(config)
                .onSuccess { _messages.tryEmit("تم حفظ إعدادات الأرباح وأكواد الإعلانات في Firebase!") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر حفظ الإعدادات.") }
            _busyAction.value = false
        }
    }

    fun reviewWithdrawalRequest(
        request: WithdrawalRequest,
        newStatus: WithdrawalStatus,
        adminNote: String,
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.reviewWithdrawalRequest(request, newStatus, adminNote)
                .onSuccess {
                    val msg = if (newStatus == WithdrawalStatus.REJECTED) {
                        "تم رفض الطلب وإرجاع الرصيد للمستخدم."
                    } else {
                        "تم تحديث حالة السحب إلى: ${newStatus.labelAr}"
                    }
                    _messages.tryEmit(msg)
                }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث حالة الطلب.") }
            _busyAction.value = false
        }
    }

    // --- ADMIN ACTIONS ---

    fun toggleVideoFeatured(video: VideoItem) {
        viewModelScope.launch {
            repository.setVideoFeatured(video.id, !video.featured)
                .onSuccess {
                    _messages.tryEmit(if (!video.featured) "تم تمييز الفيديو في الرئيسية." else "تم إزالة التمييز.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث حالة الفيديو.")
                }
        }
    }

    fun toggleVideoVisibility(video: VideoItem) {
        val next = if (video.visibility == "public") "hidden" else "public"
        viewModelScope.launch {
            repository.setVideoVisibility(video.id, next)
                .onSuccess {
                    _messages.tryEmit(if (next == "public") "أصبح الفيديو عاماً." else "تم إخفاء الفيديو.")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر تعديل ظهور الفيديو.")
                }
        }
    }

    fun deleteVideo(video: VideoItem, decrementChannel: Boolean) {
        viewModelScope.launch {
            repository.deleteVideo(video.id, video.channelId, decrementChannel)
                .onSuccess { _messages.tryEmit("تم حذف الفيديو نهائياً.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر حذف الفيديو.") }
        }
    }

    fun toggleChannelVerified(channel: Channel) {
        viewModelScope.launch {
            repository.setChannelVerified(channel.id, !channel.verified)
                .onSuccess {
                    _messages.tryEmit(if (!channel.verified) "تم توثيق القناة." else "تم إلغاء توثيق القناة.")
                }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر تحديث التوثيق.") }
        }
    }

    fun deleteChannel(channel: Channel) {
        viewModelScope.launch {
            repository.deleteChannel(channel.id)
                .onSuccess { _messages.tryEmit("تم حذف القناة.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر حذف القناة.") }
        }
    }

    fun createAdSlot(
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
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busyAction.value = true
            repository.createAdSlot(
                title = title,
                sponsor = sponsor,
                ctaText = ctaText,
                targetUrl = targetUrl,
                adNetwork = adNetwork,
                adCode = adCode,
                placement = placement,
                durationSeconds = durationSeconds,
                rewardPoints = rewardPoints,
                rewardUsd = rewardUsd,
            ).onSuccess {
                _messages.tryEmit("تم إضافة مساحة الإعلان بنجاح!")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذر إضافة الإعلان.")
            }
            _busyAction.value = false
        }
    }

    fun toggleAdSlotStatus(slot: AdSlot) {
        viewModelScope.launch {
            repository.toggleAdSlotStatus(slot.id, slot.status)
                .onSuccess {
                    _messages.tryEmit(if (slot.status == "active") "تم إيقاف الإعلان مؤقتاً." else "تم تفعيل الإعلان.")
                }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر تغيير حالة الإعلان.") }
        }
    }

    fun deleteAdSlot(slot: AdSlot) {
        viewModelScope.launch {
            repository.deleteAdSlot(slot.id)
                .onSuccess { _messages.tryEmit("تم حذف مساحة الإعلان.") }
                .onFailure { err -> _messages.tryEmit(err.localizedMessage ?: "تعذر حذف الإعلان.") }
        }
    }

    fun seedDemoContent() {
        viewModelScope.launch {
            _busyAction.value = true
            repository.seedInitialContentIfEmpty(currentUserId, force = true)
                .onSuccess { added ->
                    _messages.tryEmit("تم تحميل $added عنصر تجريبي في Firebase!")
                }
                .onFailure { err ->
                    _messages.tryEmit(err.localizedMessage ?: "تعذر تحميل المحتوى.")
                }
            _busyAction.value = false
        }
    }

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        toUiStateFlow(tag).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading,
        )

    private fun <T> Flow<T>.toUiStateFlow(tag: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing $tag", root)
                emit(UiState.Error(root.localizedMessage ?: "تعذر الاتصال بقاعدة البيانات."))
            }

    private fun unwrapAndRethrowIfPureCancellation(error: Throwable, tag: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing $tag", firestoreError ?: error)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "AbdotvVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
