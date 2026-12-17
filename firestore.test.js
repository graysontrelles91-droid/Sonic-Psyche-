const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_psyche_01";
const OTHER_UID = "intruder_99";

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

test("Unauthenticated user cannot read or write any Sonic Psyche collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(OWNER_UID).get());
  await assertFails(
    unauth.collection("users").doc(OWNER_UID).collection("conversations").get()
  );
  await assertFails(
    unauth.collection("users").doc(OWNER_UID).collection("memories").get()
  );
  await assertFails(
    unauth.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      username: "Unauthorized",
      onboardingCompleted: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create and update UserProfile; shadow fields & cross-user access fail", async () => {
  const owner = testEnv.authenticatedContext(OWNER_UID).firestore();
  const other = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    owner.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      username: "VelvetNocturne",
      onboardingCompleted: false,
      spotifyConnected: false,
      spotifyDataSource: "NONE",
      pinterestConnected: false,
      pinterestDataSource: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update with archetype
  await assertSucceeds(
    owner.collection("users").doc(OWNER_UID).update({
      onboardingCompleted: true,
      archetypeName: "The Velvet Cartographer",
      archetypeProvisional: true,
      archetypeThemes: ["nocturnal introspection", "velvet melancholia"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    owner.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt change rejected
  await assertFails(
    owner.collection("users").doc(OWNER_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    owner.collection("users").doc(OWNER_UID).update({
      username: "FutureUser",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write rejected
  await assertFails(other.collection("users").doc(OWNER_UID).get());
  await assertFails(
    other.collection("users").doc(OWNER_UID).update({
      username: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Conversations & Messages: Kotlin payloads, list queries, append-only messages, cross-user isolation", async () => {
  const owner = testEnv.authenticatedContext(OWNER_UID).firestore();
  const other = testEnv.authenticatedContext(OTHER_UID).firestore();
  const t = new Date(Date.now() - 5000);

  const convRef = owner
    .collection("users")
    .doc(OWNER_UID)
    .collection("conversations")
    .doc("conv_01");

  await assertSucceeds(
    convRef.set({
      title: "Nocturnal Soundscapes",
      preview: "Why do I gravitate toward minor-key ballads?",
      messageCount: 1,
      pinned: false,
      topicTags: ["emotion", "music"],
      referencedSources: ["SPOTIFY_EVIDENCE"],
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    owner
      .collection("users")
      .doc(OWNER_UID)
      .collection("conversations")
      .doc("conv_bad")
      .set({
        id: "conv_bad",
        title: "Bad",
        preview: "",
        messageCount: 0,
        pinned: false,
        createdAt: t,
        updatedAt: t,
      })
  );

  await assertSucceeds(
    convRef.update({
      title: "Midnight Acoustic Forensics",
      messageCount: 2,
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Append messages
  const msgRef = convRef.collection("messages").doc("msg_01");
  await assertSucceeds(
    msgRef.set({
      role: "user",
      content: "Compare my Spotify listens with my Pinterest boards.",
      sequence: 0,
      evidenceSources: ["SPOTIFY_EVIDENCE", "PINTEREST_EVIDENCE"],
      recalledMemoryIds: ["mem_01"],
      recalledConversationTitles: [],
      createdAt: t,
    })
  );

  // Messages are immutable (append-only)
  await assertFails(msgRef.update({ content: "Tampered" }));

  // List queries succeed for owner, fail for other
  await assertSucceeds(
    owner.collection("users").doc(OWNER_UID).collection("conversations").get()
  );
  await assertSucceeds(convRef.collection("messages").get());
  await assertFails(
    other.collection("users").doc(OWNER_UID).collection("conversations").get()
  );
  await assertFails(
    other
      .collection("users")
      .doc(OWNER_UID)
      .collection("conversations")
      .doc("conv_01")
      .collection("messages")
      .get()
  );
});

test("Memories, Quotes, Spotify, Pinterest, and Recommendations: CRUD & schema boundaries", async () => {
  const owner = testEnv.authenticatedContext(OWNER_UID).firestore();
  const other = testEnv.authenticatedContext(OTHER_UID).firestore();
  const t = new Date(Date.now() - 5000);
  const userRoot = owner.collection("users").doc(OWNER_UID);

  // Memory
  await assertSucceeds(
    userRoot.collection("memories").doc("mem_1").set({
      statement: "Owner prefers late-night dark R&B while journaling.",
      sourceType: "EXPLICIT_USER",
      category: "Listening Ritual",
      confidence: "Explicit",
      superseded: false,
      sourceDetail: "Conversation: Nocturnal Soundscapes",
      tags: ["ritual", "night"],
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    userRoot.collection("memories").doc("mem_1").update({
      correctionNote: "Clarified: especially rainy evenings.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Invalid sourceType rejected
  await assertFails(
    userRoot.collection("memories").doc("mem_bad").set({
      statement: "Fake source",
      sourceType: "FABRICATED",
      category: "Other",
      confidence: "High",
      superseded: false,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Quote
  await assertSucceeds(
    userRoot.collection("quotes").doc("quote_1").set({
      text: "Silence is the architecture around sound.",
      author: "VelvetNocturne",
      originType: "SELF",
      originTitle: "Notebook IV",
      personalNote: "Captured after listening to cello suites.",
      category: "Sound Philosophy",
      favorite: true,
      tags: ["silence", "sound"],
      createdAt: t,
      updatedAt: t,
    })
  );

  // Spotify item
  await assertSucceeds(
    userRoot.collection("spotify_items").doc("sp_1").set({
      itemType: "ARTIST",
      name: "FKA twigs",
      subtitle: "Art Pop • Electronic",
      dataSource: "EXTENDED_HISTORY",
      playCount: 48,
      totalMsPlayed: 11240000,
      genres: ["art pop", "avant-pop"],
      periodLabel: "2026-11",
      popularity: 76,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Pinterest board & pin
  await assertSucceeds(
    userRoot.collection("pinterest_boards").doc("pb_1").set({
      name: "Cathedral Brutalism",
      description: "Obsidian arches, chrome glass, and silver shadow.",
      dataSource: "MANUAL",
      pinCount: 1,
      aestheticTags: ["gothic minimalism", "obsidian"],
      dominantColors: ["#100D16", "#D9B1F4"],
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    userRoot.collection("pinterest_pins").doc("pin_1").set({
      boardId: "pb_1",
      boardName: "Cathedral Brutalism",
      title: "Nocturne Glass Prism",
      description: "Refracted violet light across slate stone.",
      dataSource: "MANUAL",
      dominantColor: "#21192A",
      subjects: ["architecture", "prism"],
      aestheticCategory: "Gothic Futuristic",
      createdAt: t,
      updatedAt: t,
    })
  );

  // Obsession recommendation
  await assertSucceeds(
    userRoot.collection("recommendations").doc("rec_1").set({
      title: "Cellophane",
      artist: "FKA twigs",
      recType: "SONG",
      promptMode: "Emotional Atmosphere",
      rationale: "Connects vocal vulnerability with sparse obsidian production.",
      evidenceBasis: ["SPOTIFY_EVIDENCE", "QUOTE_EVIDENCE"],
      feedback: "NONE",
      atmosphere: "Fragile Nocturne",
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertSucceeds(
    userRoot.collection("recommendations").doc("rec_1").update({
      feedback: "LIKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verify other user cannot list any subcollection
  await assertFails(
    other.collection("users").doc(OWNER_UID).collection("quotes").get()
  );
  await assertFails(
    other.collection("users").doc(OWNER_UID).collection("spotify_items").get()
  );
  await assertFails(
    other.collection("users").doc(OWNER_UID).collection("pinterest_boards").get()
  );
  await assertFails(
    other.collection("users").doc(OWNER_UID).collection("recommendations").get()
  );
});
