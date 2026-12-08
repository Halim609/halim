const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const ADMIN_UID = "owner_admin_1";
const BOOTSTRAP_EMAIL = "bestearning0786@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validUserPayload(uid, role = "customer", now = pastDate()) {
  return {
    userId: uid,
    name: "Aman Verma",
    email: "aman@example.com",
    phone: "9876543210",
    photoUrl: "",
    role,
    createdAt: now,
    updatedAt: now,
  };
}

function validSalonPayload(now = pastDate()) {
  return {
    name: "Style Studio",
    tagline: "Cuts & grooming",
    phone: "9876500000",
    currency: "₹",
    active: true,
    statusUpdatedAt: now,
    allowBookingWhenInactive: false,
    area: "Sector 21",
    city: "Pune",
    landmark: "Near City Mall",
    address: "Shop 4, Main Road",
    lat: 18.5204,
    lng: 73.8567,
    mapsLink: "",
    openTime: "10:00",
    closeTime: "20:00",
    closedDays: [0],
    slotIntervalMins: 30,
    minLeadMins: 30,
    maxAdvanceDays: 14,
    cancelCutoffMins: 60,
    createdAt: now,
    updatedAt: now,
  };
}

function validServicePayload(available = true, now = pastDate()) {
  return {
    name: "Haircut",
    category: "Hair",
    description: "Wash-free styled cut",
    price: 200,
    durationMins: 30,
    available,
    sortOrder: 10,
    createdAt: now,
    updatedAt: now,
  };
}

