package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class AbdotvRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل تنفيذ العملية.")

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email == ADMIN_BOOTSTRAP_EMAIL
    }

    suspend fun checkAdminDocument(userId: String): Boolean {
        if (isCurrentUserAdmin()) return true
        return try {
            val snap = db.collection("admins").document(userId).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    // --- USER PROFILE & WALLET ---

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        photoUrl: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير المستخدم المسجل." }
            val ref = db.collection("users").document(userId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val cleanName = displayName.trim().ifBlank { "مستخدم Abdotv" }.take(80)
                val payload = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "displayName" to cleanName,
                    "points" to 0L,
                    "earningsUsd" to 0.0,
                    "dailyAdsWatched" to 0L,
                    "videosWatchedRewarded" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val cleanPhoto = photoUrl?.trim().orEmpty().take(500)
                if (cleanPhoto.isNotEmpty()) {
                    payload["photoUrl"] = cleanPhoto
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeRewardClaims(userId: String): Flow<List<RewardClaim>> = flow {
        val path = "users/$userId/reward_claims"
        emitAll(
            db.collection("users").document(userId).collection("reward_claims")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        RewardClaim::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeLikedVideoIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/liked_videos"
        emitAll(
            db.collection("users").document(userId).collection("liked_videos")
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.id }.toSet()
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeSubscribedChannelIds(userId: String): Flow<Set<String>> = flow {
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snap ->
                    snap.documents.map { it.id }.toSet()
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    // --- CHANNELS ---

    fun observePublicChannels(currentUserId: String): Flow<List<Channel>> = flow {
        val path = "channels"
        emitAll(
            db.collection("channels")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Channel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.subscriberCount }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeAllChannelsAdmin(currentUserId: String): Flow<List<Channel>> = flow {
        val path = "channels"
        emitAll(
            db.collection("channels")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Channel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeMyChannels(userId: String): Flow<List<Channel>> = flow {
        val path = "channels"
        emitAll(
            db.collection("channels")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Channel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    suspend fun createChannel(
        name: String,
        handle: String,
        bio: String,
        avatarKey: String,
    ): Result<String> {
        var path = "channels"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
            val cleanBio = bio.trim().take(400)
            val cleanAvatar = avatarKey.trim().ifBlank { "cinema" }.take(500)
            require(cleanName.length in 2..80) { "اسم القناة يجب أن يكون بين حرفين و80 حرفاً." }
            require(cleanHandle.length in 2..40) { "معرف القناة يجب أن يكون بين حرفين و40 حرفاً." }

            val docRef = db.collection("channels").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "handle" to cleanHandle,
                "bio" to cleanBio,
                "avatarKey" to cleanAvatar,
                "subscriberCount" to 0L,
                "videoCount" to 0L,
                "verified" to false,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateChannel(
        channelId: String,
        name: String,
        handle: String,
        bio: String,
        avatarKey: String,
    ): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            requireUserId()
            require(channelId.isNotBlank()) { "معرف القناة غير صالح." }
            val cleanName = name.trim()
            val cleanHandle = handle.trim().let { if (it.startsWith("@")) it else "@$it" }
            require(cleanName.length in 2..80) { "اسم القناة يجب أن يكون بين حرفين و80 حرفاً." }
            require(cleanHandle.length in 2..40) { "معرف القناة يجب أن يكون بين حرفين و40 حرفاً." }
            db.collection("channels").document(channelId).update(
                mapOf(
                    "name" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to bio.trim().take(400),
                    "avatarKey" to avatarKey.trim().ifBlank { "cinema" }.take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleSubscription(channelId: String, isCurrentlySubscribed: Boolean): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            val uid = requireUserId()
            require(channelId.isNotBlank()) { "معرف القناة غير صالح." }
            val subRef = db.collection("users").document(uid)
                .collection("subscriptions").document(channelId)
            val channelRef = db.collection("channels").document(channelId)

            val batch = db.batch()
            if (isCurrentlySubscribed) {
                batch.delete(subRef)
                batch.update(
                    channelRef,
                    mapOf(
                        "subscriberCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    subRef,
                    mapOf(
                        "channelId" to channelId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    channelRef,
                    mapOf(
                        "subscriberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setChannelVerified(channelId: String, verified: Boolean): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            requireUserId()
            db.collection("channels").document(channelId).update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChannel(channelId: String): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            requireUserId()
            db.collection("channels").document(channelId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VIDEOS ---

    fun observePublicVideos(currentUserId: String): Flow<List<VideoItem>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeAllVideosAdmin(currentUserId: String): Flow<List<VideoItem>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    suspend fun publishVideo(
        channel: Channel,
        title: String,
        description: String,
        category: VideoCategory,
        videoUrl: String,
        thumbnailKey: String,
        durationLabel: String,
    ): Result<String> {
        var path = "videos"
        return try {
            val uid = requireUserId()
            require(channel.id.isNotBlank()) { "يرجى اختيار أو إنشاء قناة أولاً." }
            val cleanTitle = title.trim()
            require(cleanTitle.length in 2..120) { "عنوان الفيديو يجب أن يكون بين حرفين و120 حرفاً." }
            val cleanDuration = durationLabel.trim().ifBlank { "05:00" }.take(20)
            val safeCategory = if (category == VideoCategory.ALL) VideoCategory.ENTERTAINMENT else category

            val videoRef = db.collection("videos").document()
            val channelRef = db.collection("channels").document(channel.id)
            path = videoRef.path

            val payload = mapOf(
                "ownerId" to uid,
                "channelId" to channel.id,
                "channelName" to channel.name.trim().take(80),
                "title" to cleanTitle,
                "description" to description.trim().take(1000),
                "category" to safeCategory.key,
                "videoUrl" to videoUrl.trim().take(1000),
                "thumbnailKey" to thumbnailKey.trim().ifBlank { safeCategory.key }.take(1000),
                "durationLabel" to cleanDuration,
                "viewsCount" to 0L,
                "likesCount" to 0L,
                "featured" to false,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(videoRef, payload)
            batch.update(
                channelRef,
                mapOf(
                    "videoCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(videoRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementVideoView(videoId: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            require(videoId.isNotBlank())
            db.collection("videos").document(videoId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleVideoLike(videoId: String, isCurrentlyLiked: Boolean): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            val uid = requireUserId()
            require(videoId.isNotBlank())
            val likeRef = db.collection("users").document(uid)
                .collection("liked_videos").document(videoId)
            val videoRef = db.collection("videos").document(videoId)

            val batch = db.batch()
            if (isCurrentlyLiked) {
                batch.delete(likeRef)
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "videoId" to videoId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setVideoFeatured(videoId: String, featured: Boolean): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "featured" to featured,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setVideoVisibility(videoId: String, visibility: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "visibility" to visibility,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String, channelId: String?, decrementChannel: Boolean): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("videos").document(videoId))
            if (decrementChannel && !channelId.isNullOrBlank()) {
                batch.update(
                    db.collection("channels").document(channelId),
                    mapOf(
                        "videoCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AD SLOTS & REWARDS ---

    fun observeActiveAdSlots(currentUserId: String): Flow<List<AdSlot>> = flow {
        val path = "ad_slots"
        emitAll(
            db.collection("ad_slots")
                .whereEqualTo("status", "active")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AdSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    fun observeAllAdSlotsAdmin(currentUserId: String): Flow<List<AdSlot>> = flow {
        val path = "ad_slots"
        emitAll(
            db.collection("ad_slots")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AdSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    suspend fun createAdSlot(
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
    ): Result<String> {
        var path = "ad_slots"
        return try {
            requireUserId()
            val cleanTitle = title.trim()
            val cleanSponsor = sponsor.trim()
            val cleanCta = ctaText.trim().ifBlank { "استكشف الآن" }.take(40)
            require(cleanTitle.length in 2..120) { "عنوان الإعلان يجب أن يكون بين حرفين و120 حرفاً." }
            require(cleanSponsor.length in 2..80) { "اسم المعلن يجب أن يكون بين حرفين و80 حرفاً." }
            val safeDuration = durationSeconds.coerceIn(5L, 120L)
            val safePoints = rewardPoints.coerceIn(1L, 500L)
            val safeUsd = ((rewardUsd.coerceIn(0.0, 1.0)) * 1000.0).roundToLong() / 1000.0

            val docRef = db.collection("ad_slots").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "sponsor" to cleanSponsor,
                    "ctaText" to cleanCta,
                    "targetUrl" to sanitizeExternalUrl(targetUrl),
                    "adNetwork" to adNetwork.key,
                    "adCode" to adCode.trim().take(4000),
                    "placement" to placement.key,
                    "durationSeconds" to safeDuration,
                    "rewardPoints" to safePoints,
                    "rewardUsd" to safeUsd,
                    "impressions" to 0L,
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAdSlotStatus(slotId: String, currentStatus: String): Result<Unit> {
        val path = "ad_slots/$slotId"
        return try {
            requireUserId()
            val next = if (currentStatus == "active") "paused" else "active"
            db.collection("ad_slots").document(slotId).update(
                mapOf(
                    "status" to next,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAdSlot(slotId: String): Result<Unit> {
        val path = "ad_slots/$slotId"
        return try {
            requireUserId()
            db.collection("ad_slots").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAdImpression(slotId: String): Result<Unit> {
        val path = "ad_slots/$slotId"
        return try {
            requireUserId()
            db.collection("ad_slots").document(slotId).update(
                mapOf(
                    "impressions" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun claimAdReward(adSlot: AdSlot, sourceType: String = "ad"): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(adSlot.id.isNotBlank()) { "مساحة الإعلان غير صالحة." }
            val userRef = db.collection("users").document(uid)
            val claimRef = userRef.collection("reward_claims").document()
            path = claimRef.path

            val safePoints = adSlot.rewardPoints.coerceIn(1L, 500L)
            val safeUsd = ((adSlot.rewardUsd.coerceIn(0.0, 1.0)) * 1000.0).roundToLong() / 1000.0
            val safeDuration = adSlot.durationSeconds.coerceIn(5L, 600L)
            val safeSource = if (sourceType == "preroll") "preroll" else "ad"

            val batch = db.batch()
            batch.set(
                claimRef,
                mapOf(
                    "adSlotId" to adSlot.id,
                    "adTitle" to adSlot.title.take(120).ifBlank { "إعلان Abdotv" },
                    "sourceType" to safeSource,
                    "pointsEarned" to safePoints,
                    "usdEarned" to safeUsd,
                    "durationSeconds" to safeDuration,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "points" to FieldValue.increment(safePoints),
                    "earningsUsd" to FieldValue.increment(safeUsd),
                    "dailyAdsWatched" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimVideoWatchReward(
        video: VideoItem,
        rewardPoints: Long,
        rewardUsd: Double,
        watchedSeconds: Long,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(video.id.isNotBlank()) { "معرف الفيديو غير صالح." }
            val userRef = db.collection("users").document(uid)
            val claimRef = userRef.collection("reward_claims").document()
            path = claimRef.path

            val safePoints = rewardPoints.coerceIn(1L, 500L)
            val safeUsd = ((rewardUsd.coerceIn(0.0, 1.0)) * 1000.0).roundToLong() / 1000.0
            val safeDuration = watchedSeconds.coerceIn(5L, 600L)

            val batch = db.batch()
            batch.set(
                claimRef,
                mapOf(
                    "adSlotId" to video.id,
                    "adTitle" to video.title.take(120).ifBlank { "فيديو Abdotv" },
                    "sourceType" to "video",
                    "pointsEarned" to safePoints,
                    "usdEarned" to safeUsd,
                    "durationSeconds" to safeDuration,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "points" to FieldValue.increment(safePoints),
                    "earningsUsd" to FieldValue.increment(safeUsd),
                    "videosWatchedRewarded" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MONETIZATION CONFIG (ADMIN) ---

    fun observeMonetizationConfig(currentUserId: String): Flow<MonetizationConfig> = flow {
        val path = "monetization_config/global"
        emitAll(
            db.collection("monetization_config").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        MonetizationConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: MonetizationConfig()
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, currentUserId) }
        )
    }

    suspend fun saveMonetizationConfig(config: MonetizationConfig): Result<Unit> {
        val path = "monetization_config/global"
        return try {
            requireUserId()
            val payload = mapOf(
                "rewardPerVideoPoints" to config.rewardPerVideoPoints.coerceIn(1L, 500L),
                "rewardPerVideoUsd" to ((config.rewardPerVideoUsd.coerceIn(0.0, 1.0)) * 1000.0).roundToLong() / 1000.0,
                "rewardPerAdPoints" to config.rewardPerAdPoints.coerceIn(1L, 500L),
                "rewardPerAdUsd" to ((config.rewardPerAdUsd.coerceIn(0.0, 1.0)) * 1000.0).roundToLong() / 1000.0,
                "preRollDurationSeconds" to config.preRollDurationSeconds.coerceIn(5L, 60L),
                "preRollMandatory" to config.preRollMandatory,
                "minWithdrawalUsd" to ((config.minWithdrawalUsd.coerceIn(0.1, 100.0)) * 100.0).roundToLong() / 100.0,
                "adsensePublisherId" to config.adsensePublisherId.trim().take(120),
                "adsenseBannerCode" to config.adsenseBannerCode.trim().take(4000),
                "adsterraBannerCode" to config.adsterraBannerCode.trim().take(4000),
                "adsterraPrerollCode" to config.adsterraPrerollCode.trim().take(4000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("monetization_config").document("global").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- WITHDRAWAL REQUESTS ---

    fun observeMyWithdrawalRequests(userId: String): Flow<List<WithdrawalRequest>> = flow {
        val path = "withdrawal_requests"
        emitAll(
            db.collection("withdrawal_requests")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WithdrawalRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeAllWithdrawalRequestsAdmin(currentUserId: String): Flow<List<WithdrawalRequest>> = flow {
        val path = "withdrawal_requests"
        emitAll(
            db.collection("withdrawal_requests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        WithdrawalRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, currentUserId) }
        )
    }

    suspend fun requestWithdrawal(
        userName: String,
        currentBalanceUsd: Double,
        minWithdrawalUsd: Double,
        amountUsd: Double,
        method: WithdrawalMethod,
        destination: String,
    ): Result<Unit> {
        var path = "withdrawal_requests"
        return try {
            val uid = requireUserId()
            val cleanAmount = ((amountUsd) * 100.0).roundToLong() / 100.0
            val cleanDest = destination.trim().take(120)
            require(cleanAmount >= minWithdrawalUsd) {
                "الحد الأدنى للسحب هو ${String.format(java.util.Locale.US, "$%.2f", minWithdrawalUsd)}"
            }
            require(cleanAmount <= currentBalanceUsd + 0.0001) { "رصيدك الحالي غير كافٍ لهذا المبلغ." }
            require(cleanAmount in 0.1..1000.0) { "المبلغ المطلوب خارج الحدود المسموحة." }
            require(cleanDest.length >= 3) { "يرجى إدخال بيانات استلام صحيحة." }

            val reqRef = db.collection("withdrawal_requests").document()
            val userRef = db.collection("users").document(uid)
            path = reqRef.path

            val batch = db.batch()
            batch.set(
                reqRef,
                mapOf(
                    "ownerId" to uid,
                    "userName" to userName.trim().ifBlank { "مستخدم Abdotv" }.take(80),
                    "amountUsd" to cleanAmount,
                    "method" to method.key,
                    "destination" to cleanDest,
                    "status" to WithdrawalStatus.PENDING.key,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "earningsUsd" to FieldValue.increment(-cleanAmount),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewWithdrawalRequest(
        request: WithdrawalRequest,
        newStatus: WithdrawalStatus,
        adminNote: String,
    ): Result<Unit> {
        val path = "withdrawal_requests/${request.id}"
        return try {
            requireUserId()
            require(request.id.isNotBlank())
            val batch = db.batch()
            val reqRef = db.collection("withdrawal_requests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to newStatus.key,
                    "adminNote" to adminNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Refund balance automatically when rejecting a previously non-rejected request
            if (newStatus == WithdrawalStatus.REJECTED && request.status != WithdrawalStatus.REJECTED.key) {
                batch.update(
                    db.collection("users").document(request.ownerId),
                    mapOf(
                        "earningsUsd" to FieldValue.increment(request.amountUsd),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeExternalUrl(raw: String): String {
        val clean = raw.trim().take(500)
        return if (clean.startsWith("https://")) clean else ""
    }

    // --- ADMIN INITIAL SEEDING ---

    suspend fun seedInitialContentIfEmpty(adminUid: String, force: Boolean = false): Result<Int> =
        SeedContent.seedIfAdmin(db, adminUid, force)

    private fun logFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }
}
