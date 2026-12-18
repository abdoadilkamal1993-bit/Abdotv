const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "abdo.adil.kamal1993@gmail.com";
const ADMIN_UID = "admin_abdo";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Video watch reward claim increments wallet safely and enforces source existence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أليس",
      points: 0,
      earningsUsd: 0.0,
      dailyAdsWatched: 0,
      videosWatchedRewarded: 0,
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().collection("videos").doc("vid_1").set({
      ownerId: ADMIN_UID,
      channelId: "ch_1",
      channelName: "Abdotv",
      title: "فيديو مكافأة",
      category: "cinema",
      durationLabel: "05:00",
      viewsCount: 0,
      likesCount: 0,
      featured: false,
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    });
  });

  // Valid atomic video-watch reward batch
  const batch = aliceDb.batch();
  batch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("reward_claims").doc("claim_v1"),
    {
      adSlotId: "vid_1",
      adTitle: "فيديو مكافأة",
      sourceType: "video",
      pointsEarned: 35,
      usdEarned: 0.04,
      durationSeconds: 30,
      createdAt: pastDate(1000),
    }
  );
  batch.update(aliceDb.collection("users").doc(ALICE_UID), {
    points: 35,
    earningsUsd: 0.04,
    videosWatchedRewarded: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  // Forged video ID must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reward_claims").doc("claim_fake").set({
      adSlotId: "non_existent_vid",
      adTitle: "وهمي",
      sourceType: "video",
      pointsEarned: 35,
      usdEarned: 0.04,
      durationSeconds: 30,
      createdAt: pastDate(500),
    })
  );
});

test("Withdrawal requests enforce balance deduction atomicity, owner isolation, and admin review", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أليس",
      points: 500,
      earningsUsd: 5.0,
      dailyAdsWatched: 10,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Cannot withdraw without deducting balance
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("req_bad").set({
      ownerId: ALICE_UID,
      userName: "أليس",
      amountUsd: 2.0,
      method: "vodafone_cash",
      destination: "01000000000",
      status: "pending",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Valid atomic withdrawal request + wallet balance deduction
  const withdrawBatch = aliceDb.batch();
  withdrawBatch.set(aliceDb.collection("withdrawal_requests").doc("req_1"), {
    ownerId: ALICE_UID,
    userName: "أليس",
    amountUsd: 2.0,
    method: "vodafone_cash",
    destination: "01000000000",
    status: "pending",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  withdrawBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    earningsUsd: 3.0,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(withdrawBatch.commit());

  // Bob cannot read Alice's withdrawal request or list all
  await assertFails(bobDb.collection("withdrawal_requests").doc("req_1").get());
  await assertFails(bobDb.collection("withdrawal_requests").get());

  // Alice can query her own requests
  await assertSucceeds(
    aliceDb.collection("withdrawal_requests").where("ownerId", "==", ALICE_UID).get()
  );

  // Alice cannot self-approve
  await assertFails(
    aliceDb.collection("withdrawal_requests").doc("req_1").update({
      status: "paid",
      updatedAt: pastDate(500),
    })
  );

  // Admin can list all and approve/pay
  await assertSucceeds(adminDb.collection("withdrawal_requests").get());
  await assertSucceeds(
    adminDb.collection("withdrawal_requests").doc("req_1").update({
      status: "paid",
      adminNote: "تم التحويل بنجاح",
      updatedAt: pastDate(200),
    })
  );
});

test("Monetization config and ad network codes are readable by signed-in users and writable only by admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofAdmin = testEnv.authenticatedContext("spoof", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const now = pastDate();

  const config = {
    rewardPerVideoPoints: 30,
    rewardPerVideoUsd: 0.03,
    rewardPerAdPoints: 75,
    rewardPerAdUsd: 0.08,
    preRollDurationSeconds: 15,
    preRollMandatory: true,
    minWithdrawalUsd: 1.0,
    adsensePublisherId: "ca-pub-1234567890",
    adsenseBannerCode: "<ins class=\"adsbygoogle\"></ins>",
    adsterraBannerCode: "<div>banner</div>",
    adsterraPrerollCode: "<div>preroll</div>",
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("monetization_config").doc("global").set(config));
  await assertFails(spoofAdmin.collection("monetization_config").doc("global").set(config));
  await assertSucceeds(adminDb.collection("monetization_config").doc("global").set(config));
  await assertSucceeds(aliceDb.collection("monetization_config").doc("global").get());

  // Preroll ad slot creation with adNetwork & adCode
  await assertSucceeds(
    adminDb.collection("ad_slots").doc("ad_preroll").set({
      title: "إعلان فيديو قبل التشغيل",
      sponsor: "Adsterra",
      ctaText: "تابع المشاهدة",
      adNetwork: "adsterra",
      adCode: "<div>adsterra-preroll</div>",
      placement: "preroll_video",
      durationSeconds: 15,
      rewardPoints: 50,
      rewardUsd: 0.05,
      impressions: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
});
