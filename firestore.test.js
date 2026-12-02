const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user: denied access to users, publicProfiles, usernames, conversations", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("publicProfiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("usernames").doc("alice_dev").get());
  await assertFails(
    unauthDb
      .collection("conversations")
      .where("participantUids", "array-contains", ALICE_UID)
      .get()
  );
});

test("UserAccount & PII isolation: owner can create/read/update, other users denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_som",
      displayName: "Alice",
      email: "alice@example.com",
      bio: "Hello SomChat",
      online: true,
      lastSeen: created,
      privacyLastSeen: "EVERYONE",
      privacyOnlineStatus: "EVERYONE",
      privacyProfilePhoto: "EVERYONE",
      privacyGroupAdd: "EVERYONE",
      privateNotifications: false,
      blockedUserIds: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner read & partial update
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Noor",
      bio: "Updated bio",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user PII read/list/write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      bio: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("PublicProfile & Username registry: owner write, bounded username query succeeds, unauthenticated or spoofed fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_som",
      displayName: "Alice",
      bio: "Hi there",
      online: true,
      showOnlineStatus: true,
      showLastSeen: true,
      showProfilePhoto: true,
      lastSeen: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_som").set({
      userId: ALICE_UID,
      username: "alice_som",
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Another signed-in user can read publicProfile & lookup bounded usernames
  await assertSucceeds(bobDb.collection("publicProfiles").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb
      .collection("usernames")
      .where("username", ">=", "al")
      .where("username", "<=", "al\uf8ff")
      .limit(20)
      .get()
  );

  // Unbounded list on usernames or blanket list on publicProfiles must fail
  await assertFails(bobDb.collection("usernames").get());
  await assertFails(bobDb.collection("publicProfiles").get());

  // Bob cannot claim username with Alice's UID or overwrite Alice's username
  await assertFails(
    bobDb.collection("usernames").doc("alice_som").update({
      displayName: "Fake",
      updatedAt: pastDate(1000),
    })
  );
});

test("Conversations & Messages: participant access succeeds, non-participant and unfiltered list fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = pastDate(10000);
  const convId = `${ALICE_UID}_${BOB_UID}`;

  // Pre-creation lookup succeeds for participants (returns exists=false), fails for non-participants
  await assertSucceeds(aliceDb.collection("conversations").doc(convId).get());
  await assertFails(charlieDb.collection("conversations").doc(convId).get());

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      conversationType: "DIRECT",
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "",
      lastMessageSenderId: "",
      lastMessageStatus: "SENT",
      unreadCounts: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      typingUids: [],
      createdBy: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scoped list succeeds for participant, unfiltered list fails
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(bobDb.collection("conversations").get());

  // Non-participant Charlie cannot read or write conversation
  await assertFails(charlieDb.collection("conversations").doc(convId).get());

  // Alice sends a message
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .set({
        conversationId: convId,
        senderId: ALICE_UID,
        participantUids: [ALICE_UID, BOB_UID],
        text: "Salaam Bob!",
        messageType: "TEXT",
        status: "SENT",
        forwarded: false,
        edited: false,
        deleted: false,
        reactions: {},
        readBy: [ALICE_UID],
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bob can query scoped messages & mark read/react
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .update({
        status: "READ",
        readBy: [ALICE_UID, BOB_UID],
        reactions: { [BOB_UID]: "❤️" },
        updatedAt: pastDate(1000),
      })
  );

  // Bob cannot edit Alice's message text
  await assertFails(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Tampered",
        edited: true,
        updatedAt: pastDate(1000),
      })
  );

  // Alice can edit her own message
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .update({
        text: "Salaam Bob! How are you?",
        edited: true,
        updatedAt: pastDate(1000),
      })
  );

  // Charlie cannot read or send messages in Alice-Bob chat
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .doc("msg_1")
      .get()
  );
});
