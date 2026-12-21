const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hw_123";
const BOB_UID = "bob_hw_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validBlueprintPayload(uid, nowMs = Date.now() - 2000) {
  const ts = new Date(nowMs);
  return {
    userId: uid,
    title: "IoT Air Quality Monitor",
    prompt: "Build an IoT air quality monitor with an e-ink display and CO2 sensor",
    summary: "ESP32-S3 powered desktop air monitor reading CO2, PM2.5, temp/humidity over I2C/UART and driving a 2.9-inch e-ink display.",
    difficulty: "INTERMEDIATE",
    estimatedTimeHours: 4.5,
    mcuName: "ESP32-S3-DevKitC-1",
    powerSource: "USB-C 5V / 2000mAh LiPo",
    electronicsCostUsd: 54.5,
    mechanicalCostUsd: 8.0,
    enclosureSummary: "Two-piece snap-fit enclosure with front display bezel and rear ventilation louvers.",
    enclosureWidthMm: 92.0,
    enclosureDepthMm: 42.0,
    enclosureHeightMm: 64.0,
    enclosureMaterial: "Matte PETG (0.2mm layer, 25% infill)",
    firmwareLanguage: "Arduino C++",
    firmwareCode: "#include <Arduino.h>\nvoid setup() { Serial.begin(115200); }\nvoid loop() {}",
    bomItems: [
      {
        id: "bom_1",
        name: "ESP32-S3-DevKitC-1",
        category: "MCU",
        quantity: 1,
        unitPriceUsd: 12.5,
        specs: "Wi-Fi + BLE 5, 8MB PSRAM",
        searchQuery: "ESP32-S3-DevKitC-1",
        sourced: false,
      },
    ],
    wiringNodes: [
      {
        id: "mcu",
        label: "ESP32-S3",
        role: "MCU",
        pins: ["3V3", "GND", "GPIO8", "GPIO9"],
      },
    ],
    wiringConnections: [
      {
        fromNode: "mcu",
        fromPin: "3V3",
        toNode: "scd41",
        toPin: "VCC",
        signalType: "POWER",
        wireColor: "#EF4444",
        note: "3.3V regulated rail",
      },
    ],
    assemblySteps: [
      {
        stepNumber: 1,
        title: "Verify rail voltages",
        description: "Test 3.3V output before attaching sensors.",
        toolsNeeded: "Multimeter",
        safetyNote: "Disconnect USB before wiring.",
        completed: false,
      },
    ],
    designNotes: ["Add 4.7k pull-ups on I2C lines if module omits them."],
    starred: false,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot list, get, or write blueprints", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("blueprints").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blueprints")
      .doc("bp_1")
      .set(validBlueprintPayload(ALICE_UID))
  );
});

test("Authenticated owner: list on empty subcollection and valid create succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCollection = aliceDb.collection("users").doc(ALICE_UID).collection("blueprints");

  await assertSucceeds(aliceCollection.get());
  await assertSucceeds(aliceCollection.doc("bp_1").set(validBlueprintPayload(ALICE_UID)));
});

test("Authenticated owner: partial updates (BOM, assembly steps, star, refinement) succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1");
  const initial = validBlueprintPayload(ALICE_UID, Date.now() - 10000);
  await assertSucceeds(docRef.set(initial));

  const nextTs = new Date(Date.now() - 1000);
  await assertSucceeds(
    docRef.update({
      starred: true,
      updatedAt: nextTs,
    })
  );

  await assertSucceeds(
    docRef.update({
      bomItems: [{ ...initial.bomItems[0], sourced: true }],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    docRef.update({
      assemblySteps: [{ ...initial.assemblySteps[0], completed: true }],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertSucceeds(
    docRef.update({
      title: "IoT Air Quality Monitor v2",
      electronicsCostUsd: 59.0,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Security bounds: reject cross-user access, ghost fields, @DocumentId id, immutable mutations, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1");

  await assertSucceeds(aliceRef.set(validBlueprintPayload(ALICE_UID, Date.now() - 10000)));

  // Cross-user read, list, update, delete must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blueprints").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").update({
      starred: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blueprints").doc("bp_1").delete());

  // Ghost field & redundant `id` field on create must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blueprints")
      .doc("bp_2")
      .set({ ...validBlueprintPayload(ALICE_UID), id: "bp_2" })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blueprints")
      .doc("bp_3")
      .set({ ...validBlueprintPayload(ALICE_UID), adminOverride: true })
  );

  // Immutable createdAt or userId mutation must fail
  await assertFails(
    aliceRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid difficulty enum or future timestamp must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blueprints")
      .doc("bp_4")
      .set({ ...validBlueprintPayload(ALICE_UID), difficulty: "IMPOSSIBLE" })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("blueprints")
      .doc("bp_5")
      .set(validBlueprintPayload(ALICE_UID, Date.now() + 120000))
  );
});
