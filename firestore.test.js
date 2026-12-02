const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const crypto = require("node:crypto");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_12345";
const BOB_UID = "bob_uid_67890";
const EVE_UID = "eve_uid_99999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sha256Hex(value) {
  return crypto.createHash("sha256").update(value).digest("hex");
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("directory").doc(ALICE_UID).get());
  await assertFails(unauth.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      e2eeDefault: true,
      darkModePreset: "OBSIDIAN",
      accentPreset: "EMERALD",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Private user profile: owner CRUD succeeds, cross-user and list fail, ghost field fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Martin",
      phoneNumber: "+33612345678",
      publicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
      keyFingerprint: "A1B2-C3D4-E5F6-7890",
      e2eeDefault: true,
      darkModePreset: "OBSIDIAN",
      accentPreset: "EMERALD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkModePreset: "AMOLED",
      accentPreset: "CYAN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write blocked (PII protection)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List on /users blocked
  await assertFails(aliceDb.collection("users").get());

  // Ghost field & invalid enum blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkModePreset: "INVALID_THEME",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Valid photoUrl update succeeds; oversized or non-string photoUrl fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/users%2Falice%2Fprofile.jpg?alt=media",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: 12345,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      photoUrl: "https://example.com/" + "a".repeat(1025),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Future timestamp blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Directory & PhoneIndex: exact get allowed, list scraping blocked, cross-user write blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const phoneHash = sha256Hex("+33612345678");

  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Martin",
      maskedPhone: "•• 56 78",
      phoneHash,
      publicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
      keyFingerprint: "A1B2-C3D4-E5F6-7890",
      avatarColorIndex: 2,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("phone_index").doc(phoneHash).set({
      userId: ALICE_UID,
      displayName: "Alice Martin",
      publicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
      keyFingerprint: "A1B2-C3D4-E5F6-7890",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob can look up Alice by exact get
  await assertSucceeds(bobDb.collection("directory").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("phone_index").doc(phoneHash).get());

  // Blanket list scraping denied
  await assertFails(bobDb.collection("directory").get());
  await assertFails(bobDb.collection("phone_index").get());

  // Alice can update her directory photoUrl; Bob cannot overwrite Alice's directory or phone index
  await assertSucceeds(
    aliceDb.collection("directory").doc(ALICE_UID).update({
      photoUrl: "https://firebasestorage.googleapis.com/v0/b/demo/o/users%2Falice%2Fprofile.jpg?alt=media",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("directory").doc(ALICE_UID).update({
      photoUrl: "https://evil.example/avatar.jpg",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("phone_index").doc(phoneHash).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User contacts subcollection: owner-only list, create, update, delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).set({
      contactUid: BOB_UID,
      displayName: "Bob",
      maskedPhone: "•• 99 00",
      publicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEbob",
      keyFingerprint: "1122-3344-5566-7788",
      verifiedKey: false,
      avatarColorIndex: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc(BOB_UID).update({
      verifiedKey: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("contacts").get()
  );
});

test("Chats & E2EE Messages: participant access, query alignment, non-participant denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  // Alice creates chat with Bob
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessagePreview: "Message chiffré",
      lastMessageCiphertext: "base64ciphertext==",
      lastMessageIv: "base64iv==",
      lastMessageEncrypted: true,
      lastSenderId: ALICE_UID,
      e2eeEnabled: true,
      ephemeralHours: 24,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scoped list query succeeds for participants
  await assertSucceeds(
    aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").where("participantUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered list or third-party query fails
  await assertFails(eveDb.collection("chats").get());
  await assertFails(
    eveDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(eveDb.collection("chats").doc(chatId).get());

  // Alice sends encrypted message
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").set({
      chatId,
      senderId: ALICE_UID,
      senderName: "Alice",
      participantUids: [ALICE_UID, BOB_UID],
      content: "ciphertextBase64Payload==",
      iv: "12byteIvBase64==",
      keyFingerprint: "A1B2-C3D4",
      encrypted: true,
      ephemeralHours: 24,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob reads messages via aligned query
  await assertSucceeds(
    bobDb.collection("chats").doc(chatId).collection("messages")
      .where("participantUids", "array-contains", BOB_UID).get()
  );

  // Eve cannot read or inject messages
  await assertFails(
    eveDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").get()
  );
  await assertFails(
    eveDb.collection("chats").doc(chatId).collection("messages").get()
  );
  await assertFails(
    eveDb.collection("chats").doc(chatId).collection("messages")
      .where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    eveDb.collection("chats").doc(chatId).collection("messages").doc("msg_eve").set({
      chatId,
      senderId: EVE_UID,
      senderName: "Eve",
      participantUids: [EVE_UID, ALICE_UID],
      content: "spoof",
      iv: "",
      keyFingerprint: "",
      encrypted: false,
      ephemeralHours: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Messages are immutable (update forbidden), sender can delete own message
  await assertFails(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").update({
      content: "tampered",
    })
  );
  await assertFails(
    bobDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").delete()
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("msg_001").delete()
  );
});

test("Private VideoStories & Duets: contact-only access, self-only like toggle, non-contact denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const storyId = "story_alice_001";

  const baseStory = {
    authorUid: ALICE_UID,
    authorName: "Alice",
    allowedUids: [ALICE_UID, BOB_UID],
    caption: "Café du matin en E2EE",
    subtitles: ["0.0-2.5|Bonjour la team !"],
    filterId: "CINEMA",
    effectId: "VIGNETTE",
    arMaskId: "CYBER_GLASSES",
    stickerText: "🔥 Top",
    soundId: "AUBE_EMERAUDE",
    trimStartMs: 0,
    trimEndMs: 6000,
    playbackSpeed: 1.0,
    dataSaverMode: true,
    framesBase64: ["frame1base64==", "frame2base64=="],
    likedByUids: [],
    createdAt: created,
    updatedAt: created,
  };

  // Alice creates story shared only with Bob
  await assertSucceeds(aliceDb.collection("stories").doc(storyId).set(baseStory));

  // Bob can query aligned list and read story
  await assertSucceeds(
    bobDb.collection("stories").where("allowedUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(bobDb.collection("stories").doc(storyId).get());

  // Eve (not in allowedUids) is denied
  await assertFails(eveDb.collection("stories").doc(storyId).get());
  await assertFails(eveDb.collection("stories").get());
  await assertFails(
    eveDb.collection("stories").where("allowedUids", "array-contains", ALICE_UID).get()
  );

  // Bob can toggle ONLY his own UID in likedByUids
  await assertSucceeds(
    bobDb.collection("stories").doc(storyId).update({
      likedByUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot hijack caption or inject someone else's UID into likedByUids
  await assertFails(
    bobDb.collection("stories").doc(storyId).update({
      caption: "Hacked caption",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc(storyId).update({
      likedByUids: [BOB_UID, EVE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot delete Alice's story; Alice can
  await assertFails(bobDb.collection("stories").doc(storyId).delete());
  await assertSucceeds(aliceDb.collection("stories").doc(storyId).delete());
});

test("Private Challenges: friend-scoped visibility, submissionCount update, non-participant denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const challengeId = "challenge_week_01";

  await assertSucceeds(
    aliceDb.collection("challenges").doc(challengeId).set({
      creatorUid: ALICE_UID,
      creatorName: "Alice",
      title: "Défi Café Matinal",
      description: "Partagez votre pause café en 5 secondes !",
      badgeEmoji: "☕",
      participantUids: [ALICE_UID, BOB_UID],
      submissionCount: 0,
      durationDays: 7,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("challenges").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(eveDb.collection("challenges").doc(challengeId).get());
  await assertFails(eveDb.collection("challenges").get());

  // Bob (participant) can increment submissionCount when joining
  await assertSucceeds(
    bobDb.collection("challenges").doc(challengeId).update({
      submissionCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot rename Alice's challenge
  await assertFails(
    bobDb.collection("challenges").doc(challengeId).update({
      title: "Défi piraté",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Eve cannot participate
  await assertFails(
    eveDb.collection("challenges").doc(challengeId).update({
      submissionCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