function validBookingPayload(customerId, status = "pending", now = pastDate()) {
  return {
    customerId,
    customerName: "Aman Verma",
    customerPhone: "9876543210",
    items: [
      { serviceId: "svc_haircut", name: "Haircut", price: 200, durationMins: 30 },
      { serviceId: "svc_beard", name: "Beard Styling", price: 150, durationMins: 25 },
    ],
    totalPrice: 350,
    totalDurationMins: 55,
    date: "2026-12-12",
    startTime: "10:30",
    endTime: "11:30",
    slotKeys: ["1030", "1100"],
    status,
    notes: "Prefer light fade",
    cancelReason: "",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("salon").doc("main").get());
  await assertFails(unauthDb.collection("services").where("available", "==", true).get());
  await assertFails(unauthDb.collection("bookings").where("customerId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
});

test("User profile creation enforces customer role, blocks self-promotion, email spoofing, and cross-user PII reads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid customer profile create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, "customer"))
  );

  // Customer can edit own name & phone
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      name: "Aman V.",
      phone: "9999999999",
      updatedAt: pastDate(1000),
    })
  );

  // Customer cannot escalate own role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );

  // Customer cannot create profile with admin role
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, "admin"))
  );

  // Email spoofing with email_verified=false must fail
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: BOOTSTRAP_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set(validUserPayload("spoof_uid", "salon_owner"))
  );

  // Verified bootstrapped owner can create salon_owner profile
  const ownerDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: BOOTSTRAP_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    ownerDb.collection("users").doc(ADMIN_UID).set(validUserPayload(ADMIN_UID, "salon_owner"))
  );

  // Cross-user PII read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Salon config & services: admin can create/update; customer can read only allowed paths", async () => {
  const ownerDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: BOOTSTRAP_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Admin creates /salon/main and services
  await assertSucceeds(ownerDb.collection("salon").doc("main").set(validSalonPayload()));
  await assertSucceeds(ownerDb.collection("services").doc("svc_haircut").set(validServicePayload(true)));
  await assertSucceeds(ownerDb.collection("services").doc("svc_hidden").set(validServicePayload(false)));

  // Customer cannot write /salon/main or /services
  await assertFails(aliceDb.collection("salon").doc("main").update({ active: false, statusUpdatedAt: pastDate(1000), updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("services").doc("svc_hack").set(validServicePayload(true)));

  // Admin toggles live status (atomic partial update)
  await assertSucceeds(
    ownerDb.collection("salon").doc("main").update({
      active: false,
      statusUpdatedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Customer reads /salon/main and queries available services (exact Kotlin query)
  await assertSucceeds(aliceDb.collection("salon").doc("main").get());
  await assertSucceeds(aliceDb.collection("services").where("available", "==", true).get());

  // Customer unfiltered list of all services is denied; admin list succeeds
  await assertFails(aliceDb.collection("services").get());
  await assertSucceeds(ownerDb.collection("services").get());

  // Shadow field injection rejected on salon & services
  await assertFails(
    ownerDb.collection("services").doc("svc_shadow").set({
      ...validServicePayload(true),
      isVerified: true,
    })
  );
});

test("Atomic booking + slotLocks prevents double-booking, enforces isolation, and locks terminal states", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: BOOTSTRAP_EMAIL, email_verified: true })
    .firestore();

  const now = pastDate(5000);
  const bookingId = "bk_001";

  // Booking without slotLock must fail (existsAfter invariant)
  await assertFails(
    aliceDb.collection("bookings").doc("bk_no_lock").set(validBookingPayload(ALICE_UID, "pending", now))
  );

  // Atomic batch: booking + all slotLocks succeeds
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("bookings").doc(bookingId), validBookingPayload(ALICE_UID, "pending", now));
  batch.set(aliceDb.collection("slotLocks").doc("2026-12-12_1030"), {
    date: "2026-12-12",
    slotKey: "1030",
    bookingId,
    customerId: ALICE_UID,
    createdAt: now,
  });
  batch.set(aliceDb.collection("slotLocks").doc("2026-12-12_1100"), {
    date: "2026-12-12",
    slotKey: "1100",
    bookingId,
    customerId: ALICE_UID,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Double-booking attempt by Bob on overlapping slot 1100 must fail (slotLock cannot be overwritten)
  const bobBatch = bobDb.batch();
  bobBatch.set(bobDb.collection("bookings").doc("bk_002"), validBookingPayload(BOB_UID, "pending", pastDate(1000)));
  bobBatch.set(bobDb.collection("slotLocks").doc("2026-12-12_1100"), {
    date: "2026-12-12",
    slotKey: "1100",
    bookingId: "bk_002",
    customerId: BOB_UID,
    createdAt: pastDate(1000),
  });
  await assertFails(bobBatch.commit());

  // SlotLocks query by date succeeds for any signed-in customer
  await assertSucceeds(bobDb.collection("slotLocks").where("date", "==", "2026-12-12").get());

  // Customer filtered query succeeds; unfiltered query fails; Bob cannot read Alice's booking
  await assertSucceeds(aliceDb.collection("bookings").where("customerId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("bookings").get());
  await assertFails(bobDb.collection("bookings").doc(bookingId).get());

  // Admin date query succeeds
  await assertSucceeds(ownerDb.collection("bookings").where("date", ">=", "2026-12-01").get());

  // Customer cannot confirm own booking
  await assertFails(
    aliceDb.collection("bookings").doc(bookingId).update({
      status: "confirmed",
      updatedAt: pastDate(1000),
    })
  );

  // Admin confirms -> completes booking
  await assertSucceeds(
    ownerDb.collection("bookings").doc(bookingId).update({
      status: "confirmed",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("bookings").doc(bookingId).update({
      status: "completed",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: completed booking cannot be reopened or cancelled
  await assertFails(
    ownerDb.collection("bookings").doc(bookingId).update({
      status: "cancelled",
      cancelReason: "Too late",
      updatedAt: pastDate(500),
    })
  );
});

test("Customer cancel atomically cancels booking and releases slot locks; future timestamps rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);
  const bookingId = "bk_cancel_1";

  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("bookings").doc(bookingId), validBookingPayload(ALICE_UID, "pending", now));
  createBatch.set(aliceDb.collection("slotLocks").doc("2026-12-12_1030"), {
    date: "2026-12-12",
    slotKey: "1030",
    bookingId,
    customerId: ALICE_UID,
    createdAt: now,
  });
  await assertSucceeds(createBatch.commit());

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("bookings").doc(bookingId).update({
      status: "cancelled",
      cancelReason: "Changed plans",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Valid cancel batch releases slot lock
  const cancelBatch = aliceDb.batch();
  cancelBatch.update(aliceDb.collection("bookings").doc(bookingId), {
    status: "cancelled",
    cancelReason: "Changed plans",
    updatedAt: pastDate(1000),
  });
  cancelBatch.delete(aliceDb.collection("slotLocks").doc("2026-12-12_1030"));
  await assertSucceeds(cancelBatch.commit());
});

test("Role-promoted admin via users/{uid}.role works without bootstrapped email claim", async () => {
  const promotedUid = "promoted_staff_1";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(promotedUid).set(validUserPayload(promotedUid, "admin"));
  });

  // Token has no email claim at all — must fall through cleanly to isRoleAdmin()
  const promotedDb = testEnv.authenticatedContext(promotedUid).firestore();
  await assertSucceeds(promotedDb.collection("salon").doc("main").set(validSalonPayload()));
  await assertSucceeds(promotedDb.collection("services").doc("svc_promoted").set(validServicePayload(true)));
  await assertSucceeds(promotedDb.collection("services").get());
});

