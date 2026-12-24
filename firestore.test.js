const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validStoryPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Class 12th Ki Pehli Baarish",
    genre: "SCHOOL_LOVE",
    coverKey: "GRAD_ROSE",
    characterName: "Aarav",
    userRole: "Classmate",
    setting: "School gate during monsoon rain before the final bell.",
    aiInstructions: "Reply in sweet Hinglish with soft *actions* and shy banter.",
    language: "HINGLISH",
    mood: "ROMANTIC",
    lastMessagePreview: "Raat ka chaand poora ho raha hai...",
    messageCount: 1,
    pinned: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMessagePayload(userId, storyId, overrides = {}) {
  return {
    userId,
    storyId,
    sender: "USER",
    text: "*looks around nervously* Kya aapne mujhe bulaya tha?",
    createdAt: new Date(Date.now() - 1000),
    ...overrides,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write stories or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/stories`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/stories`).doc("story_1").set(validStoryPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/stories/story_1/messages`).doc("msg_1").set(validMessagePayload(ALICE_UID, "story_1"))
  );
});

test("Authenticated owner: valid story create, list, edit, pin, and chat metadata updates succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const storyRef = aliceDb.collection(`users/${ALICE_UID}/stories`).doc("story_1");

  await assertSucceeds(storyRef.set(validStoryPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/stories`).get());

  // Edit story settings
  await assertSucceeds(
    storyRef.update({
      title: "Rajmahal Ka Naya Raaz",
      aiInstructions: "Keep replies short and suspenseful.",
      mood: "SUSPENSE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Pin toggle
  await assertSucceeds(
    storyRef.update({
      pinned: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Chat metadata update
  await assertSucceeds(
    storyRef.update({
      lastMessagePreview: "Darwaza dhire se khulta hai...",
      messageCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Story validation rejects ghost fields, @DocumentId id field, bad enums, future timestamps, and immutable field edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const stories = aliceDb.collection(`users/${ALICE_UID}/stories`);

  // Ghost field
  await assertFails(stories.doc("s_ghost").set(validStoryPayload(ALICE_UID, { isAdmin: true })));
  // Explicit id field forbidden because Kotlin uses @DocumentId
  await assertFails(stories.doc("s_id").set(validStoryPayload(ALICE_UID, { id: "s_id" })));
  // Invalid enum
  await assertFails(stories.doc("s_genre").set(validStoryPayload(ALICE_UID, { genre: "HORROR" })));
  await assertFails(stories.doc("s_lang").set(validStoryPayload(ALICE_UID, { language: "FRENCH" })));
  // Future timestamp
  await assertFails(stories.doc("s_future").set(validStoryPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })));
  // Oversized title
  await assertFails(stories.doc("s_title").set(validStoryPayload(ALICE_UID, { title: "A".repeat(81) })));
  // Wrong userId
  await assertFails(stories.doc("s_uid").set(validStoryPayload(BOB_UID)));

  // Valid story then immutable createdAt mutation attempt
  await assertSucceeds(stories.doc("s_ok").set(validStoryPayload(ALICE_UID)));
  await assertFails(
    stories.doc("s_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated user: cannot access or mutate another user's story or messages", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/stories`).doc("bob_story").set(validStoryPayload(BOB_UID));
    await db.collection(`users/${BOB_UID}/stories/bob_story/messages`).doc("m1").set(validMessagePayload(BOB_UID, "bob_story"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/stories`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/stories`).doc("bob_story").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/stories`).doc("bob_story").update({ pinned: true, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/stories/bob_story/messages`).get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/stories/bob_story/messages`).doc("m2").set(validMessagePayload(ALICE_UID, "bob_story"))
  );
});

test("Messages require existing parent story, valid sender, and immutable metadata on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Orphan message rejected when parent story doesn't exist
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/stories/missing/messages`).doc("m1").set(validMessagePayload(ALICE_UID, "missing"))
  );

  // Create parent story first
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/stories`).doc("story_1").set(validStoryPayload(ALICE_UID)));

  // Valid USER, AI, DIRECTOR entries succeed
  const messages = aliceDb.collection(`users/${ALICE_UID}/stories/story_1/messages`);
  await assertSucceeds(messages.doc("m_user").set(validMessagePayload(ALICE_UID, "story_1", { sender: "USER" })));
  await assertSucceeds(messages.doc("m_ai").set(validMessagePayload(ALICE_UID, "story_1", { sender: "AI", text: "*smiles* Main intezaar kar rahi thi." })));
  await assertSucceeds(messages.doc("m_dir").set(validMessagePayload(ALICE_UID, "story_1", { sender: "DIRECTOR", text: "A sudden storm blows out the lanterns." })));

  // List messages succeeds
  await assertSucceeds(messages.orderBy("createdAt", "asc").get());

  // Updating message text succeeds; mutating sender fails
  await assertSucceeds(messages.doc("m_ai").update({ text: "*smiles warmly* Main intezaar kar rahi thi." }));
  await assertFails(messages.doc("m_ai").update({ sender: "USER", text: "hijack" }));

  // Deleting message succeeds
  await assertSucceeds(messages.doc("m_dir").delete());

  // Invalid sender fails
  await assertFails(messages.doc("m_bad").set(validMessagePayload(ALICE_UID, "story_1", { sender: "SYSTEM" })));
});

test("Atomic batch create: creating a new story and its opening AI message together succeeds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const storyId = "batch_story_1";
  const storyRef = aliceDb.collection(`users/${ALICE_UID}/stories`).doc(storyId);
  const msgRef = storyRef.collection("messages").doc("opening_msg_1");

  const batch = aliceDb.batch();
  batch.set(storyRef, validStoryPayload(ALICE_UID, { messageCount: 1 }));
  batch.set(
    msgRef,
    validMessagePayload(ALICE_UID, storyId, {
      sender: "AI",
      text: "*Aarav holds his umbrella out with a shy smile.* \"Chalo bus stop tak saath chalte hain?\"",
    })
  );

  await assertSucceeds(batch.commit());
});
