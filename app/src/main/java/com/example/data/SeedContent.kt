package com.example.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

object SeedContent {
    suspend fun seedIfAdmin(
        db: FirebaseFirestore,
        adminUid: String,
        force: Boolean = false,
    ): Result<Int> = try {
        val existingVideos = db.collection("videos").limit(1).get().await()
        val existingAds = db.collection("ad_slots").limit(1).get().await()
        val existingConfig = db.collection("monetization_config").document("global").get().await()
        if (!force && !existingVideos.isEmpty && !existingAds.isEmpty && existingConfig.exists()) {
            Result.success(0)
        } else {
            val batch = db.batch()
            var count = 0

            if (force || !existingConfig.exists()) {
                batch.set(
                    db.collection("monetization_config").document("global"),
                    mapOf(
                        "rewardPerVideoPoints" to 35L,
                        "rewardPerVideoUsd" to 0.04,
                        "rewardPerAdPoints" to 75L,
                        "rewardPerAdUsd" to 0.08,
                        "preRollDurationSeconds" to 15L,
                        "preRollMandatory" to true,
                        "minWithdrawalUsd" to 1.0,
                        "adsensePublisherId" to "",
                        "adsenseBannerCode" to "",
                        "adsterraBannerCode" to "",
                        "adsterraPrerollCode" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }

            if (force || existingVideos.isEmpty) {
                val channels = listOf(
                    Triple("ch_abdo_cinema", "عبدو سينما", "@abdo_cinema") to
                        Pair("أفلام قصيرة وتقارير بصرية ليلية بجودة سينمائية فائقة.", "cinema"),
                    Triple("ch_abdo_tech", "تقنية بلس", "@tech_plus") to
                        Pair("مراجعات استوديو، صوتيات، وأحدث أدوات صناعة المحتوى العربي.", "tech"),
                    Triple("ch_abdo_sports", "نبض الملاعب", "@nabd_sports") to
                        Pair("ملخصات المباريات الليلية وتحليلات فنية من قلب الحدث.", "sports"),
                )

                channels.forEach { (meta, details) ->
                    val ref = db.collection("channels").document(meta.first)
                    batch.set(
                        ref,
                        mapOf(
                            "ownerId" to adminUid,
                            "name" to meta.second,
                            "handle" to meta.third,
                            "bio" to details.first,
                            "avatarKey" to details.second,
                            "subscriberCount" to 0L,
                            "videoCount" to 1L,
                            "verified" to true,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    count++
                }

                val videos = listOf(
                    mapOf(
                        "docId" to "vid_dubai_nights",
                        "channelId" to "ch_abdo_cinema",
                        "channelName" to "عبدو سينما",
                        "title" to "أضواء المدن العربية ليلاً — فيلم وثائقي قصير",
                        "description" to "رحلة بصرية ساحرة عبر ناطحات السحاب والطرق المضيئة في قلب العواصم العربية الحديثة بأسلوب سينمائي ليلي.",
                        "category" to "cinema",
                        "thumbnailKey" to "cinema",
                        "durationLabel" to "12:40",
                        "featured" to true,
                    ),
                    mapOf(
                        "docId" to "vid_creator_studio",
                        "channelId" to "ch_abdo_tech",
                        "channelName" to "تقنية بلس",
                        "title" to "بناء استوديو صناعة محتوى ليلي احترافي",
                        "description" to "جولة كاملة في إعداد الإضاءة المحيطية، الميكروفونات الاحترافية، ومعالجة الصوت لقنوات الفيديو العربية.",
                        "category" to "tech",
                        "thumbnailKey" to "tech",
                        "durationLabel" to "09:15",
                        "featured" to false,
                    ),
                    mapOf(
                        "docId" to "vid_stadium_nights",
                        "channelId" to "ch_abdo_sports",
                        "channelName" to "نبض الملاعب",
                        "title" to "أجواء الملاعب الكبرى تحت الأضواء الكاشفة",
                        "description" to "تحليل خاص لأكثر اللحظات إثارة في ليالي كرة القدم الكبرى من زاوية إخراجية مميزة.",
                        "category" to "sports",
                        "thumbnailKey" to "sports",
                        "durationLabel" to "07:50",
                        "featured" to false,
                    ),
                    mapOf(
                        "docId" to "vid_rewards_guide",
                        "channelId" to "ch_abdo_cinema",
                        "channelName" to "عبدو سينما",
                        "title" to "كيف تضاعف أرباحك ونقاطك داخل منصة Abdotv؟",
                        "description" to "دليل سريع لفهم نظام القنوات، التفاعل مع الجمهور، ومؤقت مكافآت الإعلانات اليومية.",
                        "category" to "education",
                        "thumbnailKey" to "rewards",
                        "durationLabel" to "05:20",
                        "featured" to false,
                    ),
                )

                videos.forEach { v ->
                    val ref = db.collection("videos").document(v["docId"] as String)
                    batch.set(
                        ref,
                        mapOf(
                            "ownerId" to adminUid,
                            "channelId" to v["channelId"] as String,
                            "channelName" to v["channelName"] as String,
                            "title" to v["title"] as String,
                            "description" to v["description"] as String,
                            "category" to v["category"] as String,
                            "videoUrl" to "",
                            "thumbnailKey" to v["thumbnailKey"] as String,
                            "durationLabel" to v["durationLabel"] as String,
                            "viewsCount" to 0L,
                            "likesCount" to 0L,
                            "featured" to v["featured"] as Boolean,
                            "visibility" to "public",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    count++
                }
            }

            if (force || existingAds.isEmpty) {
                val ads = listOf(
                    mapOf(
                        "docId" to "ad_home_prime",
                        "title" to "ارفع قناتك إلى القمة مع باقة Abdotv Creators",
                        "sponsor" to "Abdotv Studio",
                        "ctaText" to "اكتشف الباقة",
                        "adNetwork" to "adsense",
                        "placement" to "home_banner",
                        "durationSeconds" to 15L,
                        "rewardPoints" to 40L,
                        "rewardUsd" to 0.04,
                    ),
                    mapOf(
                        "docId" to "ad_player_inline",
                        "title" to "أفضل معدات الصوت والإضاءة لصنّاع الفيديو العرب",
                        "sponsor" to "ProGear MENA",
                        "ctaText" to "تصفح العروض",
                        "adNetwork" to "adsterra",
                        "placement" to "video_inline",
                        "durationSeconds" to 10L,
                        "rewardPoints" to 30L,
                        "rewardUsd" to 0.03,
                    ),
                    mapOf(
                        "docId" to "ad_preroll_15s",
                        "title" to "إعلان فيديو مميز قبل التشغيل — اربح نقاط مضاعفة!",
                        "sponsor" to "Abdotv Ads",
                        "ctaText" to "متابعة للفيديو",
                        "adNetwork" to "adsterra",
                        "placement" to "preroll_video",
                        "durationSeconds" to 15L,
                        "rewardPoints" to 50L,
                        "rewardUsd" to 0.05,
                    ),
                    mapOf(
                        "docId" to "ad_rewards_gold",
                        "title" to "شاهد العرض الذهبي واربح مكافأة مضاعفة 2X فوراً",
                        "sponsor" to "Abdotv Rewards",
                        "ctaText" to "ابدأ العد",
                        "adNetwork" to "adsense",
                        "placement" to "rewards_timer",
                        "durationSeconds" to 15L,
                        "rewardPoints" to 75L,
                        "rewardUsd" to 0.08,
                    ),
                )

                ads.forEach { ad ->
                    val ref = db.collection("ad_slots").document(ad["docId"] as String)
                    batch.set(
                        ref,
                        mapOf(
                            "title" to ad["title"] as String,
                            "sponsor" to ad["sponsor"] as String,
                            "ctaText" to ad["ctaText"] as String,
                            "targetUrl" to "",
                            "adNetwork" to ad["adNetwork"] as String,
                            "adCode" to "",
                            "placement" to ad["placement"] as String,
                            "durationSeconds" to ad["durationSeconds"] as Long,
                            "rewardPoints" to ad["rewardPoints"] as Long,
                            "rewardUsd" to ad["rewardUsd"] as Double,
                            "impressions" to 0L,
                            "status" to "active",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    count++
                }
            }

            batch.commit().await()
            Result.success(count)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seed_initial_content")
        Result.failure(e)
    }
}
