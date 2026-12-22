const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_user_1";
const BOB = "bob_user_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(msAgo = 1000) {
  return new Date(Date.now() - msAgo);
}

function validProfile(userId, ts = nowPast(5000)) {
  return {
    userId,
    displayName: "Alice",
    preferredLanguage: "en",
    wakeWord: "Hello Maya",
    companionMode: true,
    selectedOutfit: "obsidian_jacket",
    selectedBackground: "cyber_sakura",
    selectedTheme: "obsidian_violet",
    onboardingCompleted: true,
    voiceSpeed: 1.0,
    voicePitch: 1.05,
    voiceName: "default",
    aiProvider: "firebase_ai",
    createdAt: ts,
    updatedAt: ts,
  };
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any user data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).set(validProfile(ALICE)));
  await assertFails(db.collection("users").doc(ALICE).collection("conversations").get());
  await assertFails(db.collection("users").doc(ALICE).collection("memories").get());
});

test("Owner can create and partially update profile; ghost field and future timestamp fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const created = nowPast(10000);
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE, created)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      preferredLanguage: "hi",
      wakeWord: "Sunu",
      updatedAt: nowPast(1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      createdAt: nowPast(500),
      updatedAt: nowPast(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      preferredLanguage: "bn",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isAdmin: true,
      updatedAt: nowPast(1000),
    })
  );

  // Reject user list
  await assertFails(aliceDb.collection("users").get());
});

test("Cross-user access is strictly denied across profile and subcollections", async () => {
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("memories").doc("mem_1").set({
      userId: ALICE,
      category: "topic",
      memoryKey: "Favorite anime",
      memoryValue: "Sci-fi mecha",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("memories").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("memories").doc("mem_1").delete());
});

test("Conversations and messages match Kotlin schema, allow list/update, reject id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = nowPast(5000);

  const convRef = aliceDb.collection("users").doc(ALICE).collection("conversations").doc("conv_1");
  await assertSucceeds(
    convRef.set({
      userId: ALICE,
      title: "Greeting chat",
      mode: "companion",
      preview: "Hello Sunu!",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("conversations").orderBy("updatedAt", "desc").get()
  );

  const msgRef = convRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE,
      role: "model",
      text: "Hello! How can I brighten your day?",
      attachmentType: "search",
      attachmentLabel: "Web search",
      sourceLinks: ["https://example.org/info"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Edit message text allowed
  await assertSucceeds(
    msgRef.update({
      text: "Hello! Updated response.",
      updatedAt: nowPast(1000),
    })
  );

  // Cannot change role
  await assertFails(
    msgRef.update({
      role: "user",
      updatedAt: nowPast(1000),
    })
  );

  // Cannot store @DocumentId field `id`
  await assertFails(
    convRef.collection("messages").doc("msg_2").set({
      id: "msg_2",
      userId: ALICE,
      role: "user",
      text: "Bad payload",
      attachmentType: "none",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Memories, music tracks, and studio prompts enforce schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const ts = nowPast(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("memories").doc("m1").set({
      userId: ALICE,
      category: "name",
      memoryKey: "Preferred Name",
      memoryValue: "Rahul",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("music_tracks").doc("t1").set({
      userId: ALICE,
      title: "Midnight Sakura",
      style: "Anime Synthwave",
      lyrics: "Stars fall over neon skies...",
      status: "lyrics_ready",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("studio_prompts").doc("s1").set({
      userId: ALICE,
      prompt: "Cyberpunk cherry blossom rooftop",
      style: "anime",
      aspectRatio: "3:4",
      localPath: "/data/user/0/com.aistudio.sunuai.vxqkzm/files/sunu_gallery/img_1.png",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject invalid aspect ratio
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("studio_prompts").doc("s2").set({
      userId: ALICE,
      prompt: "Bad ratio",
      style: "anime",
      aspectRatio: "99:1",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
