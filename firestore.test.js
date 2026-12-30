const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_mytube_123";
const BOB_UID = "bob_mytube_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write any MyTube collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("searchHistory").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("savedVideos").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      handle: "@hacker",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("User profile: owner create, partial update, immutable guards, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Tran Thanh",
      handle: "@tranthanh",
      avatarUrl: "https://lh3.googleusercontent.com/a/example",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Mr. Thanh",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject listing /users root collection
  await assertFails(aliceDb.collection("users").get());
});

test("Search history: owner create, update thumbnail, list, delete, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const entryRef = aliceDb.collection("users").doc(ALICE_UID).collection("searchHistory").doc("sh_a1b2c3d4");

  await assertSucceeds(
    entryRef.set({
      userId: ALICE_UID,
      query: "nhạc thiếu nhi",
      searchedAt: created,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    entryRef.update({
      thumbnailUrl: "https://i.ytimg.com/vi/LXb3EKWsInQ/hqdefault.jpg",
      searchedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("searchHistory").orderBy("searchedAt", "desc").get()
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("searchHistory").doc("sh_future").set({
      userId: ALICE_UID,
      query: "future query",
      searchedAt: new Date(Date.now() + 60000),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user access
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("searchHistory").get()
  );

  await assertSucceeds(entryRef.delete());
});

test("Saved videos (FAVORITE / QUEUE / HISTORY): owner CRUD, enum bounds, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("savedVideos").doc("FAVORITE_LXb3EKWsInQ");

  await assertSucceeds(
    docRef.set({
      userId: ALICE_UID,
      videoId: "LXb3EKWsInQ",
      bucket: "FAVORITE",
      title: "Costa Rica 4K",
      author: "Jacob + Katie Schwarz",
      thumbnail: "https://i.ytimg.com/vi/LXb3EKWsInQ/hqdefault.jpg",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    docRef.update({
      title: "Costa Rica 4K HDR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid bucket
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedVideos").doc("BAD_LXb3EKWsInQ").set({
      userId: ALICE_UID,
      videoId: "LXb3EKWsInQ",
      bucket: "INVALID",
      title: "Bad Bucket",
      author: "Test",
      thumbnail: "https://i.ytimg.com/vi/LXb3EKWsInQ/hqdefault.jpg",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra @DocumentId 'id' key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedVideos").doc("QUEUE_LXb3EKWsInQ").set({
      id: "QUEUE_LXb3EKWsInQ",
      userId: ALICE_UID,
      videoId: "LXb3EKWsInQ",
      bucket: "QUEUE",
      title: "Extra ID",
      author: "Test",
      thumbnail: "https://i.ytimg.com/vi/LXb3EKWsInQ/hqdefault.jpg",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner list succeeds; cross-user fails
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("savedVideos").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedVideos").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedVideos").doc("FAVORITE_LXb3EKWsInQ").delete());
});

test("Timestamp notes: owner CRUD, range validation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("1735512345678");

  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      videoId: "LXb3EKWsInQ",
      videoTitle: "Costa Rica 4K",
      timeSeconds: 125,
      text: "Great waterfall scene",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative timestamp seconds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("bad_note").set({
      userId: ALICE_UID,
      videoId: "LXb3EKWsInQ",
      videoTitle: "Costa Rica 4K",
      timeSeconds: -5,
      text: "Negative time",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertSucceeds(noteRef.delete());
});
