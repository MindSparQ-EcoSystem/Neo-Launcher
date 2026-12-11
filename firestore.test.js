const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_neo_123";
const BOB_UID = "bob_neo_456";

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

const pastTime = () => new Date(Date.now() - 2000);

test("Unauthenticated users cannot read or write any NEO Launcher collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("countdowns").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      themeMode: "OBSIDIAN_DARK",
      waterGoalMl: 2000,
      waterServingMl: 250,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("UserProfile create, partial update, shadow-field block, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alex",
      themeMode: "OBSIDIAN_DARK",
      dayStartHour: 6,
      nightStartHour: 18,
      clock24h: false,
      showSeconds: true,
      analogClock: false,
      weatherCity: "Kathmandu",
      weatherCelsius: true,
      waterGoalMl: 2000,
      waterServingMl: 250,
      gridColumns: 4,
      showDock: true,
      enabledCards: ["CLOCK", "WEATHER", "WATER", "COUNTDOWN", "QUICK_TOOLS"],
      onboardingComplete: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "SOFT_LIGHT",
      waterGoalMl: 2500,
      updatedAt: pastTime(),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      themeMode: "SOFT_LIGHT",
      updatedAt: pastTime(),
    })
  );
});

test("Countdowns, WaterLogs, Habits CRUD & validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = new Date(Date.now() - 10000);

  // Empty subcollection list succeeds for owner, fails for Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("countdowns").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("countdowns").get()
  );

  // Countdown create + update + delete
  const cdRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("countdowns")
    .doc("cd_launch_1");
  await assertSucceeds(
    cdRef.set({
      title: "Product Launch",
      category: "WORK",
      targetEpochMillis: Date.now() + 86400000 * 10,
      allDay: false,
      repeatYearly: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    cdRef.update({ title: "NEO v1.0 Launch", updatedAt: pastTime() })
  );
  // Reject future timestamp spoofing
  await assertFails(
    cdRef.update({ title: "Spoofed", updatedAt: new Date(Date.now() + 60000) })
  );
  // Reject invalid enum
  await assertFails(
    cdRef.update({ category: "UNKNOWN", updatedAt: pastTime() })
  );

  // Water log create + update
  const waterRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("water_logs")
    .doc("2026-12-10");
  await assertSucceeds(
    waterRef.set({
      dateKey: "2026-12-10",
      consumedMl: 500,
      goalMl: 2000,
      glassesCount: 2,
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    waterRef.update({
      consumedMl: 750,
      glassesCount: 3,
      updatedAt: pastTime(),
    })
  );
  // Reject out-of-bounds water
  await assertFails(
    waterRef.update({ consumedMl: 99999, updatedAt: pastTime() })
  );

  // Habit create + update
  const habitRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("habits")
    .doc("habit_meditate");
  await assertSucceeds(
    habitRef.set({
      title: "Morning Meditation",
      iconName: "spa",
      streakCount: 4,
      lastCompletedDate: "2026-12-10",
      targetDaysPerWeek: 7,
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    habitRef.update({ streakCount: 5, updatedAt: pastTime() })
  );
});

test("AI Memories, AI Messages, Home Shortcuts & Automations security rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t0 = new Date(Date.now() - 10000);

  // AI Memory
  const memRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("ai_memories")
    .doc("mem_1");
  await assertSucceeds(
    memRef.set({
      key: "preferred_theme",
      value: "Obsidian Dark in the evening",
      source: "USER_CONFIRMED",
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_memories").get());

  // AI Messages (append-only, updates blocked)
  const msgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("ai_messages")
    .doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      role: "USER",
      content: "Switch to Obsidian Dark mode",
      modelTag: "gemini-4-hydrogen",
      createdAt: t0,
    })
  );
  await assertFails(msgRef.update({ content: "Tampered history" }));
  await assertSucceeds(msgRef.delete());

  // Home Shortcuts & Folders
  const scRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("home_shortcuts")
    .doc("sc_1");
  await assertSucceeds(
    scRef.set({
      label: "Productivity",
      packageName: "",
      itemType: "FOLDER",
      folderApps: ["com.android.calendar", "com.android.deskclock"],
      inDock: false,
      sortOrder: 0,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Automation Rule
  const autoRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("automations")
    .doc("rule_night");
  await assertSucceeds(
    autoRef.set({
      name: "Evening Obsidian Theme",
      triggerType: "TIME_SCHEDULE",
      triggerValue: "18:00",
      actionType: "SET_THEME",
      actionValue: "OBSIDIAN_DARK",
      enabled: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(autoRef.update({ enabled: false, updatedAt: pastTime() }));
});
