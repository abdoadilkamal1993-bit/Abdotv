package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_BOOTSTRAP_EMAIL = "abdo.adil.kamal1993@gmail.com"
const val DAILY_ADS_GOAL = 10

enum class VideoCategory(val key: String, val labelAr: String) {
    ALL("all", "الكل"),
    CINEMA("cinema", "سينما"),
    TECH("tech", "تقنية"),
    SPORTS("sports", "رياضة"),
    ENTERTAINMENT("entertainment", "ترفيه"),
    PODCAST("podcast", "بودكاست"),
    EDUCATION("education", "تعليم");

    companion object {
        fun fromKey(raw: String?): VideoCategory =
            entries.firstOrNull { it.key == raw } ?: ENTERTAINMENT

        val uploadableEntries: List<VideoCategory>
            get() = entries.filter { it != ALL }
    }
}

enum class AdNetwork(val key: String, val labelAr: String) {
    DIRECT("direct", "مباشر"),
    ADSENSE("adsense", "AdSense"),
    ADSTERRA("adsterra", "Adsterra");

    companion object {
        fun fromKey(raw: String?): AdNetwork =
            entries.firstOrNull { it.key == raw } ?: DIRECT
    }
}

enum class AdPlacement(val key: String, val labelAr: String) {
    HOME_BANNER("home_banner", "بانر الرئيسية"),
    VIDEO_INLINE("video_inline", "بانر أسفل المشغل"),
    PREROLL_VIDEO("preroll_video", "إعلان فيديو قبل التشغيل"),
    REWARDS_TIMER("rewards_timer", "مؤقت شاهد واربح");

    companion object {
        fun fromKey(raw: String?): AdPlacement =
            entries.firstOrNull { it.key == raw } ?: HOME_BANNER
    }
}

enum class WithdrawalMethod(val key: String, val labelAr: String) {
    VODAFONE_CASH("vodafone_cash", "فودافون كاش"),
    INSTAPAY("instapay", "إنستا باي"),
    PAYPAL("paypal", "PayPal"),
    USDT("usdt", "USDT (TRC20)"),
    BANK("bank", "تحويل بنكي");

    companion object {
        fun fromKey(raw: String?): WithdrawalMethod =
            entries.firstOrNull { it.key == raw } ?: VODAFONE_CASH
    }
}

enum class WithdrawalStatus(val key: String, val labelAr: String) {
    PENDING("pending", "قيد المراجعة"),
    APPROVED("approved", "تمت الموافقة"),
    PAID("paid", "تم التحويل"),
    REJECTED("rejected", "مرفوض");

    companion object {
        fun fromKey(raw: String?): WithdrawalStatus =
            entries.firstOrNull { it.key == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val points: Long = 0L,
    val earningsUsd: Double = 0.0,
    val dailyAdsWatched: Long = 0L,
    val videosWatchedRewarded: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RewardClaim(
    @DocumentId val id: String = "",
    val adSlotId: String = "",
    val adTitle: String = "",
    val sourceType: String = "ad",
    val pointsEarned: Long = 0L,
    val usdEarned: Double = 0.0,
    val durationSeconds: Long = 15L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val userName: String = "",
    val amountUsd: Double = 0.0,
    val method: String = "vodafone_cash",
    val destination: String = "",
    val status: String = "pending",
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MonetizationConfig(
    @DocumentId val id: String = "",
    val rewardPerVideoPoints: Long = 35L,
    val rewardPerVideoUsd: Double = 0.04,
    val rewardPerAdPoints: Long = 75L,
    val rewardPerAdUsd: Double = 0.08,
    val preRollDurationSeconds: Long = 15L,
    val preRollMandatory: Boolean = true,
    val minWithdrawalUsd: Double = 1.0,
    val adsensePublisherId: String = "",
    val adsenseBannerCode: String = "",
    val adsterraBannerCode: String = "",
    val adsterraPrerollCode: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarKey: String = "cinema",
    val subscriberCount: Long = 0L,
    val videoCount: Long = 0L,
    val verified: Boolean = false,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoItem(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "entertainment",
    val videoUrl: String = "",
    val thumbnailKey: String = "cinema",
    val durationLabel: String = "08:30",
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val featured: Boolean = false,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdSlot(
    @DocumentId val id: String = "",
    val title: String = "",
    val sponsor: String = "",
    val ctaText: String = "استكشف الآن",
    val targetUrl: String = "",
    val adNetwork: String = "direct",
    val adCode: String = "",
    val placement: String = "home_banner",
    val durationSeconds: Long = 15L,
    val rewardPoints: Long = 50L,
    val rewardUsd: Double = 0.05,
    val impressions: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LikedVideoRef(
    @DocumentId val id: String = "",
    val videoId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRef(
    @DocumentId val id: String = "",
    val channelId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
