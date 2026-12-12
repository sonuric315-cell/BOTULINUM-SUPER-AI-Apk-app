const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_alice_001";
const INTRUDER_UID = "intruder_bob_002";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).collection("memories").get());
  await assertFails(
    unauthDb.collection("users").doc(OWNER_UID).collection("memories").doc("mem_1").set({
      userId: OWNER_UID,
      title: "Secret",
      content: "Test",
      memoryType: "LONG_TERM",
      tags: ["core"],
      confidence: 0.9,
      version: 1,
      source: "owner",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner profile create, update, and cross-user isolation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: "owner@example.com",
      displayName: "Primary Owner",
      boundDeviceId: "dev_pixel_01",
      boundDeviceName: "Pixel 9 Pro",
      intelligenceMode: "HYBRID",
      preferredLanguage: "ENGLISH",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      intelligenceMode: "OFFLINE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write fail
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    intruderDb.collection("users").doc(OWNER_UID).update({
      intelligenceMode: "ONLINE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field & future timestamp fail
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      intelligenceMode: "ONLINE",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Memory, Knowledge, Workflow, Conversation CRUD & @DocumentId id-exclusion", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Memory create & update
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("memories").doc("mem_1").set({
      userId: OWNER_UID,
      title: "Architecture Goal",
      content: "Maintain private single-owner AI platform.",
      memoryType: "LONG_TERM",
      tags: ["architecture"],
      confidence: 0.95,
      version: 1,
      source: "owner_input",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("memories").doc("mem_1").update({
      version: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject @DocumentId 'id' inside payload
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).collection("memories").doc("mem_bad").set({
      id: "mem_bad",
      userId: OWNER_UID,
      title: "Bad",
      content: "Has id field",
      memoryType: "LONG_TERM",
      tags: [],
      confidence: 0.5,
      version: 1,
      source: "owner",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Knowledge create & list
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("knowledge").doc("doc_1").set({
      userId: OWNER_UID,
      title: "RAG Spec",
      content: "Hybrid vector and keyword search specification.",
      category: "Engineering",
      sourceType: "DOCUMENT",
      trustScore: 0.92,
      entities: ["RAG", "Hybrid Search"],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).collection("knowledge").get());
  await assertFails(intruderDb.collection("users").doc(OWNER_UID).collection("knowledge").get());

  // Workflow create & toggle
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("workflows").doc("wf_1").set({
      userId: OWNER_UID,
      name: "Daily Digest",
      description: "Summarize memories and tasks.",
      triggerType: "SCHEDULED",
      stepsSummary: "MemoryAgent -> CoordinatorAgent -> Summary",
      requiresApproval: true,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("workflows").doc("wf_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Conversation create
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("conversations").doc("conv_1").set({
      userId: OWNER_UID,
      title: "System Design",
      projectTag: "Core",
      summary: "Discussed multi-agent routing.",
      messageCount: 4,
      lastMode: "HYBRID",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Task terminal state locking and AuditLog immutability", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("tasks").doc("task_1").set({
      userId: OWNER_UID,
      title: "Verify sandbox",
      description: "Run math and code checks.",
      status: "PENDING",
      priority: "HIGH",
      assignedAgent: "Testing Agent",
      projectTag: "QA",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Transition to COMPLETED
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("tasks").doc("task_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents mutation after COMPLETED
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).collection("tasks").doc("task_1").update({
      status: "PENDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Audit log creation succeeds, update is immutable/rejected
  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).collection("auditLogs").doc("log_1").set({
      userId: OWNER_UID,
      category: "SECURITY",
      action: "Owner bound device",
      actor: "Security Agent",
      riskLevel: "LOW",
      status: "LOGGED",
      details: "Device binding verified.",
      createdAt: past,
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).collection("auditLogs").doc("log_1").update({
      status: "APPROVED",
    })
  );
});
