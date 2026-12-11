const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const CHARLIE_UID = "charlie_uid_303";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function validUserPayload(uid, name = "Aarav Sharma") {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: name,
    bio: "Ready to roll sixes!",
    avatarKey: "crown",
    preferredColor: "RED",
    soundEnabled: true,
    hapticsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardPayload(uid, name = "Aarav Sharma") {
  const ts = pastDate(5000);
  return {
    userId: uid,
    displayName: name,
    avatarKey: "crown",
    publicVisible: true,
    wins: 0,
    matchesPlayed: 0,
    tokensCaptured: 0,
    tokensHome: 0,
    rating: 1000,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoomPayload(code, hostUid, visibility = "PRIVATE") {
  const ts = pastDate(5000);
  return {
    roomCode: code,
    hostId: hostUid,
    visibility,
    status: "WAITING",
    maxPlayers: 4,
    memberUids: [hostUid],
    seatUids: [hostUid, "", "", ""],
    seatNames: ["Aarav", "", "", ""],
    seatAvatars: ["crown", "", "", ""],
    currentTurnSeat: 0,
    turnPhase: "ROLL",
    diceValue: 0,
    consecutiveSixes: 0,
    tokenPositions: new Array(16).fill(-1),
    winnerSeat: -1,
    winnerUid: "",
    lastEvent: `Aarav created room ${code}`,
    turnNumber: 0,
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("leaderboard").where("publicVisible", "==", true).get()
  );
  await assertFails(unauthDb.collection("rooms").doc("SJL482").get());
  await assertFails(
    unauthDb.collection("rooms").doc("SJL482").set(validRoomPayload("SJL482", ALICE_UID))
  );
});

test("User profile: owner create & partial update succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "King Sharma",
      bio: "Ludo champion",
      avatarKey: "lion",
      preferredColor: "BLUE",
      soundEnabled: false,
      hapticsEnabled: true,
      updatedAt: pastDate(1000),
    })
  );

  // Reject cross-user read & write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId 'id' leakage and immutable createdAt change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID),
      id: BOB_UID,
    })
  );
});

test("Leaderboard: filtered query succeeds, cheat jump fails, cross-user update fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardPayload(ALICE_UID))
  );

  // Valid single-match progression
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      wins: 1,
      matchesPlayed: 1,
      tokensCaptured: 3,
      tokensHome: 4,
      rating: 1041,
      updatedAt: pastDate(1000),
    })
  );

  // Reject inflated rating/win cheating
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      wins: 10,
      matchesPlayed: 2,
      rating: 5000,
      updatedAt: pastDate(500),
    })
  );

  // Filtered query matching Kotlin repository succeeds; unfiltered list fails
  await assertSucceeds(
    bobDb.collection("leaderboard").where("publicVisible", "==", true).get()
  );
  await assertFails(bobDb.collection("leaderboard").get());

  // Cross-user write rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      wins: 2,
      updatedAt: pastDate(500),
    })
  );
});

test("Online Rooms: create, friend join, host start, turn enforcement, terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("SJL482").set(validRoomPayload("SJL482", ALICE_UID, "PUBLIC"))
  );

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("rooms").doc("SJL482").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: [ALICE_UID, BOB_UID, "", ""],
      seatNames: ["Aarav", "Bob", "", ""],
      seatAvatars: ["crown", "lion", "", ""],
      lastEvent: "Bob joined the room!",
      updatedAt: pastDate(2000),
    })
  );

  // Public waiting room query & member room query succeed
  await assertSucceeds(
    charlieDb
      .collection("rooms")
      .where("visibility", "==", "PUBLIC")
      .where("status", "==", "WAITING")
      .get()
  );
  await assertSucceeds(
    bobDb.collection("rooms").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered rooms query rejected
  await assertFails(charlieDb.collection("rooms").get());

  // Non-host cannot start game
  await assertFails(
    bobDb.collection("rooms").doc("SJL482").update({
      status: "PLAYING",
      currentTurnSeat: 0,
      turnPhase: "ROLL",
      diceValue: 0,
      consecutiveSixes: 0,
      tokenPositions: new Array(16).fill(-1),
      lastEvent: "Bob tried starting",
      turnNumber: 1,
      updatedAt: pastDate(1500),
    })
  );

  // Host starts game
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SJL482").update({
      status: "PLAYING",
      currentTurnSeat: 0,
      turnPhase: "ROLL",
      diceValue: 0,
      consecutiveSixes: 0,
      tokenPositions: new Array(16).fill(-1),
      lastEvent: "Match started! Aarav's turn",
      turnNumber: 1,
      updatedAt: pastDate(1500),
    })
  );

  // Bob cannot roll on Alice's turn (currentTurnSeat == 0)
  await assertFails(
    bobDb.collection("rooms").doc("SJL482").update({
      status: "PLAYING",
      currentTurnSeat: 0,
      turnPhase: "MOVE",
      diceValue: 6,
      consecutiveSixes: 1,
      tokenPositions: new Array(16).fill(-1),
      winnerSeat: -1,
      winnerUid: "",
      lastEvent: "Bob spoofed roll",
      turnNumber: 2,
      updatedAt: pastDate(1200),
    })
  );

  // Alice rolls and finishes match -> terminal lock
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SJL482").update({
      status: "FINISHED",
      currentTurnSeat: 0,
      turnPhase: "ROLL",
      diceValue: 0,
      consecutiveSixes: 0,
      tokenPositions: [56, 56, 56, 56, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1],
      winnerSeat: 0,
      winnerUid: ALICE_UID,
      lastEvent: "Aarav won the match!",
      turnNumber: 99,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state locking: no further updates allowed
  await assertFails(
    aliceDb.collection("rooms").doc("SJL482").update({
      status: "PLAYING",
      winnerSeat: -1,
      winnerUid: "",
      turnNumber: 100,
      updatedAt: pastDate(500),
    })
  );
});

test("Voice streams: room members can publish and observe; outsiders denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("VCE123").set(validRoomPayload("VCE123", ALICE_UID))
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("VCE123").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: [ALICE_UID, BOB_UID, "", ""],
      seatNames: ["Aarav", "Bob", "", ""],
      seatAvatars: ["crown", "lion", "", ""],
      lastEvent: "Bob joined",
      updatedAt: pastDate(3000),
    })
  );

  const ts = pastDate(2000);
  await assertSucceeds(
    aliceDb.collection("rooms").doc("VCE123").collection("voice_streams").doc(ALICE_UID).set({
      speakerUid: ALICE_UID,
      speakerName: "Aarav",
      memberUids: [ALICE_UID, BOB_UID],
      seq: 1,
      audioB64: "AAAA",
      rms: 42,
      speaking: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member query succeeds
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .doc("VCE123")
      .collection("voice_streams")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Non-member Charlie cannot create, read Alice's stream, or query unfiltered voice streams
  await assertFails(
    charlieDb.collection("rooms").doc("VCE123").collection("voice_streams").doc(CHARLIE_UID).set({
      speakerUid: CHARLIE_UID,
      speakerName: "Charlie",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      seq: 1,
      audioB64: "AAAA",
      rms: 50,
      speaking: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    charlieDb.collection("rooms").doc("VCE123").collection("voice_streams").doc(ALICE_UID).get()
  );
  await assertFails(
    charlieDb
      .collection("rooms")
      .doc("VCE123")
      .collection("voice_streams")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("VCE123").collection("voice_streams").get()
  );
});
